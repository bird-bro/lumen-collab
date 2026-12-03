package org.birdbro.lumen.setting.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import org.birdbro.lumen.setting.entity.RepTempSection;

/**
 * The INTERNAL report-template content on the wire (us-report-workflow-sev batch 4,
 * task 4.1; design decision 4): one template's archived content model
 * (sections/measures/normals) the US report surface reads over the internal family
 * {@code /api/v1/setting/internal/rep-temps/{id}/content} - the skeleton source the
 * apply action rebuilds the section area from (ruling #9: the server exposes template
 * content, the client owns the confirm-before-overwrite dialog). The {@code version}
 * rides the TEMPLATE content's own pin (2 - the archived v2 shape); the consumer maps
 * it into the REPORT content skeleton whose version pin is 1. Sections reuse the
 * entity face ({@link RepTempSection} - the archived model's own shape; the
 * per-section prose keys ride null and the consumer's mirror drops unknown wire keys).
 * Only live PUBLIC structured TEMPLATE rows answer - missing / deleted / private /
 * folder / prose rows answer {@code data = null} (200 envelope), the omission IS the
 * degrade; the consumer fail-closes on it. The consumer side mirrors this face as
 * {@code org.birdbro.lumen.feign.system.RepTempInternalContent}.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RepTempInternalContent {

    /** Template node id (rep_temp.id). */
    private Integer id;

    /** 模板名. */
    private String name;

    /** Template content version (the archived v2 pin). */
    private Integer version;

    /** 分节列表 (the archived model face). */
    private List<RepTempSection> sections;
}
