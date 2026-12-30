package org.birdbro.lumen.system.setting.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.birdbro.lumen.system.setting.entity.ReportPartitionStrategy;

/**
 * MyBatis-Plus mapper for {@code ReportPartitionStrategy} (report-partition-sev task
 * 2.1). Plain BaseMapper - the switch semantics (MERGE upsert / SPLIT soft-delete) run
 * on service-layer wrappers.
 *
 * @author birdbro
 */
@Mapper
public interface ReportPartitionStrategyMapper extends BaseMapper<ReportPartitionStrategy> {
}
