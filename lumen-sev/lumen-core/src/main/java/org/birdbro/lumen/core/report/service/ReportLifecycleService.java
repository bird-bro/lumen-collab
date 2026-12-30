package org.birdbro.lumen.core.report.service;

import java.util.List;

import org.birdbro.lumen.core.report.entity.ReportContent;

import org.birdbro.lumen.core.report.dto.ReportBundleView;
import org.birdbro.lumen.core.report.dto.OrderOperationItem;
import org.birdbro.lumen.core.report.dto.ReportDraftResult;
import org.birdbro.lumen.core.report.dto.ReportInstanceView;

/**
 * The US report lifecycle service (us-report-workflow-sev batch 2, tasks 2.1-2.5;
 * specs/exam-report "Report Instance Lifecycle" - the five scenarios ARE the contract):
 * the per-order report instance lifecycle owned by the KERNEL report domain and served
 * by this thin US glue - enter acquires the single-owner lock and moves the order
 * REGISTERED/IN_EXAM &rarr; IN_DIAGNOSIS (recording the exam-start moment, EIS 首次进
 * 报告页置位 同构), draft autosaves the full content document with the per-measure
 * over-range verdicts riding the response (rule #10: flags only), submit signs 提交即签
 * (报告医师 = the submitting operator, 诊断时间 = the submit moment) with the COMPLETED
 * token in one transaction, abandon releases the lock back to REGISTERED while the
 * report instance, the staging pool and the pasted images SURVIVE for the next enter.
 *
 * <p>Recorded decisions (design.md 1/2/3):</p>
 *
 * <ol>
 *   <li>The lock is {@code exam_report_document.lock_owner_uid} + the ONE conditional SQL (the
 *       kernel {@code ReportInstanceMapper}'s lifecycle methods): enter's
 *       insert-or-grab upsert merges row creation and lock acquisition (guard =
 *       {@code lock_owner_uid IS NULL OR = :me}); draft/submit/abandon validate through
 *       the OWNER-ONLY arm ({@code = :me}, stage-pinned to IN_DIAGNOSIS) - the free-lock
 *       arm is acquisition-only, so a stale-free submit can never complete an unsaved
 *       report. A 0-row result is the caller's lock-conflict signal, surfacing as the
 *       A0440 conflict shape carrying the owner identity and the acquisition moment
 *       (the errors-spec A-class family, no invented code; the house envelope stays
 *       HTTP 200 - GlobalExceptionHandler is the copied transport).</li>
 *   <li>The status transitions ride the kernel state machine (enter: the forward edge;
 *       submit: IN_DIAGNOSIS &rarr; COMPLETED); abandon's IN_DIAGNOSIS &rarr; REGISTERED
 *       is the ONE sanctioned backward edge (design decision 2: 放弃回 REGISTERED) -
 *       the machine's forward-only table cannot express it, so the lifecycle writes the
 *       token directly with the machine's own read-guard-updateById mechanics, inside
 *       the same transaction as the lock release.</li>
 *   <li>Content validation = the version pin + the normal-v2 over-range computation
 *       ONLY (the kernel {@link ReportContentValidator}); sections ride as submitted -
 *       structure is template-owned (ruling #9), the writing surface merges the applied
 *       template client-side, so the enter skeleton is the EMPTY document (content
 *       sections 空值) and never depends on the template Feign read (decision 4's
 *       degrade: the instance is usable without the template tree).</li>
 * </ol>
 *
 * @author birdbro
 */
public interface ReportLifecycleService {

    /**
     * ENTER: acquires the single-owner report lock (creating the skeleton instance
     * inside the same statement when absent) and moves the order REGISTERED/IN_EXAM
     * &rarr; IN_DIAGNOSIS with the exam-start moment stamped in the same transaction
     * (first entry only - a pre-existing moment stays, 首次置位). The owner's re-enter
     * is idempotent (the same instance, the lock refreshed); a second operator's enter
     * refuses with the lock-conflict shape (owner identity + acquisition moment) and
     * leaves the order token unchanged; a terminal-state order refuses through the
     * kernel machine verbatim (rolling the whole transaction back, lock included).
     *
     * @param orderId the order id to enter the report surface for
     * @return the instance BUNDLE (report-partition 2026-12-30: one view per report
     *         row of the order, status-row id ascending - existing content rows carry
     *         their saved documents, never-entered rows the empty skeleton)
     */
    ReportBundleView enter(Integer orderId);

    /**
     * DRAFT: the full-content autosave. Version-pinned first (an unknown version
     * refuses and persists NOTHING), then the owner+stage-pinned write; the response
     * carries the refreshed instance and the positional per-measure over-range verdicts
     * computed against the SERVER-HELD anchor copy (batch 4 task 4.1, the flags 归源
     * alignment - batch2-review Minor#3): the PREVIOUS save's stored normals (on the
     * honest path, the server-served template skeleton's, echoed verbatim) govern
     * while the structure matches positionally, a structure drift (a re-applied
     * template, ruling #9) re-anchors from the newly-merged document. The anchor
     * TRAILS one save behind (the persisted jsonb is verbatim) - a tampered echo
     * cannot manufacture the CURRENT save's verdicts, while a tampered save's own
     * normals converge into the anchor from the next save onward. The verdicts stay
     * flags-only: never persisted, never a blocker.
     *
     * @param orderId the order id whose report is being drafted
     * @param content the full content document (sections as submitted - no server-side
     *                structure mutations)
     * @return the draft result: the refreshed view + the positional flag list
     */
    ReportDraftResult saveDraft(Integer orderId, ReportContent content);

    /**
     * DRAFT ROW (report-partition 2026-12-30): the per-row autosave - the write and
     * the verdict anchor scope to the ONE report row the active tab addresses. Same
     * version-pin, owner+stage predicate and anchor semantics as the order form.
     *
     * @param orderId the order id whose report is being drafted
     * @param repId   the report row (exam_report.id) the active tab addresses
     * @param content the full content document for that row
     * @return the draft result: the refreshed ROW view + the positional flag list
     */
    ReportDraftResult saveDraft(Integer orderId, Integer repId, ReportContent content);

    /**
     * SUBMIT: 提交即签 - validates the lock ownership (a non-owner refuses with the
     * lock-conflict shape), signs the report (报告医师 = the submitting operator, 诊断
     * 时间 = the submit moment) and moves the order IN_DIAGNOSIS &rarr; COMPLETED in one
     * transaction. Signs with the plain 完成 trigger source (the archive version row
     * records SUBMIT) - see {@link #submit(Integer, String)}.
     *
     * @param orderId the order id whose report is being submitted
     * @return the signed instance view (COMPLETED)
     */
    ReportInstanceView submit(Integer orderId);

    /**
     * SUBMIT with an explicit PDF-version trigger source (report-pdf-at-complete,
     * task 2.2, design D2): the sign transaction additionally inserts the version row
     * (1-based version per instance, status PENDING, the given trigger source) and
     * the after-commit hook archives its PDF - the pipeline is runtime-optional and
     * NEVER rolls the sign back. The compound 完成-and-print print action reuses this
     * path with COMPOUND_PRINT inside its own transaction.
     *
     * @param orderId       the order id whose report is being submitted
     * @param triggerSource the version row's trigger source (SUBMIT / COMPOUND_PRINT)
     * @return the signed instance view (COMPLETED)
     */
    ReportInstanceView submit(Integer orderId, String triggerSource);
    /**
     * SUBMIT ROW (report-partition 2026-12-30): signs ONE row of the order (提交即签,
     * 报告医师 = the submitting operator) - the ORDER flips COMPLETED only when this
     * was the last unsigned row (the aggregated 完成报告 edge), otherwise it stays
     * 诊断中 for the remaining tabs. The signed row's lock pair releases; the other
     * rows keep the held lock.
     *
     * @param orderId the order id whose report row is being submitted
     * @param repId   the report row (exam_report.id) to sign
     * @return the signed ROW view (COMPLETED)
     */
    ReportInstanceView submit(Integer orderId, Integer repId);

    /**
     * SUBMIT ROW with an explicit PDF-version trigger source (the compound
     * 完成-and-print print action rides this path with COMPOUND_PRINT).
     *
     * @param orderId       the order id whose report row is being submitted
     * @param repId         the report row (exam_report.id) to sign
     * @param triggerSource the version row's trigger source
     * @return the signed ROW view (COMPLETED)
     */
    ReportInstanceView submit(Integer orderId, Integer repId, String triggerSource);

    /**
     * ABANDON: releases the lock (owner+stage-pinned - a non-owner refuses with the
     * lock-conflict shape) and returns the order to its 待诊断 token REGISTERED in the
     * same transaction; the report instance (content included), the staging pool and
     * the pasted images all survive for the next enter.
     *
     * @param orderId the order id whose report is being abandoned
     * @return the released instance BUNDLE (REGISTERED, every held row's pair cleared)
     * @throws org.birdbro.common.exception.BusinessException when ANY row of the order
     *         is 已出 (the abandon guard - a partially-signed order is past the
     *         abandon boundary)
     */
    ReportBundleView abandon(Integer orderId);

    /**
     * THE EXPLICIT SIGNED RECALL (user ruling 2026-12-08: 已诊断/已打印可重开修改 -
     * doctors fix typos; the flip is a deliberate verb, never an enter side effect):
     * the machine's recall edge flips COMPLETED/PRINTED back to IN_DIAGNOSIS, the
     * caller grabs the enter lock, and the REOPEN row lands on the operation log with
     * the previous signed status. Refuses on any other stage (仅已诊断/已打印的报告可
     * 重开修改). Gated the host report-enter pin (the report page's own surface).
     *
     * @param orderId the order id whose signed report is being re-opened
     * @return the re-opened instance BUNDLE (report-partition: the grab pins every
     *         signed row of the order; the bundle carries all rows)
     */
    ReportBundleView reopen(Integer orderId);

    /**
     * THE OPERATION LOG (user ruling 2026-12-08): the order's full-lifecycle
     * operation timeline - 登记/修改/取消 from the registration family, 进入报告/
     * 草稿/签署/放弃 from the lifecycle, the image family and the capture family -
     * newest first, the operator display names resolved through the system user
     * directory (a degraded read answers null names, never a guess). Read-only at
     * any status; gated the host report-enter pin (the report page's own surface).
     *
     * @param orderId the order id whose timeline is being read
     * @return the log rows, operate_time desc (the id desc breaks ties)
     */
    List<OrderOperationItem> listOperations(Integer orderId);

    /**
     * READ (us-report-workflow-sev batch 3, task 3.1b - the coordination contract's
     * 读实例 row, the web stack's dependency face): returns the instance view (content
     * document + paste list numberNo ascending + staging pool) with NO lock side
     * effects - the lock pair and the order token are never touched, and the read is
     * available at ANY instance status (IN_DIAGNOSIS during the write, REGISTERED
     * after abandon, COMPLETED after submit). A never-entered order (no instance row)
     * refuses with the missing-instance shape (nothing exists to read).
     *
     * @param orderId the order id whose report instance is read
     * @return the instance view (content + paste list numberNo ascending + pool)
     */
    ReportInstanceView readInstance(Integer orderId);

    /**
     * READ ROW (report-partition 2026-12-30): the per-row read - no lock side effects,
     * any status, keyed by the report row.
     *
     * @param orderId the order id whose report row is read
     * @param repId   the report row (exam_report.id) to read
     * @return the ROW view (content + paste list numberNo ascending + pool)
     */
    ReportInstanceView readInstance(Integer orderId, Integer repId);

    /**
     * READ BUNDLE (report-partition task 5): the order's full instance bundle with NO
     * lock side effects - the split/merge responses and the workbench refresh ride
     * this read (enter is the only verb that grabs).
     *
     * @param orderId the order id whose bundle is read
     * @return the bundle (one view per status row, id ascending)
     */
    ReportBundleView readBundle(Integer orderId);

    /**
     * The record-doctor picker source (us-report-record-doctor-sev task 2.3): the
     * enabled users eligible for the report workbench, read-only and independent of any
     * report lock. A directory outage answers the honest empty list, never fabricated
     * options.
     *
     * @return enabled user options ordered by uid
     */
    List<org.birdbro.lumen.core.report.dto.RecordDoctorOption> listRecordDoctorOptions();

    /**
     * RECORD DOCTOR: persists the explicit picker uid on the IN_DIAGNOSIS report owned
     * by the caller (us-report-record-doctor-sev task 2.3), validates the selected user
     * against the enabled directory, and appends a dedicated operation-log row. A
     * same-uid selection is a no-op view read; a non-owner, wrong-stage, disabled, or
     * missing user refuses and changes nothing.
     *
     * @param orderId  the order id whose report is being edited
     * @param recordBy the selected record doctor uid
     * @return the refreshed instance view with backend-resolved names
     */
    ReportInstanceView updateRecordDoctor(Integer orderId, Integer recordBy);

    /**
     * RECORD DOCTOR ROW (report-partition 2026-12-30): the picker acts on the ACTIVE
     * tab's row only (the same owner+stage predicate, keyed by report_id).
     *
     * @param orderId the order id whose report row is being updated
     * @param repId   the report row (exam_report.id) the active tab addresses
     * @param recordBy the selected record doctor uid
     * @return the ROW view (record doctor stamped)
     */
    ReportInstanceView updateRecordDoctor(Integer orderId, Integer repId, Integer recordBy);
}
