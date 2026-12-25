package org.birdbro.lumen.us.station.dto;

import io.swagger.annotations.ApiModelProperty;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import org.birdbro.lumen.core.station.dto.RegistrationCreateRequest;
import org.birdbro.lumen.us.station.entity.UsRegistrationExt;

/**
 * The US create-order body: the shared kernel request plus the US extension block
 * (workstation-station-kernel-sev design D3 - the US request subclass serializes the
 * existing ext shape; the wire contract is unchanged). The kernel flow consumes the
 * parent type; the ext block reaches the flow only through the
 * {@code StationRegistrationExtPort} seam.
 *
 * @author birdbro
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class UsRegistrationCreateRequest extends RegistrationCreateRequest {

    @ApiModelProperty("US 扩展块（妊娠状态/孕周/备注，可选）")
    private UsRegistrationExt ext;
}
