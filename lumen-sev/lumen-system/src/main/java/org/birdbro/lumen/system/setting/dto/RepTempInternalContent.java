package org.birdbro.lumen.system.setting.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import org.birdbro.lumen.system.setting.entity.RepTempSection;

/**
 * The INTERNAL report-template content on the wire (us-report-workflow-sev batch 4,
 * task 4.1; design decision 4): one template's content model (the v3 measurement
 * skeleton - sections/measures/normals) PLUS the template's finding/impression prose
 * pair, read by the US report surface over the internal family
 * {@code /api/v1/setting/internal/rep-temps/{id}/content} - the skeleton source the
 * apply action rebuilds the section area from, and the fixed pair the apply
 * backfills the 影像学所见/影像学意见 textareas from (rep-temp-content-v3
 * 2026-12-03: content 只存分节，所见/意见统一两列 - the pair is add-only on this
 * face, the doctor never retypes it). The {@code version} rides the TEMPLATE
 * content's own pin (3 - the v3 measurement skeleton); the consumer maps it into
 * the REPORT content skeleton whose version pin is 1. Sections reuse the entity face
 * ({@link RepTempSection} - the v3 model's own shape; the consumer's mirror drops
 * unknown wire keys). Only live PUBLIC structured TEMPLATE rows answer - missing /
 * deleted / private / folder / prose (content NULL) rows answer {@code data = null}
 * (200 envelope), the omission IS the degrade; the consumer fail-closes on it. The
 * consumer side mirrors this face as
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

    /** Template content version (the v3 measurement-skeleton pin). */
    private Integer version;

    /** 分节列表 (the v3 measurement skeleton face - sections carry name + measures). */
    private List<RepTempSection> sections;

    /** 影像学表现（模板列,可空 - the apply backfills the findings textarea from it）. */
    private String finding;

    /** 影像学意见（模板列,可空 - the apply backfills the impression textarea from it）. */
    private String impression;
}
