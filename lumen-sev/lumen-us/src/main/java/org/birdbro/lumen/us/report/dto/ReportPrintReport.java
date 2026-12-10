package org.birdbro.lumen.us.report.dto;

import java.util.List;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The print pipeline's REPORT DATA payload (report-print-template batch 3; the
 * renderer shell's {@code report} contract VERBATIM - {@code window.__PRINT_DATA__
 * = {config, report}}): patient-strip fields, the content document (sections +
 * measures with the RENDERED range text + the over-range verdicts, the prose pair
 * under the renderer's {@code findings} key), the number_no-ordered images (browser
 * {@code url} face for the view; {@code dataUri} face for the PDF archive), the
 * signing trio and the footer's print time. Field KEYS are the renderer's own
 * contract ({@code findings}/{@code imgno}/...), never the entity names - one data
 * source for the print view, the paper print and the archive.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportPrintReport {

    /** Patient-strip fields keyed by the renderer's strip contract (name/gender/age/
     *  imgno/accno/cardno/admissionNumber/bedNumber/room/device/applydoc/diag/examitem;
     *  admissionNumber+bedNumber ride as raw parts - the renderer joins 住院号/床号
     *  as ONE merged unit, genderAge-style; absent sources ride null). */
    private Map<String, Object> patientStrip;

    /** The content document under the renderer's {@code content} key. */
    private Content content;

    /** The paste list, numberNo ascending (the print layout's sequence). */
    private List<Image> images;

    /** The 部位标识图 (the impression row's right column; the EIS-lineage flattened
     *  site-map canvas - base image + markers composited at writing time. No v1 US
     *  source - rides null until the endo域 fills it). */
    private Image sketch;

    /** Signing fields keyed by the pendant contract (reportDoctor/recordDoctor/
     *  reportTime; 记录医生 has no v1 data source and rides null - 空值渲染空白). */
    private Map<String, Object> signing;

    /** Critical-value mark (no v1 US data source - null). */
    private String critical;

    /** The footer's 打印时间 (the print/print-view call moment). */
    /** The action's 打印时间 (formatted "yyyy-MM-dd HH:mm:ss" — the render
     *  contract carries strings; a raw Date serializes as an epoch number). */
    private String printTime;

    /** The renderer's {@code content: {sections, findings, impression}} shape. */
    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Content {

        /** The measure sections (order preserved from the content document). */
        private List<Section> sections;

        /** 影像学所见 (the content document's findingsText under the renderer's key). */
        private String findings;

        /** 影像学意见. */
        private String impression;
    }

    /** One measure section (the renderer's {@code {name, measures[]}} shape). */
    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Section {

        /** Section caption. */
        private String name;

        /** The section's measures, document order. */
        private List<Measure> measures;
    }

    /** One measure row of the measure table (the renderer's fixed four-column group). */
    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Measure {

        /** 显示名 (falls back to the code anchor when the label is blank). */
        private String name;

        /** The operator's value (raw string). */
        private String value;

        /** The RENDERED normal-range text (the 参考范围 column; null = no range). */
        private String normal;

        /** 单位. */
        private String unit;

        /** The over-range verdict (rule #10 flags - print red, never a blocker). */
        private boolean overRange;

        /** The verdict's direction for the print table's arrow (high/low; null
         *  in-range - computed beside the verdict in UsReportPrintData). */
        private String direction;
    }

    /** One pasted image (the renderer's {@code {url | dataUri}} shape). */
    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Image {

        /** The print-layout sequence. */
        private Integer numberNo;

        /** The staged source file id (the dataUri conversion's mime anchor). */
        private Integer captureFileId;

        /** The image fetch url (the browser outlets' face). */
        private String url;

        /** The base64 data URI (the PDF archive's face - no sidecar network access). */
        private String dataUri;
    }
}
