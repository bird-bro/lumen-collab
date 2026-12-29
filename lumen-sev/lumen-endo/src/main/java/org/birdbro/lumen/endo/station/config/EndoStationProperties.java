package org.birdbro.lumen.endo.station.config;

import org.birdbro.lumen.core.station.StationRegistrationDescriptor;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

/**
 * Deployment-declared ENDO department binding. The stable department code is canonical;
 * the legacy id remains only for compatibility. No committed default: an absent binding is
 * the kernel's fail-closed state.
 *
 * @author birdbro
 */
@Data
@Component
@ConfigurationProperties(prefix = "lumen.endo")
public class EndoStationProperties implements StationRegistrationDescriptor {

    /**
     * The stable, immutable department code (department-code-binding). This is the
     * canonical binding; NULL/blank falls back to the legacy department id.
     */
    private String departmentCode;

    /**
     * The legacy deployment-local department id; used only when no code is configured.
     */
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
