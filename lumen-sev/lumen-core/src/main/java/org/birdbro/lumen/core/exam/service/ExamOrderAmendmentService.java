package org.birdbro.lumen.core.exam.service;

import java.util.Date;
import java.util.List;

import org.birdbro.lumen.core.exam.entity.ExamItemRef;
import org.birdbro.lumen.core.exam.entity.ExamOrder;

/**
 * The order-document amendment entry (us-order-edit-sev task 1.3, design D1/D2; spec
 * exam-workflow-kernel ADDED "Order Amendment" requirement): a full-replace edit of a
 * live REGISTERED order aggregate's desk-owned facts - the {@code exam_items} jsonb
 * array (each reference carries its modality token verbatim), the slot anchor
 * {@code booking_time} (NULL allowed = 清约), the exam-room anchor {@code room_id},
 * and the emergency flag. The entry category {@code registrationType} re-derives
 * SERVER-SIDE from the FINAL booking time (the create-branch rule, invoked through the
 * {@code EntryCategoryPolicy} support seam) - a client-supplied category has no
 * channel into this operation.
 *
 * <p>Hard invariants: the amendment NEVER re-issues the {@code accession_no} (numbers
 * are issued once at creation), NEVER touches the patient reference or the snapshot
 * (identity corrections ride the patient domain), and NEVER writes the status column
 * (transitions belong to the state-machine service). Slot/room validation is the
 * CALLER's duty (design D2 - the host pre-validates rooms and runs the capacity
 * self-exclusion dance; the kernel stamps the already-validated facts). The whole
 * amendment persists in ONE transaction joining the caller's (REQUIRED propagation),
 * so a host-side refusal rolls everything back together. Audit columns ride the
 * existing MyBatis-Plus meta-fill - nothing is hand-set.</p>
 *
 * @author birdbro
 */
public interface ExamOrderAmendmentService {

    /**
     * Amends a REGISTERED order's desk-owned facts (full-replace semantics).
     *
     * @param orderId     the target order's id (must exist and be REGISTERED)
     * @param items       the FULL replacement item list (each {@link ExamItemRef} keeps
     *                    its modality token verbatim; required non-empty)
     * @param roomId      the replacement exam-room anchor (pre-validated by the caller)
     * @param bookingTime the replacement slot anchor; {@code null} clears it (清约)
     * @param emgFlag     the replacement emergency flag ({@code null} stamps the
     *                    create-path default 0)
     * @return the amended aggregate (the loaded row with the new facts - the caller's
     *         refreshed-view builder reads it)
     * @throws org.birdbro.common.exception.BusinessException A0400 when the order does
     *         not exist, is not REGISTERED (仅已登记状态可修改), or the item list is
     *         empty (检查项目不能为空) - nothing persists on any refusal
     */
    ExamOrder amend(Integer orderId, List<ExamItemRef> items, Integer roomId,
            Date bookingTime, Integer emgFlag);
}
