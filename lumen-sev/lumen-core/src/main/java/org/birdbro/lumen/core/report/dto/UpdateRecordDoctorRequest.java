package org.birdbro.lumen.core.report.dto;

import javax.validation.constraints.NotNull;

import lombok.Data;

/**
 * The record-doctor picker's update body (us-report-record-doctor-sev): uid only. The
 * display name is never trusted from the browser.
 *
 * @author birdbro
 */
@Data
public class UpdateRecordDoctorRequest {

    /** The selected record doctor uid. */
    @NotNull(message = "记录医生不能为空")
    private Integer recordBy;
}
