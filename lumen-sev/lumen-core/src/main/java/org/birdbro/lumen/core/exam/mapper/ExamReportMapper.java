package org.birdbro.lumen.core.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Param;
import org.birdbro.lumen.core.exam.entity.ExamReport;

/**
 * MyBatis-Plus mapper for {@code exam_report} (lumen-core-registration-kernel task
 * 2.2) - the 1:1 report-placeholder member of the aggregate. The report domain lands
 * with its own later proposal; this mapper stays the minimal persistence surface the
 * kernel guards read.
 *
 * @author birdbro
 */
@Mapper
public interface ExamReportMapper extends BaseMapper<ExamReport> {

    /**
     * MARK ISSUED (report-partition task 4; the per-row 已出 fact): the signed row's
     * kernel-guard status lands here - the cancel-refusal and snapshot-refresh guards
     * read THIS status (the document row's COMPLETED is the writing-surface state;
     * this is the kernel's 已出 projection). Keyed by the status row id.
     *
     * @param id the report status row (exam_report.id)
     * @return 1 marked, 0 no such live row
     */
    @Update("UPDATE exam_report SET status = 'ISSUED', update_time = NOW()"
            + " WHERE id = #{id} AND deleted = 0")
    int markIssued(@Param("id") Integer id);
}
