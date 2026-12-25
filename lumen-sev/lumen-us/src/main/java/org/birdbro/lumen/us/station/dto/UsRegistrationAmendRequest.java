package org.birdbro.lumen.us.station.dto;

import io.swagger.annotations.ApiModelProperty;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import org.birdbro.lumen.core.station.dto.RegistrationAmendRequest;
import org.birdbro.lumen.us.station.entity.UsRegistrationExt;

/**
 * The US amend-order body: the shared kernel request plus the US extension block
 * (workstation-station-kernel-sev design D3). The ext block rides the
 * {@code StationRegistrationExtPort} seam - 1:1 full-replace inside the amend
 * transaction, exactly as before the kernel move.
 *
 * @author birdbro
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class UsRegistrationAmendRequest extends RegistrationAmendRequest {

    @ApiModelProperty("US 扩展块（妊娠状态/孕周/备注/申请三元组，1:1 全量更新；缺省=不动 ext）")
    private UsRegistrationExt ext;
}
