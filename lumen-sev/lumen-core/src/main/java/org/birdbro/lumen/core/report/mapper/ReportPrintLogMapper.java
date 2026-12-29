package org.birdbro.lumen.core.report.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import org.birdbro.lumen.core.report.entity.ReportPrintLog;

/**
 * MyBatis-Plus mapper for {@code exam_report_print_log} (report-print-template batch 3,
 * task 3.1 - the kernel report domain's raw persistence surface, mapped into the
 * CONSUMER's schema under the consumer's ledger). Only the entity-CRUD route is
 * needed: the print action inserts, the archive pipeline updates the outcome columns.
 *
 * @author birdbro
 */
@Mapper
public interface ReportPrintLogMapper extends BaseMapper<ReportPrintLog> {
}
