package org.birdbro.lumen.feign.system;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The INTERNAL personal report-template create request on the Feign wire
 * (us-template-personal-sev): one private template leaf written by the US service on
 * behalf of a report operator. The owner is explicit because the internal family has
 * no JWT session; the caller derives it from the operator's JWT.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class RepTempInternalPersonalCreateRequest {

    /** 归属人 uid (the report operator resolved by the calling service). */
    private Integer ownerUid;

    /** 检查类型 (dict 1024 value, e.g. US). */
    private String modality;

    /** 上级个人目录 (nullable at the personal tree root). */
    private Integer upId;

    /** 模板名称. */
    private String name;

    /** 影像学表现（可空）. */
    private String finding;

    /** 影像学意见（可空）. */
    private String impression;

    /** 结构化分节骨架 (nullable = prose; non-empty must be valid v3 sections). */
    private List<RepTempInternalSection> sections;
}
