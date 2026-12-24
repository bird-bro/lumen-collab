package org.birdbro.lumen.us.station.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The patient-snapshot PATCH on the amend wire (user ruling 2026-12-08: the report
 * workbench's 信息修改 writes back to the registration order - the EIS
 * ModifyInfoDialog shape). NULL fields are IGNORED (a field-level patch, never a
 * 1:1 replace - the doctor corrects one typo at a time); the merge lands inside the
 * amend transaction (the device-stamp pattern).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UsPatientSnapshotPatch {

    /** The patient name. */
    private String name;

    /** The gender dict token (the 1004 catalog). */
    private Integer gender;

    /** The age text (the snapshot's free-form age, e.g. 56岁). */
    private String age;

    /** The 影像号 (the EMPI patient id). */
    private String patId;

    /** The 门诊号 (the outpatient card number). */
    private String cardNo;

    /** The 住院号. */
    private String admissionNumber;

    /** The 床位号. */
    private String bedNumber;

    /** The contact phone. */
    private String phone;
}
