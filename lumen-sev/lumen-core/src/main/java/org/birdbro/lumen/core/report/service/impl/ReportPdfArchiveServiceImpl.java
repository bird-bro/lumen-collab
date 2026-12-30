package org.birdbro.lumen.core.report.service.impl;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executor;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.birdbro.common.core.R;
import org.birdbro.lumen.core.report.entity.CaptureFile;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.entity.ReportPdfVersion;
import org.birdbro.lumen.core.report.mapper.CaptureFileMapper;
import org.birdbro.lumen.core.report.mapper.ReportInstanceMapper;
import org.birdbro.lumen.core.report.mapper.ReportPdfVersionMapper;
import org.birdbro.lumen.feign.render.RenderClient;
import org.birdbro.lumen.feign.system.PrintTemplateResolved;
import org.birdbro.lumen.feign.system.SettingPrintTemplateApi;
import org.birdbro.lumen.core.report.dto.ReportPdfVersionLatest;
import org.birdbro.lumen.core.report.dto.ReportPrintReport;
import org.birdbro.lumen.core.report.dto.ReportPrintView;
import org.birdbro.lumen.core.report.service.ReportPdfArchiveService;
import org.birdbro.lumen.core.report.service.ReportPrintService;

/**
 * {@link ReportPdfArchiveService} implementation (report-pdf-at-complete, task 2.1 -
 * the print-time machinery re-housed on the sign event, design D2): the renderer
 * shell + template config arrive through the internal Feign reads, the report payload
 * through THIS service family's print view (one data source for every outlet - the
 * pipeline-spec rule), images embed as base64 data URIs read from the upload tree
 * (the sidecar has no network access and no auth bypass), and the payload injects
 * into the shell's {@code window.__PRINT_DATA__} seam before the sidecar POST. The
 * PDF lands under upload.home print-pdf/yyyy/MM/dd/ and the version row settles
 * ARCHIVED/FAILED - FAILED for EVERY degrade (null config, null shell, sidecar
 * unreachable, storage error), never an exception into the caller; prior versions
 * are immutable history.
 *
 * <p>The payload JSON escapes {@code <} as {@code \\u003C}: an operator's findings
 * text containing {@code </script>} must not break out of the shell's script seam.</p>
 *
 * @author birdbro
 */
@Service
public class ReportPdfArchiveServiceImpl implements ReportPdfArchiveService {

    /** The shell's payload seam (print-shell.html; an asset drift fails the archive). */
    static final String DATA_SEAM = "window.__PRINT_DATA__ = window.__PRINT_DATA__ || null;";

    /** The upload-tree folder the archived PDFs live under (mirrors the URL tree). */
    static final String PDF_URL_DIR = "/profile/print-pdf/";

    private static final org.slf4j.Logger log =
            org.slf4j.LoggerFactory.getLogger(ReportPdfArchiveServiceImpl.class);

    /** Disk root of the upload tree - completed into the /profile/** read-back. */
    @Value("${upload.home}")
    private String uploadHome;

    private final ReportPrintService usReportPrintService;
    private final SettingPrintTemplateApi settingPrintTemplateApi;
    private final RenderClient renderClient;
    private final ReportPdfVersionMapper reportPdfVersionMapper;
    private final ReportInstanceMapper reportInstanceMapper;
    private final CaptureFileMapper captureFileMapper;
    private final ObjectMapper objectMapper;

    /** The dedicated archive worker ({@code PdfArchiveExecutorConfig}) - the async
     *  face keeps the sign/compound-print response off the render chain. */
    private final Executor pdfArchiveExecutor;

    public ReportPdfArchiveServiceImpl(ReportPrintService usReportPrintService,
            SettingPrintTemplateApi settingPrintTemplateApi, RenderClient renderClient,
            ReportPdfVersionMapper reportPdfVersionMapper,
            ReportInstanceMapper reportInstanceMapper, CaptureFileMapper captureFileMapper,
            ObjectMapper objectMapper,
            @Qualifier("pdfArchiveExecutor") Executor pdfArchiveExecutor) {
        this.usReportPrintService = usReportPrintService;
        this.settingPrintTemplateApi = settingPrintTemplateApi;
        this.renderClient = renderClient;
        this.reportPdfVersionMapper = reportPdfVersionMapper;
        this.reportInstanceMapper = reportInstanceMapper;
        this.captureFileMapper = captureFileMapper;
        this.objectMapper = objectMapper;
        this.pdfArchiveExecutor = pdfArchiveExecutor;
    }

    @Override
    public void archive(Integer orderId, Integer versionId) {
        try {
            settleArchived(versionId, doArchive(orderId, resolveRowRepId(versionId)));
        } catch (Exception degraded) {
            log.warn("PDF 归档降级（签发已成功）: orderId={}, versionId={}, 原因={}",
                    orderId, versionId, degraded.getMessage());
            settleFailed(versionId);
        } catch (Error fatal) {
            log.error("PDF 归档致命错误: orderId={}, versionId={}", orderId, versionId, fatal);
            throw fatal;
        }
    }

    @Override
    public void archiveAsync(Integer orderId, Integer versionId) {
        pdfArchiveExecutor.execute(() -> archive(orderId, versionId));
    }

    @Override
    @Transactional
    public Integer appendVersion(Integer orderId, String triggerSource, Integer operatorUid) {
        return appendVersionRow(orderId, singleDocumentRowId(orderId), triggerSource,
                operatorUid);
    }

    @Override
    @Transactional
    public Integer appendVersionRow(Integer orderId, Integer documentRowId,
            String triggerSource, Integer operatorUid) {
        ReportInstance instance = reportInstanceMapper.selectById(documentRowId);
        if (instance == null || Integer.valueOf(1).equals(instance.getDeleted())) {
            throw new org.birdbro.common.exception.BusinessException(
                    org.birdbro.common.enums.ExceptionEnum.ERROR_A0440,
                    "请先进入报告页: " + orderId);
        }
        ReportPdfVersion prior = reportPdfVersionMapper.selectOne(
                new LambdaQueryWrapper<ReportPdfVersion>()
                        .eq(ReportPdfVersion::getReportId, instance.getId())
                        .orderByDesc(ReportPdfVersion::getVersion)
                        .last("LIMIT 1"));
        ReportPdfVersion row = ReportPdfVersion.builder()
                .reportId(instance.getId())
                .version((prior == null ? 0 : prior.getVersion()) + 1)
                .archiveStatus(ReportPdfVersion.ARCHIVE_PENDING)
                .triggerSource(triggerSource)
                .generatedBy(operatorUid)
                .generatedTime(new Date())
                .build();
        reportPdfVersionMapper.insert(row);
        return row.getId();
    }

    @Override
    @Transactional(readOnly = true)
    public ReportPdfVersionLatest latestVersion(Integer orderId) {
        List<Integer> repIds = reportInstanceMapper.selectList(
                        new LambdaQueryWrapper<ReportInstance>()
                                .eq(ReportInstance::getOrderId, orderId)
                                .eq(ReportInstance::getDeleted, 0)
                                .orderByAsc(ReportInstance::getReportId))
                .stream().map(ReportInstance::getReportId)
                .collect(java.util.stream.Collectors.toList());
        if (repIds.size() > 1) {
            throw new org.birdbro.common.exception.BusinessException(
                    org.birdbro.common.enums.ExceptionEnum.ERROR_A0400,
                    "多报告检查单必须携带 repId（报告划分后一单多报告）: " + orderId);
        }
        if (repIds.isEmpty()) {
            return null;
        }
        return latestVersionRow(repIds.get(0));
    }

    @Override
    @Transactional(readOnly = true)
    public ReportPdfVersionLatest latestVersionRow(Integer repId) {
        ReportInstance row = reportInstanceMapper.selectOne(
                new LambdaQueryWrapper<ReportInstance>()
                        .eq(ReportInstance::getReportId, repId));
        Integer documentRowId = row == null ? null : row.getId();
        ReportInstance instance = documentRowId == null
                ? null : reportInstanceMapper.selectById(documentRowId);
        if (instance == null) {
            return null;
        }
        // the NEWEST row of any status (pdf-archive-latest-pending): a PENDING/FAILED
        // newest row must surface with its null url - an ARCHIVED filter here answers
        // the PREVIOUS version during the async render window (the stale-download bug)
        ReportPdfVersion latest = reportPdfVersionMapper.selectOne(
                new LambdaQueryWrapper<ReportPdfVersion>()
                        .eq(ReportPdfVersion::getReportId, instance.getId())
                        .orderByDesc(ReportPdfVersion::getVersion)
                        .last("LIMIT 1"));
        if (latest == null) {
            return null;
        }
        return ReportPdfVersionLatest.builder()
                .version(latest.getVersion())
                .archiveStatus(latest.getArchiveStatus())
                .pdfUrl(latest.getPdfUrl())
                .generatedTime(latest.getGeneratedTime())
                .build();
    }

    /** The happy path: assemble → render → store, returning the PDF's fetch url. */
    private String doArchive(Integer orderId, Integer repId) throws Exception {
        ReportPrintView view = usReportPrintService.printView(orderId, repId);
        if (view == null || view.getTemplate() == null
                || view.getTemplate().getConfig() == null) {
            throw new IllegalStateException("打印模板解析降级，无配置可渲染");
        }
        // the internal renderer read returns the RAW text/html body (an R<String>
        // decode of a text/html response has no converter - the envelope shape
        // never decodes)
        String shell = settingPrintTemplateApi.getRendererShell();
        if (StrUtil.isBlank(shell)) {
            throw new IllegalStateException("渲染器资产降级，无外壳可注入");
        }
        embedImagesAsDataUris(view.getReport());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("config", view.getTemplate().getConfig());
        payload.put("report", view.getReport());
        String json = objectMapper.writeValueAsString(payload)
                .replace("<", "\\u003C");
        String html = shell.replace(DATA_SEAM,
                "window.__PRINT_DATA__ = " + json + ";");
        byte[] pdf = renderClient.render(html);
        if (pdf == null || pdf.length == 0) {
            throw new IllegalStateException("渲染服务不可达");
        }
        return storePdf(pdf);
    }

    /** Images embed as data URIs from the upload tree (mime from the staged file). */
    private void embedImagesAsDataUris(ReportPrintReport report) {
        if (report == null || report.getImages() == null) {
            return;
        }
        for (ReportPrintReport.Image image : report.getImages()) {
            if (image == null || StrUtil.isBlank(image.getUrl())) {
                continue;
            }
            try {
                byte[] bytes = FileUtil.readBytes(uploadHome + image.getUrl());
                if (bytes == null || bytes.length == 0) {
                    continue;
                }
                String mime = mimeOf(image.getCaptureFileId());
                image.setDataUri("data:" + mime + ";base64," + Base64.encode(bytes));
            } catch (Exception unreadable) {
                // a foreign/unreadable url rides as-is - the renderer degrades the cell
                log.warn("归档贴图嵌入失败，保留 url 面: url={}", image.getUrl());
            }
        }
    }

    /** Stores the PDF under print-pdf/yyyy/MM/dd/ and returns its fetch url. */
    private String storePdf(byte[] pdf) {
        String dateDir = new SimpleDateFormat("yyyy/MM/dd").format(new Date());
        String urlPath = PDF_URL_DIR + dateDir + "/" + IdUtil.fastSimpleUUID() + ".pdf";
        // the disk tree mirrors the URL tree (the capture-upload convention)
        FileUtil.writeBytes(pdf, uploadHome + urlPath);
        return urlPath;
    }

    /** The staged file's mime (the data-URI header; the pool row is the anchor). */
    private String mimeOf(Integer captureFileId) {
        if (captureFileId != null) {
            CaptureFile capture = captureFileMapper.selectById(captureFileId);
            if (capture != null && StrUtil.isNotBlank(capture.getMime())) {
                return capture.getMime();
            }
        }
        return "image/png";
    }

    /** Settles the version row ARCHIVED with the pdf url (the archive's own tx). */
    private void settleArchived(Integer versionId, String pdfUrl) {
        ReportPdfVersion patch = new ReportPdfVersion();
        patch.setId(versionId);
        patch.setPdfUrl(pdfUrl);
        patch.setArchiveStatus(ReportPdfVersion.ARCHIVE_ARCHIVED);
        reportPdfVersionMapper.updateById(patch);
    }

    /** Settles the version row FAILED (pdf_url stays null - the state IS the record). */
    private void settleFailed(Integer versionId) {
        try {
            ReportPdfVersion patch = new ReportPdfVersion();
            patch.setId(versionId);
            patch.setArchiveStatus(ReportPdfVersion.ARCHIVE_FAILED);
            reportPdfVersionMapper.updateById(patch);
        } catch (Exception e) {
            log.error("归档失败态回写失败: versionId={}", versionId, e);
        }
    }

    /**
     * The archive's row bridge (report-partition 4.4): the version row keys the
     * DOCUMENT row (pre-existing semantics); the row print view keys the STATUS row -
     * the document row's {@code report_id} column is the bridge.
     */
    private Integer resolveRowRepId(Integer versionId) {
        ReportPdfVersion version = reportPdfVersionMapper.selectById(versionId);
        if (version == null) {
            throw new IllegalStateException("PDF 版本行不存在: " + versionId);
        }
        ReportInstance document = reportInstanceMapper.selectById(version.getReportId());
        if (document == null || document.getReportId() == null) {
            throw new IllegalStateException("PDF 版本行的报告行链接缺失: " + versionId);
        }
        return document.getReportId();
    }

    /**
     * The legacy single-row delegate anchor (report-partition 4.4): the order-keyed
     * archive forms address THE one document row - a multi-row order must carry the
     * row identity (A0400, never an implicit first-row guess).
     */
    private Integer singleDocumentRowId(Integer orderId) {
        List<Integer> ids = reportInstanceMapper.selectList(
                        new LambdaQueryWrapper<ReportInstance>()
                                .eq(ReportInstance::getOrderId, orderId)
                                .eq(ReportInstance::getDeleted, 0)
                                .orderByAsc(ReportInstance::getReportId))
                .stream().map(ReportInstance::getId)
                .collect(java.util.stream.Collectors.toList());
        if (ids.size() > 1) {
            throw new org.birdbro.common.exception.BusinessException(
                    org.birdbro.common.enums.ExceptionEnum.ERROR_A0400,
                    "多报告检查单必须携带 repId（报告划分后一单多报告）: " + orderId);
        }
        if (ids.isEmpty()) {
            throw org.birdbro.lumen.core.report.service.support.ReportRefusals
                    .missingInstance(orderId);
        }
        return ids.get(0);
    }
}
