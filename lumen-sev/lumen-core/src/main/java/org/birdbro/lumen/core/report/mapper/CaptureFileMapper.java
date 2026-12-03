package org.birdbro.lumen.core.report.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;
import org.birdbro.lumen.core.report.entity.CaptureFile;

/**
 * MyBatis-Plus mapper for {@code us_capture_file} (us-report-workflow-sev batch 1,
 * task 1.2 - the staging pool's raw persistence surface). The pool's create/list/
 * delete endpoints (the 免锁旁路) belong to the US service's report surface in later
 * batches - this mapper stays the vanilla CRUD base, NO custom methods yet (the jsonb
 * hazard rule: never add a method that shadows an existing one).
 *
 * @author birdbro
 */
@Mapper
public interface CaptureFileMapper extends BaseMapper<CaptureFile> {
}
