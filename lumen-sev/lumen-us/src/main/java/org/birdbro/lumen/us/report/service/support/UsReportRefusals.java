package org.birdbro.lumen.us.report.service.support;

import cn.hutool.core.date.DateUtil;

import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;

import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.report.entity.ReportInstance;

/**
 * The shared report-refusal shapes (us-report-workflow-sev batch 3 - extracted from the
 * batch-2 lifecycle impl's private {@code lockConflict} so the IMAGE writes paste/
 * unpin/reorder answer the IDENTICAL conflict family; one source of truth for the
 * response face the web reads). Every shape rides the house A0440 conflict code (an
 * EXISTING ExceptionEnum constant - no invented code) with {@code data} null (the
 * errors-spec error format), or the A0400 parameter shape where the caller asked for
 * something that does not exist.
 *
 * <p>Same-package javadoc links use the FQN per naming.md.</p>
 *
 * @author birdbro
 */
public final class UsReportRefusals {

    private UsReportRefusals() {
    }

    /**
     * The no-instance refusal: the order carries no report row yet (never entered) -
     * the message points at the enter-first flow (the same shape the batch-2
     * lockConflict used for its null-instance branch).
     */
    public static BusinessException missingInstance(Integer orderId) {
        return new BusinessException(ExceptionEnum.ERROR_A0440,
                "报告实例不存在（请先进入报告页）: order " + orderId);
    }

    /**
     * The lock/stage conflict refusal for an EXISTING instance - the four zero-row/
     * predicate-failure causes distinguished honestly (the batch-2 shapes verbatim):
     * a free lock outside IN_DIAGNOSIS, a foreign owner on a SIGNED report (提交即签 -
     * 已签发不可重复操作, review Minor-1's status-aware branch), a foreign owner editing
     * (the 编写 shape with the owner identity and the acquisition moment), or the
     * owner's own wrong-stage call (报告不在诊断中).
     */
    public static BusinessException conflict(ReportInstance instance, Integer callerUid,
            String action) {
        Integer owner = instance.getLockOwnerUid();
        if (owner == null) {
            // the pair may be RELEASED here (user ruling 2026-12-08: the submit
            // releases the lock on the sign landing) - a signed report stays
            // status-aware (review Minor-1): the refusal says 已签发 with the signer
            // from the signed_by column (the pair no longer carries the identity)
            if (isSigned(instance.getStatus())) {
                Integer signer = instance.getSignedBy();
                return new BusinessException(ExceptionEnum.ERROR_A0440,
                        "报告已由操作员 " + (signer == null ? "?" : signer)
                                + " 签发，不可重复操作（当前状态 " + instance.getStatus() + "）");
            }
            return new BusinessException(ExceptionEnum.ERROR_A0440,
                    action + "失败：报告未被锁定且不在诊断中（当前状态 "
                            + instance.getStatus() + "）");
        }
        if (!owner.equals(callerUid)) {
            // STATUS-AWARE: a signed report is DONE - the refusal says 已签发不可重复
            // 操作 (nobody is writing it); the in-progress 编写 shape fits only the
            // live IN_DIAGNOSIS hold (review Minor-1)
            if (isSigned(instance.getStatus())) {
                return new BusinessException(ExceptionEnum.ERROR_A0440,
                        "报告已由操作员 " + owner + " 签发，不可重复操作");
            }
            return new BusinessException(ExceptionEnum.ERROR_A0440,
                    action + "失败：报告正被操作员 " + owner + " 编写（自 "
                            + DateUtil.formatDateTime(instance.getLockAt()) + "）");
        }
        return new BusinessException(ExceptionEnum.ERROR_A0440,
                action + "失败：报告不在诊断中（当前状态 " + instance.getStatus() + "）");
    }

    /**
     * The unsigned-report refusal for the PRINT family (report-print-template batch 3,
     * spec scenario "Print on an unsigned report is refused"): the print action and
     * the print view answer the A0400 validation shape when the instance is not signed
     * (no log row, no status change - the caller's transaction never opens).
     */
    public static BusinessException notSigned(ReportInstance instance, String action) {
        return new BusinessException(ExceptionEnum.ERROR_A0400,
                action + "失败：报告尚未签发（当前状态 " + instance.getStatus() + "）");
    }

    /**
     * The signed terminal states (提交即签 chain): COMPLETED is the signed landing,
     * PRINTED its print advance - a foreign-owner refusal on either says the report is
     * already SIGNED, never that someone is writing it.
     */
    private static boolean isSigned(String status) {
        return ExamOrderStatus.COMPLETED.name().equals(status)
                || ExamOrderStatus.PRINTED.name().equals(status);
    }
}
