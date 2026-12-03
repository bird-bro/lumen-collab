package org.birdbro.lumen.system.setting.entity;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.validation.Valid;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Structured section content of a report template ({@code rep_temp.content},
 * rep-template-structured-content design D2, v3 per rep-temp-content-v3
 * 2026-12-03): the department-AGNOSTIC section model - a section's {@code name} is
 * free text (超声填 心脏/肝脏, 内镜填 食道/胃, 放射填 右肺上叶 - no organ/part
 * vocabulary binding) and any section of any modality MAY carry measures. Lives in
 * the entity package ON PURPOSE: the contract object {@link RepTemp} (the page
 * response) serializes the entity directly, so this shape IS the contract face.
 * The measurement skeleton carries NO prose: the v2 {@code impression} key and the
 * per-section {@code finding} key are retired (the finding/impression COLUMNS carry
 * the pair on every template form - the D1 exclusivity is retired). {@code version}
 * is the shape contract and is pinned to 3 (service-layer assert; the V63 one-shot
 * migration converged the stored v2 rows).
 *
 * <p>Validation rides the Bean Validation cascade (@Valid on the DTOs): section
 * non-emptiness + nested name/code/label blanks; the service layer asserts what
 * Bean Validation cannot place (version pin, retired-key rejection, directory
 * refusal). The retired v2 keys are NOT silently stripped - the {@link
 * #captureRetiredKey} any-setter routes the wire keys the deleted fields used to
 * hold into {@link #retiredKeys}, and the service guard rejects the write NAMING
 * the field.</p>
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RepTempContent {

    /** 结构版本（当前恒为 3 - 服务层断言,V47 版本号即形状契约先例）. */
    @NotNull(message = "content.version 不能为空")
    private Integer version;

    /** 分节列表（content 携带时必填非空 - @NotEmpty）. */
    @Valid
    @NotEmpty(message = "content.sections 不能为空")
    private List<RepTempSection> sections;

    /**
     * The retired v2 wire keys captured at binding (transient - never serialized,
     * never persisted): the service guard rejects the v2-shaped write naming the
     * field instead of silently stripping it. Plain-unknown keys ride here too and
     * are ignored (behavior unchanged outside the declared rejection).
     */
    @JsonIgnore
    private transient Map<String, Object> retiredKeys;

    /** Jackson any-setter route for the keys the retired entity fields used to hold. */
    @JsonAnySetter
    void captureRetiredKey(String key, Object value) {
        if (retiredKeys == null) {
            retiredKeys = new LinkedHashMap<>();
        }
        retiredKeys.put(key, value);
    }
}
