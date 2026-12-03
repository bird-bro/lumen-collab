package org.birdbro.lumen.system.setting.entity;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One section of {@link RepTempContent} (design D2, v3 per rep-temp-content-v3
 * 2026-12-03): a free-text 节名 anchor plus optional measurement rows. measures is
 * OPTIONAL - a bare section (e.g. an endoscopy 节 with no measurement rows) carries
 * {@code null} measures verbatim (round-trip keeps nulls, never []). The section
 * object carries NO prose: the v2 {@code finding} (节内所见) key is retired (the
 * per-section prose died with the v2 shape - the template's single 所见 rides the
 * finding COLUMN). The retired key is NOT silently stripped - the {@link
 * #captureRetiredKey} any-setter routes it into {@link #retiredKeys} and the
 * service guard rejects the write naming the field.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RepTempSection {

    /** 节名（自由文本,必填 - 超声/内镜/放射共用,无器官词表绑定）. */
    @NotBlank(message = "分节 name 不能为空")
    private String name;

    /** 测量项行（可空/可空数组 - 任何节可挂）. */
    @Valid
    private List<RepTempMeasure> measures;

    /**
     * The retired v2 wire keys captured at binding (transient - never serialized,
     * never persisted): the service guard rejects the v2-shaped write naming the
     * field instead of silently stripping it.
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
