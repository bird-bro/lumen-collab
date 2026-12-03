package org.birdbro.lumen.feign.system;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The INTERNAL report-template content on the Feign wire (us-report-workflow-sev batch
 * 4, task 4.1): the rep-template content model (the v3 measurement skeleton -
 * sections/measures/normals) PLUS the template's finding/impression prose pair
 * (rep-temp-content-v3 2026-12-03 add-only - the apply backfills the writing
 * surface's 影像学所见/影像学意见 textareas from it, the doctor never retypes it)
 * the US report surface reads over Feign - the provider side is
 * {@code /api/v1/setting/internal/rep-temps/{id}/content}. The template {@code
 * version} rides the TEMPLATE content's own pin (3 - the v3 measurement skeleton);
 * the consumer maps it into the REPORT content skeleton whose version pin is 1. A
 * null answer (missing / deleted / private / folder / prose rows) is the honest
 * omission - the omission IS the degrade; the consumer fail-closes on it (an empty
 * skeleton would destroy the operator's sections on confirm).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class RepTempInternalContent {

    /** Template node id (rep_temp.id). */
    private Integer id;

    /** 模板名. */
    private String name;

    /** Template content version (the v3 measurement-skeleton pin). */
    private Integer version;

    /** 分节列表 (the v3 measurement-skeleton face; retired v2 prose keys dropped). */
    private List<RepTempInternalSection> sections;

    /** 影像学表现（模板列,可空 - the apply backfills the findings textarea from it）. */
    private String finding;

    /** 影像学意见（模板列,可空 - the apply backfills the impression textarea from it）. */
    private String impression;
}
