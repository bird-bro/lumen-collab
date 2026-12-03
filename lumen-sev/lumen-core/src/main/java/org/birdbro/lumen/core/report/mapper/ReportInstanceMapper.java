package org.birdbro.lumen.core.report.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;
import org.birdbro.lumen.core.report.entity.ReportInstance;

/**
 * MyBatis-Plus mapper for {@code us_report} (us-report-workflow-sev batch 1, task 1.2
 * - the kernel report domain's raw persistence surface). The lifecycle writes (lock
 * acquire/release, the order-token transitions, the sign stamp) belong to the US
 * service's report surface in later batches - this mapper stays the vanilla CRUD base,
 * NO custom methods yet (the jsonb hazard rule: never add a method that shadows an
 * existing one).
 *
 * @author birdbro
 */
@Mapper
public interface ReportInstanceMapper extends BaseMapper<ReportInstance> {
}
