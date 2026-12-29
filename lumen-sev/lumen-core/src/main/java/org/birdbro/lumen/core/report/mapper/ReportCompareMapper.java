package org.birdbro.lumen.core.report.mapper;

import java.util.Date;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import org.birdbro.lumen.core.report.dto.ReportCompareCandidate;

/**
 * The multi-report compare candidate read mapper (us-multi-report-compare-sev): the
 * one paged cross-table query behind the compare picker. READ-ONLY; the US-side mapper
 * returns the US DTO without making lumen-core depend on the consumer surface.
 *
 * @author birdbro
 */
@Mapper
public interface ReportCompareMapper {

    /**
     * Pages signed report rows joined to their ORDER aggregate snapshots. Signed means
     * COMPLETED or PRINTED. The pagination interceptor rewrites this SELECT; no row is
     * written.
     *
     * @param page         MP pagination carrier
     * @param keyword      OR quick search over snapshot name/accession/patId/cardNo
     * @param examItemName exam item contains filter
     * @param windowStart  inclusive booking-time lower bound (null = unbounded)
     * @param windowEnd    inclusive booking-time upper bound (null = unbounded)
     * @return the signed candidate page
     */
    @Select("<script>"
            + "SELECT r.id AS report_id, o.id AS order_id, o.patient_uid AS pat_uid,"
            + " o.patient_snapshot->>'name' AS patient_name,"
            + " (o.patient_snapshot->>'gender')::int AS gender,"
            + " (SELECT string_agg(item_name, '、' ORDER BY item_name) FROM ("
            + "   SELECT DISTINCT item->>'itemName' AS item_name"
            + "   FROM jsonb_array_elements(o.exam_items) item"
            + "   WHERE item->>'itemName' IS NOT NULL AND item->>'itemName' &lt;&gt; ''"
            + " ) distinct_items) AS exam_item_name,"
            + " r.signed_by, r.signed_at, o.accession_no, o.booking_time, r.status"
            + " FROM exam_report_document r"
            + " JOIN exam_order o ON o.id = r.order_id AND o.deleted = 0"
            + " WHERE r.deleted = 0"
            + " AND r.status IN ('COMPLETED', 'PRINTED')"
            + " <if test='keyword != null'>"
            + " AND (o.patient_snapshot->>'name' LIKE CONCAT('%', #{keyword}, '%')"
            + " OR o.accession_no LIKE CONCAT('%', #{keyword}, '%')"
            + " OR o.patient_snapshot->>'patId' LIKE CONCAT('%', #{keyword}, '%')"
            + " OR o.patient_snapshot->>'cardNo' LIKE CONCAT('%', #{keyword}, '%'))"
            + " </if>"
            + " <if test='examItemName != null'>"
            + " AND EXISTS (SELECT 1 FROM jsonb_array_elements(o.exam_items) item"
            + " WHERE item->>'itemName' LIKE CONCAT('%', #{examItemName}, '%'))"
            + " </if>"
            + " <if test='windowStart != null and windowEnd != null'>"
            + " AND o.booking_time BETWEEN #{windowStart} AND #{windowEnd}"
            + " </if>"
            + " ORDER BY r.signed_at DESC NULLS LAST, r.id DESC"
            + "</script>")
    IPage<ReportCompareCandidate> selectCompareCandidates(Page<ReportCompareCandidate> page,
            @Param("keyword") String keyword, @Param("examItemName") String examItemName,
            @Param("windowStart") Date windowStart, @Param("windowEnd") Date windowEnd);
}
