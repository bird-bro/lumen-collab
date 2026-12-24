package org.birdbro.lumen.core.exam.service.impl;

import java.util.Date;
import java.util.List;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjectUtil;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.core.exam.entity.ExamItemRef;
import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.exam.mapper.ExamOrderMapper;
import org.birdbro.lumen.core.exam.service.ExamOrderAmendmentService;
import org.birdbro.lumen.core.exam.service.support.EntryCategoryPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Order amendment implementation (us-order-edit-sev task 1.3, design D1/D2/D5; spec
 * exam-workflow-kernel "Order Amendment"). Recorded decisions:
 *
 * <ol>
 *   <li>The status gate runs FIRST on the freshly loaded aggregate INSIDE the
 *       transaction: anything not REGISTERED refuses 仅已登记状态可修改 (D5 - 检查中/
 *       诊断中/terminal are locked; cancel remains the desk's escape) and nothing
 *       persists. The gate re-check inside the caller's transaction is the D6 posture:
 *       a state transition racing the amend refuses cleanly (last-write-wins otherwise).</li>
 *   <li>The update SET list carries EXACTLY the desk-owned facts: a patch entity with
 *       only {@code examItems}/{@code roomId}/{@code emgFlag}/{@code registrationType}
 *       (the null-ignoring entity path keeps the accession, the patient reference, the
 *       snapshot, and the status column OUT of the statement - "the amendment writes
 *       NONE of the snapshot") plus a wrapper-explicit {@code bookingTime} set. The
 *       wrapper set is REQUIRED for 清约: a null-ignoring {@code updateById} would
 *       silently KEEP the old slot anchor instead of clearing it.</li>
 *   <li>The entry category re-derives from the FINAL booking time through the shared
 *       {@link EntryCategoryPolicy} seam (the create-branch rule, invoked not copied);
 *       the amendment itself never reads a client category.</li>
 *   <li>The kernel does NOT validate slots or rooms (design D2 - the host's capacity
 *       dance pre-validates with the self-excluded count and refuses before the kernel
 *       is reached); the facts arrive already-validated and are stamped verbatim.</li>
 *   <li>{@code emgFlag} {@code null} stamps the create-path backstop default 0 (the
 *       aggregate service's insert default twin). Audit stamps ride the meta-fill -
 *       nothing is hand-set (design D1 point 5, ruling 5).</li>
 * </ol>
 *
 * @author birdbro
 */
@Service
public class ExamOrderAmendmentServiceImpl implements ExamOrderAmendmentService {

    private final ExamOrderMapper examOrderMapper;
    private final EntryCategoryPolicy entryCategoryPolicy;

    public ExamOrderAmendmentServiceImpl(ExamOrderMapper examOrderMapper,
            EntryCategoryPolicy entryCategoryPolicy) {
        this.examOrderMapper = examOrderMapper;
        this.entryCategoryPolicy = entryCategoryPolicy;
    }

    @Override
    @Transactional
    public ExamOrder amend(Integer orderId, List<ExamItemRef> items, Integer roomId,
            Date bookingTime, Integer emgFlag) {
        ExamOrder order = examOrderMapper.selectById(orderId);
        if (order == null || Integer.valueOf(1).equals(order.getDeleted())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "检查单不存在: " + orderId);
        }
        if (order.getStatus() != ExamOrderStatus.REGISTERED
                && order.getStatus() != ExamOrderStatus.IN_DIAGNOSIS) {
            // the stage gate widened (user ruling 2026-12-08): the report workbench's
            // 信息修改 writes back to the registration order FROM the diagnosis stage
            // (the EIS ModifyInfoDialog shape) - IN_DIAGNOSIS is a live stage and the
            // machine's recall edges keep it reachable from the signed states
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "仅已登记/诊断中状态可修改");
        }
        if (CollUtil.isEmpty(items)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "检查项目不能为空");
        }

        ExamOrder patch = new ExamOrder();
        patch.setExamItems(items);
        patch.setRoomId(roomId);
        patch.setEmgFlag(ObjectUtil.defaultIfNull(emgFlag, 0));
        // us-walkin-exam-anchor (2026-12-01): the re-derivation keys on future-ness
        // (the create rule's own dichotomy) - the fixed-anchor world makes past
        // anchors the walk-in norm, the NULL-shape form can no longer answer
        patch.setRegistrationType(entryCategoryPolicy.deriveCategory(bookingTime, new Date()));
        // the slot anchor rides the wrapper's EXPLICIT set: null must CLEAR the column
        // (清约), which the entity path's null-ignoring strategy can never express
        LambdaUpdateWrapper<ExamOrder> wrapper = new LambdaUpdateWrapper<ExamOrder>()
                .eq(ExamOrder::getId, orderId)
                .set(ExamOrder::getBookingTime, bookingTime);
        examOrderMapper.update(patch, wrapper);

        // the refreshed document for the caller's view builder (loaded row + new facts;
        // the untouched members - accession/patient/snapshot - are the persisted values)
        order.setExamItems(items);
        order.setBookingTime(bookingTime);
        order.setRoomId(roomId);
        order.setEmgFlag(patch.getEmgFlag());
        order.setRegistrationType(patch.getRegistrationType());
        return order;
    }
}
