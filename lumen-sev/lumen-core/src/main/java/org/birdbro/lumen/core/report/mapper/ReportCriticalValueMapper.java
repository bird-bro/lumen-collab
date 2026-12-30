package org.birdbro.lumen.core.report.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.birdbro.lumen.core.report.entity.ReportCriticalValue;

/**
 * MyBatis-Plus mapper for {@code exam_report_critical_value} (us-report-critical-value-sev).
 * Conditional SQL keeps the one-live-row replacement and REPORTED -> CONFIRMED transition
 * race-safe; the BaseMapper insert creates each new event.
 *
 * @author birdbro
 */
@Mapper
public interface ReportCriticalValueMapper extends BaseMapper<ReportCriticalValue> {

    /** The one live event for the order (null = none); the caller owns report-row locking. */
    @Select("SELECT * FROM exam_report_critical_value WHERE order_id = #{orderId}"
            + " AND deleted = 0")
    ReportCriticalValue selectLiveByOrderId(@Param("orderId") Integer orderId);

    /** The one live event for the ROW (report-partition 4.4; null = none). */
    @Select("SELECT * FROM exam_report_critical_value WHERE report_id = #{reportId}"
            + " AND deleted = 0")
    ReportCriticalValue selectLiveByReportId(@Param("reportId") Integer reportId);

    /** Soft-deletes the live REPORTED event before inserting its replacement; 0 = none. */
    @Update("UPDATE exam_report_critical_value SET deleted = 1,"
            + " update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE report_id = #{reportId} AND status = 'REPORTED' AND deleted = 0")
    int deleteLiveReported(@Param("reportId") Integer reportId,
            @Param("operatorUid") Integer operatorUid);

    /** Transitions only a live REPORTED event; 0 = already confirmed/absent/moved. */
    @Update("UPDATE exam_report_critical_value SET status = 'CONFIRMED',"
            + " confirmed_by = #{operatorUid}, confirmed_at = NOW(),"
            + " update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE report_id = #{reportId} AND status = 'REPORTED' AND deleted = 0")
    int confirmLiveReported(@Param("reportId") Integer reportId,
            @Param("operatorUid") Integer operatorUid);

    /** Revokes either a live REPORTED or CONFIRMED event; 0 = no cancellable event. */
    @Update("UPDATE exam_report_critical_value SET status = 'CANCELLED',"
            + " cancelled_by = #{operatorUid}, cancelled_at = NOW(),"
            + " update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE report_id = #{reportId} AND status IN ('REPORTED', 'CONFIRMED')"
            + " AND deleted = 0")
    int cancelLive(@Param("reportId") Integer reportId,
            @Param("operatorUid") Integer operatorUid);

    /** Soft-deletes a live REPORTED/CANCELLED event before its replacement. */
    @Update("UPDATE exam_report_critical_value SET deleted = 1,"
            + " update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE report_id = #{reportId} AND status IN ('REPORTED', 'CANCELLED')"
            + " AND deleted = 0")
    int deleteLiveForReplacement(@Param("reportId") Integer reportId,
            @Param("operatorUid") Integer operatorUid);
}
