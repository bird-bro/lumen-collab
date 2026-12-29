package org.birdbro.lumen.core.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One record-doctor picker option (us-report-record-doctor-sev): the report workbench's
 * slim directory projection - uid plus backend-resolved display name only. The provider's
 * signature path stays print-domain data and never rides the picker wire.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RecordDoctorOption {

    /** The selectable user uid (the value persisted on {@code exam_report_document.record_by}). */
    private Integer uid;

    /** The backend-resolved display name. */
    private String name;
}
