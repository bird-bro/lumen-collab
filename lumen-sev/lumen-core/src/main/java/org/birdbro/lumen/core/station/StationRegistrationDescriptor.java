package org.birdbro.lumen.core.station;

/**
 * The department deployment descriptor a station host supplies to the shared
 * registration kernel (workstation-station-kernel-sev design D2): the knobs the
 * DEPLOYMENT declares about which department this station serves. The descriptor
 * replaces US-named property keys - the shared library never reads a department
 * namespace ({@code lumen.us.*}).
 *
 * <p>Fail-closed contract: a NULL {@link #getDepartmentId()} means the station is
 * UNBOUND - the room directory answers empty and order creation is refused
 * (检查室不存在或未启用); no default department is ever substituted.</p>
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
     * The department this station serves (the room-directory scope + the create-time
     * room validation match field). NULL = unbound (fail closed everywhere).
     */
    Long getDepartmentId();

    /**
     * The station's DICOM modality token (identification only; item-level tokens win).
     */
    String getModality();
}
