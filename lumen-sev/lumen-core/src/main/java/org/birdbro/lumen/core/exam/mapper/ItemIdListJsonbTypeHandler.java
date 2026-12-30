package org.birdbro.lumen.core.exam.mapper;

import java.io.IOException;
import java.util.Arrays;

/**
 * jsonb handler for the report coverage partition ({@code item_ids}: the exam-item ids
 * one report row covers - report-partition-sev): writes REAL jsonb via the kernel base
 * and parses pinned to the {@code Integer[]} element type (the MP 3.5.3.1 raw-class
 * constructor limitation makes the generic handler yield {@code List<LinkedHashMap>}).
 * The returned list is fixed-size ({@code Arrays.asList}) - a read-only projection;
 * repartition writes construct a new list.
 *
 * @author birdbro
 */
public class ItemIdListJsonbTypeHandler extends KernelJsonbTypeHandler {

    /** MyBatis constructs field handlers with the mapped field's type (unused here). */
    public ItemIdListJsonbTypeHandler(Class<?> type) {
        super(type);
    }

    @Override
    protected Object parse(String json) {
        try {
            return Arrays.asList(getObjectMapper().readValue(json, Integer[].class));
        } catch (IOException e) {
            throw new IllegalArgumentException("报告覆盖项目划分 jsonb 解析失败: " + e.getMessage(), e);
        }
    }
}
