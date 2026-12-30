package org.birdbro.lumen.core.report;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import org.birdbro.lumen.core.report.entity.CaptureFile;
import org.birdbro.lumen.core.report.entity.ReportContent;
import org.birdbro.lumen.core.report.entity.ReportImage;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.mapper.CaptureFileMapper;
import org.birdbro.lumen.core.report.mapper.ReportImageMapper;
import org.birdbro.lumen.core.report.mapper.ReportInstanceMapper;

import org.birdbro.lumen.core.KernelIntegrationTestBase;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Content round-trip proof for the kernel report domain (us-report-workflow-sev batch
 * 1, task 1.2; specs/exam-report "Report Content Model" - "Content document round-trips
 * with findingsText"): the jsonb content document
 * {@code {version:1, sections:[{name, measures:[{code,label,unit,normal,value}]}]},
 * findingsText, impression} survives the mapper insert - jsonb read cycle BYTE-FAITHFUL
 * (tree-equal against the submitted document), with the findings-level prose
 * {@code findingsText} and the global {@code impression} intact alongside the template
 * sections. The v1 shape rides the TYPED jsonb handler (the kernel
 * {@code KernelJsonbTypeHandler} Types.OTHER route - real jsonb, never a double-encoded
 * quoted scalar).
 *
 * <p>The pool and paste entities get their column-mapping smoke proof (insert - re-read
 * field equality): {@code number_no} / {@code capture_file_id} naming is exactly the
 * brief's column set.</p>
 *
 * <p>Shared long-lived database: the suite sweeps its distinctive order-id band with
 * HARD DELETE (the shared-test-server discipline - soft delete is banned for sweeps),
 * before and after.</p>
 *
 * @author birdbro
 */
class ReportContentRoundTripTests extends KernelIntegrationTestBase {

    /** The suite's distinctive order-id band (never a real order, hard-swept). */
    private static final int ORDER_BASE = 910001;

    private static final int ORDER_BAND_END = 920000;

    /**
     * The submitted document (the round-trip yardstick): a 心脏 section with a two-sided
     * range normal, a text normal and a null normal, a bare-measure 肝脏 section, a
     * multi-line Chinese findingsText prose and a global impression.
     */
    private static final String CONTENT_JSON = "{"
            + "\"version\":1,"
            + "\"sections\":["
            + "{\"name\":\"心脏\",\"measures\":["
            + "{\"code\":\"AO\",\"label\":\"主动脉根部内径\",\"unit\":\"mm\","
            + "\"normal\":{\"kind\":\"range\",\"min\":19,\"max\":40},\"value\":\"34.5\"},"
            + "{\"code\":\"LAD\",\"label\":\"左房内径\",\"unit\":\"mm\","
            + "\"normal\":{\"kind\":\"text\",\"text\":\"阴性\"},\"value\":\"\"},"
            + "{\"label\":\"室间隔运动\",\"normal\":null,\"value\":\"未见明显异常\"}"
            + "]},"
            + "{\"name\":\"肝脏\",\"measures\":["
            + "{\"code\":\"LIVER\",\"label\":\"肝脏大小\",\"unit\":null,"
            + "\"normal\":{\"kind\":\"range\",\"min\":null,\"max\":5},\"value\":null}"
            + "]}"
            + "],"
            + "\"findingsText\":\"心内结构未见明显异常\\nCDFI：未见异常血流信号\","
            + "\"impression\":\"未见明显异常\"}";

    @Autowired
    private ReportInstanceMapper reportInstanceMapper;

    @Autowired
    private ReportImageMapper reportImageMapper;

    @Autowired
    private CaptureFileMapper captureFileMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    @AfterEach
    void sweepSuiteBand() {
        // hard DELETE only (the shared-test-server discipline) - images/captures first
        // (they reference the report/order rows logically)
        jdbcTemplate.update("DELETE FROM exam_report_image WHERE report_id IN "
                + "(SELECT id FROM exam_report_document WHERE order_id >= ? AND order_id < ?)",
                ORDER_BASE, ORDER_BAND_END);
        jdbcTemplate.update("DELETE FROM exam_capture_file WHERE order_id >= ? AND order_id < ?",
                ORDER_BASE, ORDER_BAND_END);
        jdbcTemplate.update("DELETE FROM exam_report_document WHERE order_id >= ? AND order_id < ?",
                ORDER_BASE, ORDER_BAND_END);
    }

    @Test
    void contentDocumentRoundTripsWithFindingsTextIntact() throws Exception {
        ReportContent submitted = objectMapper.readValue(CONTENT_JSON, ReportContent.class);
        ReportInstance instance = ReportInstance.builder()
                .orderId(ORDER_BASE + 1)
                .status("IN_DIAGNOSIS")
                .content(submitted)
                .itemIds(java.util.List.of(101))
                .build();
        reportInstanceMapper.insert(instance);
        assertNotNull(instance.getId(), "the auto-increment id must ride back on the entity");

        ReportInstance reloaded = reportInstanceMapper.selectById(instance.getId());
        assertNotNull(reloaded);
        assertNotNull(reloaded.getContent(), "the content document must come back typed");

        // byte-faithful: the re-read document serializes tree-equal against the
        // submitted document. Both sides pass through the same Jackson route (the
        // content classes' NON_NULL face - explicit-null KEYS in the submitted JSON
        // carry no data and drop out on both sides equally, so what is compared is
        // exactly the surviving data: sections/measures/normals/values verbatim).
        String canonicalSubmitted = objectMapper.writeValueAsString(
                objectMapper.readValue(CONTENT_JSON, ReportContent.class));
        JsonNode submittedTree = objectMapper.readTree(canonicalSubmitted);
        JsonNode reloadedTree = objectMapper.readTree(
                objectMapper.writeValueAsString(reloaded.getContent()));
        assertEquals(submittedTree, reloadedTree,
                "the content document must round-trip tree-equal (sections/measures/"
                + "normals/values verbatim)");

        // the prose homes are intact alongside the template sections
        assertEquals("心内结构未见明显异常\nCDFI：未见异常血流信号",
                reloaded.getContent().getFindingsText(), "findingsText must survive verbatim");
        assertEquals("未见明显异常", reloaded.getContent().getImpression(),
                "impression must survive verbatim");
        assertEquals(Integer.valueOf(1), reloaded.getContent().getVersion(),
                "the v1 version marker must survive");
    }

    @Test
    void poolAndPasteRowsMapByColumns() {
        CaptureFile capture = CaptureFile.builder()
                .orderId(ORDER_BASE + 2)
                .url("http://integration/us/captures/frame-1.png")
                .mime("image/png")
                .fileName("frame-1.png")
                .build();
        captureFileMapper.insert(capture);
        assertNotNull(capture.getId());

        CaptureFile reloadedCapture = captureFileMapper.selectById(capture.getId());
        assertNotNull(reloadedCapture);
        assertEquals(Integer.valueOf(ORDER_BASE + 2), reloadedCapture.getOrderId(),
                "the pool row's order anchor must map by columns");
        assertEquals("http://integration/us/captures/frame-1.png", reloadedCapture.getUrl());
        assertEquals("image/png", reloadedCapture.getMime());
        assertEquals("frame-1.png", reloadedCapture.getFileName());

        ReportInstance instance = ReportInstance.builder()
                .orderId(ORDER_BASE + 3)
                .status("IN_DIAGNOSIS")
                .itemIds(java.util.List.of(101))
                .build();
        reportInstanceMapper.insert(instance);

        ReportImage image = ReportImage.builder()
                .reportId(instance.getId())
                .captureFileId(capture.getId())
                .url("http://integration/us/captures/frame-1.png")
                .numberNo(1)
                .build();
        reportImageMapper.insert(image);
        assertNotNull(image.getId());

        ReportImage reloadedImage = reportImageMapper.selectOne(
                new LambdaQueryWrapper<ReportImage>()
                        .eq(ReportImage::getReportId, instance.getId())
                        .eq(ReportImage::getCaptureFileId, capture.getId()));
        assertNotNull(reloadedImage, "the paste row must read back through its pair query");
        assertEquals(Integer.valueOf(1), reloadedImage.getNumberNo(),
                "the print-layout sequence must map by columns (number_no)");
        assertEquals("http://integration/us/captures/frame-1.png", reloadedImage.getUrl());
    }
}
