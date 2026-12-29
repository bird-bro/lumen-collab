package org.birdbro.lumen.core.report.entity;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The report instance's jsonb content document (specs/exam-report "Report Content
 * Model"; us-report-workflow-sev batch 1 task 1.2): {@code {version:1, sections:[{name,
 * measures:[{code,label,unit,normal,value}]}], findingsText, impression}} - the
 * rep-template content model (archived) extended with the findings-level free-text
 * field {@code findingsText} (user ruling #9: 描述统一写所见, 逐节文字输入撤场 - the
 * findings text is the single prose home outside measure sections, NOT a pseudo
 * section). Sections ride the applied template: the writing surface cannot add/remove/
 * reorder sections, so the server persists sections AS SUBMITTED without structure
 * mutations, and measure {@code unit}/{@code normal} stay the template-defined
 * read-only anchors while {@code value} is the only operator-writable field.
 *
 * <p>Lives in the kernel report domain's entity package ON PURPOSE: the shape IS the
 * persisted entity field (the {@code exam_report_document.content} jsonb projection through the
 * kernel's Types.OTHER jsonb handler) and the validator's input at once. A document
 * with an unknown {@code version} is rejected (version pin, the validator's
 * assertContentVersion); unknown JSON FIELDS are ignored on parse - a client echoing
 * an extra template key must not turn a draft save into a mapper-level parse error
 * (the contract face stays the declared fields).</p>
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReportContent {

    /** The content version pin (恒为 1 - the validator rejects anything else). */
    private Integer version;

    /** The template-riding sections (order/name structure owned by the template). */
    private List<ReportSection> sections;

    /** 描述所见 (the single findings-level prose home, ruling #9 - not a pseudo section). */
    private String findingsText;

    /** 全局结论 impression. */
    private String impression;

    /**
     * The applied writing-template id (report-print-template batch 3) - the DRAFT
     * REQUEST's additive field, READ-ONLY on the JSON face: the request may carry it,
     * but it never serializes back into the persisted content jsonb (the instance
     * column {@code rep_temp_id} is its only store).
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private Integer repTempId;
}
