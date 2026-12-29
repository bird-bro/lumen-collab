package org.birdbro.lumen.core.report.service;

import java.time.LocalDate;
import java.util.List;

import org.birdbro.lumen.core.report.dto.ReportHistoryDetail;
import org.birdbro.lumen.core.report.dto.ReportHistoryItem;

/**
 * The cross-order history read (us-report-workflow-sev batch 4, tasks 4.2-4.4; specs/
 * exam-report "Cross-Order History Read"; design decision 6): the diagnosis page's
 * side-rail compare source - the patient's historical 已诊断 (COMPLETED) reports
 * (历史检查) and same-name OTHER patients' COMPLETED reports (同名检查), plus the
 * detail read for the picked reports' content/images. READ-ONLY end to end: no lock is
 * taken or consulted, no token changes, no state side effects - the reads join the
 * ORDER aggregate (exam_order.patient_uid / the exam-time snapshot jsonb / the
 * exam_items name snapshots / the accession) and never copy patient data (the
 * patient-domain no-redundant-snapshot decision); the 报告医师 name resolves through
 * the system user directory seam (degrading to null - the registrar-column precedent).
 *
 * <p>Query modes on the one endpoint ({@code GET /api/v1/us/reports/history}): a
 * {@code name} present switches to the same-name mode (OTHER patients' reports; the
 * caller's {@code patUid} rides as the self exclusion when supplied - the web drawer
 * always supplies it, matching the scenario's 排除本人 contract); otherwise a
 * {@code patUid} present lists that patient's own COMPLETED reports; neither parameter
 * refuses A0400 (the read has no scope). Every list answers newest first
 * ({@code signed_at} descending, the submit moment).</p>
 *
 * @author birdbro
 */
public interface ReportHistoryService {

    /**
     * Lists the history-compare rows: the patient's own COMPLETED reports (any modality
     * order the patient owns - no modality filter) or the same-name OTHER patients'
     * COMPLETED reports, newest first, with the compare-drawer list fields (patient
     * identity, exam item, 报告医生 name, 诊断时刻, 检查号).
     *
     * @param patUid the patient uid (the own-mode scope; the self exclusion in
     *        same-name mode; nullable in same-name mode)
     * @param name the patient name (present switches to the same-name OTHER-patients
     *        mode; blank keeps the own mode)
     * @return the rows newest first (possibly empty, never null)
     * @throws org.birdbro.common.exception.BusinessException A0400 when neither scope
     *         parameter is present
     */
    List<ReportHistoryItem> listHistory(Integer patUid, String name);

    /**
     * The booking-window read (us-same-name-date-query 1.1): the same rows as the
     * two-arg read, additionally bounded when BOTH dates are present - the report's
     * order {@code booking_time} (检查时间锚) falls within the inclusive window
     * {@code [bookingStart 00:00:00, bookingEnd 23:59:59]} (day granularity, bounds
     * expanded server-side). Mode-agnostic: the window binds whichever mode the
     * request takes; a lone one-sided date or both absent never filters (the
     * unbounded behavior). The two-arg method delegates here with nulls.
     *
     * @param patUid the patient uid (the own-mode scope; the self exclusion in
     *        same-name mode; nullable in same-name mode)
     * @param name the patient name (present switches to the same-name OTHER-patients
     *        mode; blank keeps the own mode)
     * @param bookingStart the window's first day (yyyy-MM-dd; nullable)
     * @param bookingEnd the window's last day (yyyy-MM-dd; nullable)
     * @return the rows newest first (possibly empty, never null)
     * @throws org.birdbro.common.exception.BusinessException A0400 when neither scope
     *         parameter is present
     */
    List<ReportHistoryItem> listHistory(Integer patUid, String name,
            LocalDate bookingStart, LocalDate bookingEnd);

    /**
     * Reads one COMPLETED report's detail: the content document + the paste list
     * (numberNo ascending). LOCK-FREE and side-effect-free - the row's status/lock/sign
     * stamps are never touched (a COMPLETED row's inert lock pair reads through).
     *
     * @param reportId the report row id
     * @return the detail face
     * @throws org.birdbro.common.exception.BusinessException the not-found shape
     *         (A0400): the report does not exist, or it is not COMPLETED (the history
     *         compare reads signed reports only)
     */
    ReportHistoryDetail readDetail(Integer reportId);
}
