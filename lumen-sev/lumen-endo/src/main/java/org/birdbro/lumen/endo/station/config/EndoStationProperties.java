package org.birdbro.lumen.endo.station.config;

import org.birdbro.lumen.core.station.StationRegistrationDescriptor;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

/**
 * Deployment-declared ENDO department binding. No committed default: an absent id is
 * the kernel's fail-closed state.
 *
 * @author birdbro
 */
@Data
@Component
@ConfigurationProperties(prefix = "lumen.endo")
public class EndoStationProperties implements StationRegistrationDescriptor {

    private Long departmentId;

    @Override
    public String getStationCode() {
        return "endo";
    }

    @Override
    public String getModality() {
        return "ENDO";
    }
}
