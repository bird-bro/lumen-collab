package org.birdbro.lumen.us.report.service.impl;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import org.birdbro.common.core.R;
import org.birdbro.lumen.core.report.entity.CaptureFile;
import org.birdbro.lumen.core.report.entity.ReportPrintLog;
import org.birdbro.lumen.core.report.mapper.CaptureFileMapper;
import org.birdbro.lumen.core.report.mapper.ReportPrintLogMapper;
import org.birdbro.lumen.feign.render.RenderClient;
import org.birdbro.lumen.feign.system.PrintTemplateResolved;
import org.birdbro.lumen.feign.system.SettingPrintTemplateApi;
import org.birdbro.lumen.us.report.dto.ReportPrintReport;
import org.birdbro.lumen.us.report.dto.ReportPrintView;
import org.birdbro.lumen.us.report.service.UsReportPrintArchiveService;
import org.birdbro.lumen.us.report.service.UsReportPrintService;

/**
 * {@link UsReportPrintArchiveService} implementation (report-print-template batch 3,
 * task 3.4, design D2): the renderer shell + template config arrive through the
 * internal Feign reads, the report payload through THIS service family's print view
 * (one data source for every outlet - the pipeline-spec rule), images embed as base64
 * data URIs read from the upload tree (the sidecar has no network access and no auth
 * bypass), and the payload injects into the shell's {@code window.__PRINT_DATA__}
 * seam before the sidecar POST. The PDF lands under upload.home print-pdf/yyyy/MM/dd/
 * and the log row settles ARCHIVED/FAILED - FAILED for EVERY degrade (null config,
 * null shell, sidecar unreachable, storage error), never an exception into the
 * caller.
 *
 * <p>The payload JSON escapes {@code <} as {@code \\u003C}: an operator's findings
 * text containing {@code </script>} must not break out of the shell's script seam.</p>
 *
 * @author birdbro
 */
@Service
public class UsReportPrintArchiveServiceImpl implements UsReportPrintArchiveService {

    /** The shell's payload seam (print-shell.html; an asset drift fails the archive). */
    static final String DATA_SEAM = "window.__PRINT_DATA__ = window.__PRINT_DATA__ || null;";

    /** The upload-tree folder the archived PDFs live under (mirrors the URL tree). */
    static final String PDF_URL_DIR = "/profile/print-pdf/";

    private static final org.slf4j.Logger log =
            org.slf4j.LoggerFactory.getLogger(UsReportPrintArchiveServiceImpl.class);

    /** Disk root of the upload tree - completed into the /profile/** read-back. */
    @Value("${upload.home}")
    private String uploadHome;

    @Autowired
    private UsReportPrintService usReportPrintService;

    @Autowired
    private SettingPrintTemplateApi settingPrintTemplateApi;

    @Autowired
    private RenderClient renderClient;

    @Autowired
    private ReportPrintLogMapper reportPrintLogMapper;

    @Autowired
    private CaptureFileMapper captureFileMapper;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public void archive(Integer orderId, Integer logId) {
        try {
            settleArchived(logId, doArchive(orderId));
        } catch (Exception degraded) {
            log.warn("PDF 归档降级（打印已成功）: orderId={}, logId={}, 原因={}",
                    orderId, logId, degraded.getMessage());
            settleFailed(logId);
        } catch (Error fatal) {
            log.error("PDF 归档致命错误: orderId={}, logId={}", orderId, logId, fatal);
            throw fatal;
        }
    }

    /** The happy path: assemble → render → store, returning the PDF's fetch url. */
    private String doArchive(Integer orderId) throws Exception {
        ReportPrintView view = usReportPrintService.printView(orderId);
        if (view == null || view.getTemplate() == null
                || view.getTemplate().getConfig() == null) {
            throw new IllegalStateException("打印模板解析降级，无配置可渲染");
        }
        R<String> shellAnswer = settingPrintTemplateApi.getRendererShell();
        String shell = shellAnswer == null ? null : shellAnswer.getData();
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

    /** Settles the log row ARCHIVED with the pdf url (the archive's own transaction). */
    private void settleArchived(Integer logId, String pdfUrl) {
        ReportPrintLog patch = new ReportPrintLog();
        patch.setId(logId);
        patch.setPdfUrl(pdfUrl);
        patch.setArchiveStatus(ReportPrintLog.ARCHIVE_ARCHIVED);
        reportPrintLogMapper.updateById(patch);
    }

    /** Settles the log row FAILED (pdf_url stays null - the state IS the record). */
    private void settleFailed(Integer logId) {
        try {
            ReportPrintLog patch = new ReportPrintLog();
            patch.setId(logId);
            patch.setArchiveStatus(ReportPrintLog.ARCHIVE_FAILED);
            reportPrintLogMapper.updateById(patch);
        } catch (Exception e) {
            log.error("归档失败态回写失败: logId={}", logId, e);
        }
    }
}
