package org.birdbro.lumen.core.report.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import org.birdbro.lumen.core.report.entity.CaptureFile;

/**
 * MyBatis-Plus mapper for {@code exam_capture_file} (us-report-workflow-sev batch 1,
 * task 1.2 - the staging pool's raw persistence surface). Batch 3 adds the pool DELETE
 * mechanics: the entity-CRUD delete route soft-deletes through the global logic-delete
 * field, but the pool FLOWS HARD-DELETE (the V62 DDL header's own contract - the
 * 免锁旁路 bypass rows are staging, their history is not kept), so the removal is
 * physical. Every method name unique (never shadows a {@link BaseMapper} statement -
 * the mapper same-name hazard rule).
 *
 * @author birdbro
 */
@Mapper
public interface CaptureFileMapper extends BaseMapper<CaptureFile> {

    /**
     * POOL DELETE (batch 3): physically removes the staged file row (the caller
     * cascades the pasted images and renumbers each affected report first/after, in
     * the SAME transaction). The bytes on disk are staging leftovers and survive
     * (the pool contract keeps no disk GC - v1).
     *
     * @param id the pool row id
     * @return removed rows (1 when the id existed)
     */
    @Delete("DELETE FROM exam_capture_file WHERE id = #{id}")
    int hardDeleteById(@Param("id") Integer id);
}
