package org.birdbro.lumen.core.report.dto;

import java.util.Date;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One row of the multi-report compare candidate page (us-multi-report-compare-sev):
 * a signed US report with the compare-list fields from the ORDER aggregate and the
 * instance's signed state. The row anchors the compare detail read by {@code reportId}.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportCompareCandidate {

    /** The report row id (the compare detail read's anchor). */
    private Integer reportId;

    /** The owning order id. */
    private Integer orderId;

    /** The patient uid (exam_order.patient_uid). */
    private Integer patUid;

    /** 患者姓名 (the order's exam-time snapshot). */
    private String patientName;

    /** 检查时性别 (the order's exam-time snapshot). */
    private Integer gender;

    /** 检查项目 (the order's exam_items item-name snapshots). */
    private String examItemName;

    /** 报告医师 uid (the submit-sign stamp). */
    private Integer signedBy;

    /** 报告医师姓名 (resolved through the system user directory; null on degrade). */
    private String signedByName;

    /** 诊断时刻 (the submit moment; the default sort key). */
    private Date signedAt;

    /** 检查号 (exam_order.accession_no). */
    private String accessionNo;

    /** 检查时间 (exam_order.booking_time). */
    private Date bookingTime;

    /** The signed-state token: COMPLETED or PRINTED. */
    private String status;
}
