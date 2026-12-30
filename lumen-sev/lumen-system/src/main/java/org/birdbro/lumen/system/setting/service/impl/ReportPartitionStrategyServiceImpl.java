package org.birdbro.lumen.system.setting.service.impl;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.system.setting.entity.ReportPartitionStrategy;
import org.birdbro.lumen.system.setting.mapper.ReportPartitionStrategyMapper;
import org.birdbro.lumen.system.setting.service.ReportPartitionStrategyService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * The strategy registry impl (report-partition-sev tasks 2.1/2.2): switch semantics on
 * service-layer wrappers; the per-modality uniqueness rides the partial live index,
 * so the MERGE upsert checks the live row first and never duplicates.
 *
 * @author birdbro
 */
@Service
public class ReportPartitionStrategyServiceImpl implements ReportPartitionStrategyService {

    /** The two strategy tokens (the CHECK-constrained set; only MERGE rows persist). */
    private static final Set<String> STRATEGY_TOKENS = Set.of("MERGE_ALL", "SPLIT_ALL");

    private final ReportPartitionStrategyMapper mapper;

    public ReportPartitionStrategyServiceImpl(ReportPartitionStrategyMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<ReportPartitionStrategy> listAll() {
        // @TableLogic auto-filters the live rows (deleted = 0) on every MP read
        return mapper.selectList(new LambdaUpdateWrapper<ReportPartitionStrategy>()
                .orderByAsc(ReportPartitionStrategy::getModality));
    }

    @Override
    public Map<String, String> strategyMap() {
        Map<String, String> map = new LinkedHashMap<>();
        for (ReportPartitionStrategy row : listAll()) {
            map.put(row.getModality(), row.getStrategy());
        }
        return map;
    }

    @Override
    @Transactional
    public void upsertSwitch(String modality, String strategy) {
        if (!StringUtils.hasText(modality)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "模态不能为空");
        }
        if (!STRATEGY_TOKENS.contains(strategy)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "非法策略 token（仅 MERGE_ALL / SPLIT_ALL）: " + strategy);
        }
        ReportPartitionStrategy live = mapper.selectOne(
                new LambdaUpdateWrapper<ReportPartitionStrategy>()
                        .eq(ReportPartitionStrategy::getModality, modality)
                        .last("LIMIT 1"));
        if ("MERGE_ALL".equals(strategy)) {
            if (live == null) {
                ReportPartitionStrategy row = ReportPartitionStrategy.builder()
                        .modality(modality)
                        .strategy(strategy)
                        .build();
                mapper.insert(row);
            } else {
                live.setStrategy(strategy);
                mapper.updateById(live);
            }
            return;
        }
        // SPLIT_ALL: the no-row default is structural - the switch-off path deletes
        // the row (the @TableLogic route: deleteById lands the soft delete)
        if (live != null) {
            mapper.deleteById(live.getId());
        }
    }
}
