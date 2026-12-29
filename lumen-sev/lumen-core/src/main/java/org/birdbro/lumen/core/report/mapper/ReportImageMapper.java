package org.birdbro.lumen.core.report.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import org.birdbro.lumen.core.report.entity.ReportImage;

/**
 * MyBatis-Plus mapper for {@code exam_report_image} (us-report-workflow-sev batch 1,
 * task 1.2 - the paste set's raw persistence surface). Batch 3 adds the IMAGE WRITE
 * mechanics (design decision 5): the HARD deletes behind unpin and the staging-file
 * cascade (the entity-CRUD delete route soft-deletes through the global logic-delete
 * field - dead-row history must never block a re-paste of the same staging file, so
 * the row removals are physical), every method name unique (never shadows a {@link
 * BaseMapper} statement - the mapper same-name hazard rule). The paste/reorder
 * behaviors belong to the US service's report surface
 * ({@code org.birdbro.lumen.core.report}).
 *
 * @author birdbro
 */
@Mapper
public interface ReportImageMapper extends BaseMapper<ReportImage> {

    /**
     * UNPIN (batch 3): physically removes ONE pasted image row - the image row only,
     * never the staged source file (the pool file outlives the paste). Hard DELETE so
     * the (capture_file_id, report_id) live-row pair never blocks a re-paste.
     *
     * @param id the image row id
     * @return removed rows (1 when the id existed)
     */
    @Delete("DELETE FROM exam_report_image WHERE id = #{id}")
    int hardDeleteById(@Param("id") Integer id);

    /**
     * STAGING-FILE CASCADE (batch 3, design decision 5): physically removes EVERY
     * pasted image row sourced from one staged capture file (the caller follows with a
     * hole-free renumber of each affected report). Hard DELETE for the same pair-index
     * rationale - the staged file's id may be reused by a re-paste later.
     *
     * @param captureFileId the staged source file id being deleted from the pool
     * @return removed rows
     */
    @Delete("DELETE FROM exam_report_image WHERE capture_file_id = #{captureFileId}")
    int hardDeleteByCaptureFileId(@Param("captureFileId") Integer captureFileId);
}
