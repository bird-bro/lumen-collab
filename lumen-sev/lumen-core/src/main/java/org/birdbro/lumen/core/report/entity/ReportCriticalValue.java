package org.birdbro.lumen.core.report.entity;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import org.birdbro.common.core.base.EntityBase;

/**
 * One live critical-value event for a report (us-report-critical-value-sev): the RCP
 * closed-loop shape without infectious reporting. REPORTED means the reporting side has
 * persisted the value; CONFIRMED means clinical receipt is confirmed; CANCELLED means the
 * event was explicitly revoked and is no longer clinically active. The display text is
 * the doctor-entered finding snapshot, so history/print preserves the actual wording.
 *
 * <p>The entity lives in the kernel report domain and maps to the CONSUMER's schema table
 * under the consumer's ledger (the vendored-DDL rule - {@code us.exam_report_critical_value}
 * here).</p>
 *
 * @author birdbro
 */
@TableName("exam_report_critical_value")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class ReportCriticalValue extends EntityBase {

    /** Primary key, database auto-increment. */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** The owning order id (logical, no physical FK). */
    private Integer orderId;

    /** The owning report-instance row id (logical, no physical FK). */
    private Integer reportId;

    /** The dictionary value snapshot at report time (historical/print authority). */
    private String criticalText;

    /** The lifecycle token: REPORTED or CONFIRMED. */
    private String status;

    /** The reporting operator uid. */
    private Integer reportedBy;

    /** The reporting moment. */
    private Date reportedAt;

    /** The confirming operator uid (null until CONFIRMED). */
    private Integer confirmedBy;

    /** The confirmation moment (null until CONFIRMED; retained after cancellation). */
    private Date confirmedAt;

    /** The cancelling operator uid (null until CANCELLED). */
    private Integer cancelledBy;

    /** The cancellation moment (null until CANCELLED). */
    private Date cancelledAt;
}
