package org.birdbro.lumen.core.station;

/**
 * The department deployment descriptor a station host supplies to the shared
 * registration kernel (workstation-station-kernel-sev design D2): the knobs the
 * DEPLOYMENT declares about which department this station serves. The descriptor
 * replaces US-named property keys - the shared library never reads a department
 * namespace ({@code lumen.us.*}).
 *
 * <p>Fail-closed contract: the department CODE is canonical and is resolved to the
 * current enabled department. The legacy ID getter is retained only for compatibility
 * when no code is configured. No resolvable code/id means the station is UNBOUND - the
 * room directory answers empty and order creation is refused (检查室不存在或未启用);
 * no default department is ever substituted.</p>
 *
 * <p>{@link #getModality()} identifies the station's DICOM modality token; it does
 * NOT override the setting-catalog item-level modality tokens used for accession
 * issuance and slot validation.</p>
 *
 * @author birdbro
 */
public interface StationRegistrationDescriptor {

    /**
     * The station's code (a deployment identity label; informational in v1).
     */
    String getStationCode();

    /**
     * The stable, immutable department code (department-code-binding). This is the
     * canonical binding; NULL/blank falls back to the legacy department id.
     */
    default String getDepartmentCode() {
        return null;
    }

    /**
     * The legacy deployment-local department id. It is used only when no department
     * code is configured; NULL without a resolvable code = unbound (fail closed).
     */
    Long getDepartmentId();

    /**
     * The station's DICOM modality token (identification only; item-level tokens win).
     */
    String getModality();
}
