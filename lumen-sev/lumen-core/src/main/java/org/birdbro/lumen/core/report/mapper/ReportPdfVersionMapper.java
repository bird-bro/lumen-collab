package org.birdbro.lumen.core.report.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import org.birdbro.lumen.core.report.entity.ReportPdfVersion;

/**
 * MyBatis-Plus mapper for {@code exam_report_pdf_version} (report-pdf-at-complete,
 * task 1.1 - the kernel report domain's raw persistence surface, mapped into the
 * CONSUMER's schema under the consumer's ledger). Only the entity-CRUD route is
 * needed: the sign inserts the PENDING version, the archive pipeline updates the
 * outcome columns, the latest read selects the newest ARCHIVED row.
 *
 * @author birdbro
 */
@Mapper
public interface ReportPdfVersionMapper extends BaseMapper<ReportPdfVersion> {
}
