package org.birdbro.lumen.core.exam.mapper;

import java.io.IOException;
import java.util.Arrays;

import org.birdbro.lumen.core.exam.entity.OperationFieldChange;

/**
 * Typed jsonb handler for {@code List<OperationFieldChange>} on {@code exam_order_operation_log.changes},
 * avoiding MyBatis-Plus' generic {@code List<LinkedHashMap>} fallback on reads.
 */
public class OperationFieldChangeListJsonbTypeHandler extends KernelJsonbTypeHandler {

    /** MyBatis constructs field handlers with the mapped field's type. */
    public OperationFieldChangeListJsonbTypeHandler(Class<?> type) {
        super(type);
    }

    @Override
    protected Object parse(String json) {
        try {
            return Arrays.asList(getObjectMapper().readValue(json, OperationFieldChange[].class));
        } catch (IOException e) {
            throw new IllegalArgumentException("操作变更明细 jsonb 解析失败: " + e.getMessage(), e);
        }
    }
}
