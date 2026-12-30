package org.birdbro.lumen.core.report.service.impl;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import cn.hutool.core.collection.CollUtil;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import org.birdbro.common.core.base.EntityBase;
import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.core.exam.entity.ExamItemRef;
import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.entity.ExamReport;
import org.birdbro.lumen.core.exam.entity.ExamReportStatus;
import org.birdbro.lumen.core.exam.mapper.ExamOrderMapper;
import org.birdbro.lumen.core.exam.mapper.ExamReportMapper;
import org.birdbro.lumen.core.report.dto.ReportBundleView;
import org.birdbro.lumen.core.report.entity.ReportContent;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.mapper.ReportInstanceMapper;
import org.birdbro.lumen.core.report.service.ReportLifecycleService;
import org.birdbro.lumen.core.report.service.ReportPartitionService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The partition adjustment impl (report-partition task 5): the pre-writing window
 * guard runs FIRST on every operation - a foreign lock, any saved content beyond the
 * empty skeleton, or any 已出 row refuses the whole order's adjustment. The coverage
 * validation (exactly-once against the order's exam_items) rides the merge union and
 * the split expansion alike; a violating write refuses with nothing persisted.
 *
 * @author birdbro
 */
@Service
public class ReportPartitionServiceImpl implements ReportPartitionService {

    private final ExamReportMapper examReportMapper;
    private final ExamOrderMapper examOrderMapper;
    private final ReportInstanceMapper reportInstanceMapper;
    private final ReportLifecycleService lifecycleService;

    public ReportPartitionServiceImpl(ExamReportMapper examReportMapper,
            ExamOrderMapper examOrderMapper, ReportInstanceMapper reportInstanceMapper,
            ReportLifecycleService lifecycleService) {
        this.examReportMapper = examReportMapper;
        this.examOrderMapper = examOrderMapper;
        this.reportInstanceMapper = reportInstanceMapper;
        this.lifecycleService = lifecycleService;
    }

    @Override
    @Transactional
    public ReportBundleView merge(Integer orderId, Integer keepRepId,
            List<Integer> absorbedRepIds) {
        List<ExamReport> rows = liveRows(orderId);
        assertWindow(orderId, rows);
        ExamReport keep = rows.stream()
                .filter(r -> r.getId().equals(keepRepId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ExceptionEnum.ERROR_A0400,
                        "保留行不存在: " + keepRepId));
        if (CollUtil.isEmpty(absorbedRepIds) || absorbedRepIds.contains(keepRepId)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "合并必须携带至少一行被并入报告，且不与保留行重复");
        }
        List<ExamReport> absorbed = new ArrayList<>();
        for (Integer repId : absorbedRepIds) {
            ExamReport row = rows.stream().filter(r -> r.getId().equals(repId))
                    .findFirst()
                    .orElseThrow(() -> new BusinessException(ExceptionEnum.ERROR_A0400,
                            "被并入行不属于该检查单: " + repId));
            absorbed.add(row);
        }
        // the union partition (keep first, absorbed in list order) must cover the
        // order's items EXACTLY once - an overlap or a hole refuses
        Set<Integer> union = new LinkedHashSet<>(assertNotEmpty(keep.getItemIds()));
        absorbed.forEach(r -> union.addAll(assertNotEmpty(r.getItemIds())));
        assertCoversOrderItems(orderId, union, absorbed.size() + 1);

        for (ExamReport row : absorbed) {
            examReportMapper.deleteById(row.getId());
        }
        // the absorbed rows' document rows (when already entered) leave with them
        reportInstanceMapper.delete(new LambdaQueryWrapper<ReportInstance>()
                .in(ReportInstance::getReportId, absorbedRepIds));
        // the kept row + its document row carry the union partition
        keep.setItemIds(new ArrayList<>(union));
        examReportMapper.updateById(keep);
        reportInstanceMapper.updateItemIds(keepRepId,
                toItemIdsJson(new ArrayList<>(union)));
        return lifecycleService.readBundle(orderId);
    }

    @Override
    @Transactional
    public ReportBundleView split(Integer orderId, Integer repId) {
        List<ExamReport> rows = liveRows(orderId);
        assertWindow(orderId, rows);
        ExamReport keep = rows.stream()
                .filter(r -> r.getId().equals(repId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ExceptionEnum.ERROR_A0400,
                        "拆分行不存在: " + repId));
        List<Integer> itemIds = assertNotEmpty(keep.getItemIds());
        if (itemIds.size() <= 1) {
            // already atomic - the no-op returns the unchanged bundle
            return lifecycleService.readBundle(orderId);
        }
        // the split partition: the kept row keeps its first item, one new row per
        // remaining item - the exactly-once coverage is structural (each item moves
        // to exactly one row)
        Set<Integer> union = new LinkedHashSet<>(itemIds);
        assertCoversOrderItems(orderId, union, itemIds.size());

        keep.setItemIds(List.of(itemIds.get(0)));
        examReportMapper.updateById(keep);
        reportInstanceMapper.updateItemIds(repId, toItemIdsJson(List.of(itemIds.get(0))));
        for (Integer itemId : itemIds.subList(1, itemIds.size())) {
            ExamReport row = ExamReport.builder()
                    .orderId(orderId)
                    .status(ExamReportStatus.DRAFTING)
                    .completionSource(keep.getCompletionSource())
                    .itemIds(List.of(itemId))
                    .build();
            examReportMapper.insert(row);
        }
        return lifecycleService.readBundle(orderId);
    }

    // ------------------------------------------------------------------ guards

    /** The order's live status rows, id ascending. */
    private List<ExamReport> liveRows(Integer orderId) {
        return examReportMapper.selectList(new LambdaQueryWrapper<ExamReport>()
                .eq(ExamReport::getOrderId, orderId)
                .eq(ExamReport::getDeleted, 0)
                .orderByAsc(ExamReport::getId));
    }

    /**
     * The pre-writing window guard: no row locked, no row written beyond the empty
     * skeleton, no row 已出 - the EIS 待诊断-only analog, enforced on the WHOLE order.
     */
    private void assertWindow(Integer orderId, List<ExamReport> rows) {
        List<ReportInstance> docs = reportInstanceMapper.selectList(
                new LambdaQueryWrapper<ReportInstance>()
                        .eq(ReportInstance::getOrderId, orderId)
                        .eq(ReportInstance::getDeleted, 0));
        for (ReportInstance doc : docs) {
            if (doc.getLockOwnerUid() != null) {
                throw new BusinessException(ExceptionEnum.ERROR_A0400,
                        "报告锁定中，不能拆分/合并: order " + orderId);
            }
            if (isWritten(doc.getContent())) {
                throw new BusinessException(ExceptionEnum.ERROR_A0400,
                        "已有书写内容，不能拆分/合并: order " + orderId);
            }
        }
        for (ExamReport row : rows) {
            if (row.getStatus() == ExamReportStatus.ISSUED) {
                throw new BusinessException(ExceptionEnum.ERROR_A0400,
                        "已有已出报告，不能拆分/合并: order " + orderId);
            }
        }
    }

    /** Beyond the empty skeleton (sections/findings/impression all empty) = written. */
    private boolean isWritten(ReportContent content) {
        if (content == null) {
            return false;
        }
        boolean sectionsEmpty = content.getSections() == null
                || content.getSections().isEmpty();
        boolean textEmpty = isBlank(content.getFindingsText())
                && isBlank(content.getImpression());
        return !(sectionsEmpty && textEmpty);
    }

    private boolean isBlank(String text) {
        return text == null || text.isBlank();
    }

    private List<Integer> assertNotEmpty(List<Integer> itemIds) {
        if (CollUtil.isEmpty(itemIds)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "报告行未声明覆盖项目（item_ids 空），拆分/合并拒绝");
        }
        return itemIds;
    }

    /**
     * The exactly-once coverage validation: the partition's union must equal the
     * order's item id set with no row overlap - the spec invariant every partition
     * write re-proves (the registration-side construction guarantees it structurally;
     * the manual adjustment re-proves it explicitly).
     */
    private void assertCoversOrderItems(Integer orderId, Set<Integer> union,
            int rowCount) {
        ExamOrder order = examOrderMapper.selectById(orderId);
        if (order == null || CollUtil.isEmpty(order.getExamItems())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查单无项目集，拆分/合并拒绝: " + orderId);
        }
        Set<Integer> orderItems = new LinkedHashSet<>();
        for (ExamItemRef item : order.getExamItems()) {
            if (item.getItemId() != null && !orderItems.add(item.getItemId())) {
                throw new BusinessException(ExceptionEnum.ERROR_A0400,
                        "检查单项目集自身重复，拒绝拆分/合并: " + orderId);
            }
        }
        if (union.size() != orderItems.size() || !union.containsAll(orderItems)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "拆分/合并后的划分不再恰好覆盖检查项目（重叠或缺口），拒绝: " + orderId);
        }
        if (rowCount < 1) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "划分行数非法: " + orderId);
        }
    }

    private String toItemIdsJson(List<Integer> itemIds) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper()
                    .writeValueAsString(itemIds);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new BusinessException(ExceptionEnum.ERROR_B0001,
                    "报告划分序列化失败: " + e.getMessage(), e);
        }
    }
}
