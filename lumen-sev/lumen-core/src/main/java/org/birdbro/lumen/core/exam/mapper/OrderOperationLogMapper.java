package org.birdbro.lumen.core.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import org.birdbro.lumen.core.exam.entity.OrderOperationLog;

/**
 * MyBatis-Plus mapper for {@code exam_order_operation_log} (user ruling 2026-12-08 -
 * the order aggregate's full-lifecycle operation log). The entity-CRUD route carries
 * every behavior (insert on the write points, the order-scoped list on the read) -
 * append-only, no UPDATE path exists.
 *
 * @author birdbro
 */
@Mapper
public interface OrderOperationLogMapper extends BaseMapper<OrderOperationLog> {
}
