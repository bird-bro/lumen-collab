package org.birdbro.lumen.us.station.config;

import org.birdbro.lumen.core.station.StationRegistrationDescriptor;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

/**
 * The US station deployment properties, implementing the kernel's
 * {@link StationRegistrationDescriptor} (workstation-station-kernel-sev design D2):
 * the knobs the DEPLOYMENT declares about which department this station serves. The
 * committed yml ships NO default ON PURPOSE - an absent binding reads as NULL and the
 * consumers fail closed (the room directory answers empty, every create is refused
 * 检查室不存在或未启用) - the station never guesses a department. The department CODE is
 * canonical; the ID getter remains only as a legacy fallback. The US property namespace
 * stays host-side; the kernel never reads {@code lumen.us.*}.
 *
 * @author birdbro
 */
@Data
@Component
@ConfigurationProperties(prefix = "lumen.us")
public class UsStationProperties implements StationRegistrationDescriptor {

    /**
     * The stable, immutable department code (department-code-binding). This is the
     * canonical binding; NULL/blank falls back to the legacy station department id.
     */
    private String departmentCode;

    /**
     * The legacy deployment-local department id; used only when no code is configured.
     */
    private Long stationDeptId;

    /** The station's code (descriptor identity label; unset in v1 deployments). */
    private String stationCode;

    /** The station's DICOM modality token (descriptor identification only). */
    private String modality;

    @Override
    public Long getDepartmentId() {
        return stationDeptId;
    }
}
