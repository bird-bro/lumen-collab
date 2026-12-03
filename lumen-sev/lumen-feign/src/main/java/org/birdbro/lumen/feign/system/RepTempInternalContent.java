package org.birdbro.lumen.feign.system;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The INTERNAL report-template content on the Feign wire (us-report-workflow-sev batch
 * 4, task 4.1): the archived rep-template content model (sections/measures/normals)
 * the US report surface reads over Feign - the provider side is
 * {@code /api/v1/setting/internal/rep-temps/{id}/content}. The template {@code version}
 * rides the TEMPLATE content's own pin (2 - the archived v2 shape); the consumer maps
 * it into the REPORT content skeleton whose version pin is 1. A null answer (missing /
 * deleted / private / folder / prose rows) is the honest omission - the omission IS
 * the degrade; the consumer fail-closes on it (an empty skeleton would destroy the
 * operator's sections on confirm).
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

    /** Template content version (the archived v2 pin). */
    private Integer version;

    /** 分节列表 (the archived model face; per-section prose keys dropped). */
    private List<RepTempInternalSection> sections;
}
