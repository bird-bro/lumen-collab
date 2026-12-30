package org.birdbro.lumen.core.exam.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import cn.hutool.core.collection.CollUtil;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import org.birdbro.common.core.base.EntityBase;
import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.core.exam.ReportPartitionStrategyPort;
import org.birdbro.lumen.core.exam.entity.ExamChannel;
import org.birdbro.lumen.core.exam.entity.ExamExecution;
import org.birdbro.lumen.core.exam.entity.ExamItemRef;
import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.entity.ExamReport;
import org.birdbro.lumen.core.exam.entity.ExamReportStatus;
import org.birdbro.lumen.core.exam.entity.PatientSnapshot;
import org.birdbro.lumen.core.exam.entity.ReportCompletionSource;
import org.birdbro.lumen.core.exam.mapper.ExamExecutionMapper;
import org.birdbro.lumen.core.exam.mapper.ExamOrderMapper;
import org.birdbro.lumen.core.exam.mapper.ExamReportMapper;
import org.birdbro.lumen.core.exam.service.ExamOrderAggregateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Aggregate persistence implementation (lumen-core-registration-kernel task 2.2; spec
 * exam-workflow-kernel "Exam-Order Aggregate"). Recorded decisions:
 *
 * <ol>
 *   <li>{@code insertWithMembers} is ONE transaction (design D3): the four members
 *       live or die together - the order inserts first, the execution and report
 *       members link to its id and insert inside the same tx.</li>
 *   <li>The patient reference is validated BEFORE any insert (decision #3: patient_uid
 *       NOT NULL, the 占位患者行 exists from the order's birth) - a missing reference is
 *       an A0400 with no row written.</li>
 *   <li>Defaults are set kernel-side when the caller omits them: channel = LOCAL,
 *       emgFlag = 0, report status = DRAFTING, completion source = LOCAL - the DB
 *       defaults stay as the backstop.</li>
 *   <li>{@code refreshPatientSnapshot} refuses when the order's report is ISSUED (the
 *       已出 guard): the refusal happens BEFORE the update, so the stored jsonb stays
 *       byte-identical (spec: no silent medical-document change). The consumer decides
 *       the follow-up (e.g. a manual re-issue prompt).</li>
 * </ol>
 *
 * @author birdbro
 */
@Service
public class ExamOrderAggregateServiceImpl implements ExamOrderAggregateService {

    private final ExamOrderMapper examOrderMapper;
    private final ExamExecutionMapper examExecutionMapper;
    private final ExamReportMapper examReportMapper;

    /** Additive DI (the documented LogController precedent): the constructor stays
     *  byte-identical for the existing call sites; the partition port rides a field. */
    @Autowired
    private ReportPartitionStrategyPort partitionStrategyPort;

    public ExamOrderAggregateServiceImpl(ExamOrderMapper examOrderMapper,
            ExamExecutionMapper examExecutionMapper, ExamReportMapper examReportMapper) {
        this.examOrderMapper = examOrderMapper;
        this.examExecutionMapper = examExecutionMapper;
        this.examReportMapper = examReportMapper;
    }

    @Override
    @Transactional
    public Integer insertWithMembers(ExamOrder order, ExamExecution execution, ExamReport report) {
        if (order.getPatientUid() == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查单必须携带患者引用 patient_uid（占位患者行也须先落患者域）");
        }
        if (order.getStatus() == null) {
            // the entry state belongs to the creation entry (booking 预约=预登记;
            // walk-in/HIS confirm -> REGISTERED) - a stateless document never persists
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查单必须携带入口状态（REGISTERED，由创建入口决定）");
        }
        if (order.getChannel() == null) {
            order.setChannel(ExamChannel.LOCAL);
        }
        if (order.getEmgFlag() == null) {
            order.setEmgFlag(0);
        }
        examOrderMapper.insert(order);

        execution.setOrderId(order.getId());
        examExecutionMapper.insert(execution);

        if (report.getStatus() == null) {
            report.setStatus(ExamReportStatus.DRAFTING);
        }
        if (report.getCompletionSource() == null) {
            report.setCompletionSource(ReportCompletionSource.LOCAL);
        }
        report.setOrderId(order.getId());
        // the coverage partition (report-partition, 2026-12-30): the incoming report is
        // the PROTOTYPE - the resolved strategy expands it into K >= 1 rows whose
        // item_ids cover the order's items exactly once (fail-closed port: a strategy
        // read failure rolls the registration back, never a guessed partition)
        List<Integer> itemIds = extractItemIds(order.getExamItems());
        String strategy = partitionStrategyPort.resolveStrategy(
                firstExamItemModality(order.getExamItems()));
        for (ExamReport row : partitionRows(report, itemIds, strategy)) {
            examReportMapper.insert(row);
        }

        return order.getId();
    }

    /** The order's item id list in item order (the partition's coverage source). */
    private List<Integer> extractItemIds(List<ExamItemRef> examItems) {
        if (CollUtil.isEmpty(examItems)) {
            return List.of();
        }
        return examItems.stream()
                .map(ExamItemRef::getItemId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toList());
    }

    /** The first item's modality token (the accession's scope rule, same derivation). */
    private String firstExamItemModality(List<ExamItemRef> examItems) {
        ExamItemRef first = CollUtil.getFirst(examItems);
        return first == null ? null : first.getModality();
    }

    /**
     * Expands the prototype into the partition rows: MERGE_ALL (or the defensive
     * empty-item case) keeps ONE row covering the full item set; anything else splits
     * one row per item. Construction-side the exactly-once coverage is structural —
     * each source item contributes exactly one id to exactly one row.
     */
    private List<ExamReport> partitionRows(ExamReport prototype, List<Integer> itemIds,
            String strategy) {
        if ("MERGE_ALL".equals(strategy) || itemIds.isEmpty()) {
            prototype.setItemIds(itemIds);
            return List.of(prototype);
        }
        List<ExamReport> rows = new ArrayList<>(itemIds.size());
        for (Integer itemId : itemIds) {
            rows.add(ExamReport.builder()
                    .orderId(prototype.getOrderId())
                    .status(prototype.getStatus())
                    .completionSource(prototype.getCompletionSource())
                    .itemIds(List.of(itemId))
                    .build());
        }
        return rows;
    }

    @Override
    @Transactional
    public void refreshPatientSnapshot(Integer orderId, PatientSnapshot snapshot) {
        // K rows per order under the partition: the 已出 guard reads ANY row
        Integer issued = Math.toIntExact(examReportMapper.selectCount(
                new LambdaQueryWrapper<ExamReport>()
                        .eq(ExamReport::getOrderId, orderId)
                        .eq(ExamReport::getStatus, ExamReportStatus.ISSUED)));
        if (issued > 0) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "报告已出，患者快照不再自动刷新（医疗文书不静默改，请人工重出报告）");
        }
        ExamOrder patch = new ExamOrder();
        patch.setId(orderId);
        patch.setPatientSnapshot(snapshot);
        // null-ignoring update touches ONLY the snapshot column
        examOrderMapper.updateById(patch);
    }
}
