package org.birdbro.lumen.core.report.dto;

import java.util.Date;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One row of the cross-order history list (us-report-workflow-sev batch 4, tasks
 * 4.2/4.3; specs/exam-report "Cross-Order History Read" - the compare-drawer's list
 * fields): the patient's (历史检查) or same-name OTHER patients' (同名检查) COMPLETED
 * reports, newest first. The patient identity and the exam item come from the ORDER
 * aggregate's exam-time snapshots (the {@code exam_order.patient_snapshot} jsonb + the
 * {@code exam_items} name snapshots - the patient-domain no-redundant-snapshot decision:
 * the read JOINS the order, it never copies patient data); the 报告医生 display name
 * resolves the {@code signed_by} uid through the system user directory seam (degrading
 * to null on a directory failure - the registrar-column precedent); {@code reportId}
 * anchors the detail read ({@code GET /api/v1/us/reports/history/{reportId}}).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportHistoryItem {

    /** The report row id (the detail read's anchor). */
    private Integer reportId;

    /** The owning order id (the cross-order anchor - the read joins exam_order). */
    private Integer orderId;

    /** The patient uid (exam_order.patient_uid - the identity anchor). */
    private Integer patUid;

    /** 患者姓名 (the order's exam-time snapshot - never a copied patient row). */
    private String patientName;

    /** 检查时性别 (the order snapshot - the drawer's identity column). */
    private Integer gender;

    /** 影像号 (the order snapshot's patId - the compare card's identity row). */
    private String patId;

    /** 检查项目 (the order's exam_items item-name snapshots, distinct, in order). */
    private String examItemName;

    /** 报告医师 uid (the submit-sign stamp). */
    private Integer signedBy;

    /** 报告医师姓名 (resolved through the system user directory; null on degrade). */
    private String signedByName;

    /** 诊断时刻 (the submit moment - the sort key, newest first). */
    private Date signedAt;

    /** 检查号 (exam_order.accession_no). */
    private String accessionNo;

    /**
     * 检查时间 (exam_order.booking_time - the 检查时间锚; the booking window's filter
     * anchor, so the drawer's displayed time matches the picked window).
     */
    private Date bookingTime;
}
