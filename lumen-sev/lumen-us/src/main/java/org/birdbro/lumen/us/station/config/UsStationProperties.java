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
 * 检查室不存在或未启用) - the station never guesses a department. The US property namespace
 * stays host-side; the kernel never reads {@code lumen.us.*}.
 *
 * @author birdbro
 */
@Data
@Component
@ConfigurationProperties(prefix = "lumen.us")
public class UsStationProperties implements StationRegistrationDescriptor {

    /**
     * The department this station serves (the room-directory scope + the create-time
     * room validation match field). NULL = unbound (fail closed everywhere).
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
