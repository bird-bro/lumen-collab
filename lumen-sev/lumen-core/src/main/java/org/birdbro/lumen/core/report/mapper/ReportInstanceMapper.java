package org.birdbro.lumen.core.report.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.birdbro.lumen.core.report.entity.ReportInstance;

/**
 * MyBatis-Plus mapper for {@code us_report} (us-report-workflow-sev batch 1, task 1.2
 * - the kernel report domain's raw persistence surface). Batch 2 adds the LIFECYCLE's
 * conditional lock/stage SQL (design.md decision 1: the lock predicate is one
 * conditional UPDATE - acquire via the insert-or-grab upsert whose guard is the
 * predicate {@code lock_owner_uid IS NULL OR = :me}, validate via the owner-only arm;
 * a 0-row result is the caller's lock-conflict signal). Every method name is unique
 * (never shadows a {@link BaseMapper} statement - the mapper same-name hazard rule);
 * the jsonb content rides the explicit {@code ::jsonb} cast on the raw-SQL route (the
 * typed handler stays the entity-CRUD route). The LIFECYCLE service layer that drives
 * these lives in the consumer's surface ({@code org.birdbro.lumen.us.report}).
 *
 * @author birdbro
 */
@Mapper
public interface ReportInstanceMapper extends BaseMapper<ReportInstance> {

    /**
     * ENTER: acquires the single-owner report lock, merging the instance INSERT and
     * the lock grab into ONE idempotent statement (design decision 1 - 插行与抢锁幂等
     * 合并): a missing row inserts the skeleton instance (status IN_DIAGNOSIS, the
     * caller both creates and locks); an existing row grabs the lock ONLY when it is
     * free or already the caller's own (re-enter), stamping {@code lock_owner_uid}/
     * {@code lock_at} and mirroring the IN_DIAGNOSIS token - the guard is the decision-1
     * predicate evaluated against the EXISTING row. Returns 1 when the lock is held by
     * the caller afterwards, 0 when another operator holds it (the lock-conflict
     * signal). The content argument is the SERIALIZED empty skeleton document (the
     * insert branch's starting content); the conflict-update branch never touches it.
     *
     * @param orderId     the owning order id
     * @param operatorUid the entering operator (the lock owner)
     * @param contentJson the serialized skeleton content (insert branch only)
     * @return 1 acquired (insert or re-grab), 0 lock conflict
     */
    @Update("INSERT INTO us_report (order_id, content, status, lock_owner_uid, lock_at,"
            + " create_by) VALUES (#{orderId}, #{contentJson}::jsonb, 'IN_DIAGNOSIS',"
            + " #{operatorUid}, NOW(), #{operatorUid})"
            + " ON CONFLICT (order_id) DO UPDATE"
            + " SET lock_owner_uid = EXCLUDED.lock_owner_uid, lock_at = EXCLUDED.lock_at,"
            + " status = 'IN_DIAGNOSIS', update_time = NOW()"
            + " WHERE us_report.lock_owner_uid IS NULL"
            + " OR us_report.lock_owner_uid = EXCLUDED.lock_owner_uid")
    int acquireEnterLock(@Param("orderId") Integer orderId,
            @Param("operatorUid") Integer operatorUid,
            @Param("contentJson") String contentJson);

    /**
     * DRAFT: the full-content autosave write, carrying its OWN owner+stage predicate -
     * the row updates only when the caller holds the lock AND the report stands in
     * IN_DIAGNOSIS (a completed/abandoned report never reopens through a draft). The
     * {@code lock_at} refresh keeps the held lock's acquisition moment fresh while the
     * operator actively edits. Returns 0 when the predicate fails (the lock-conflict /
     * wrong-stage signal). The content argument is the SERIALIZED submitted document
     * (verbatim persistence - structure never mutated server-side, ruling #9).
     *
     * @param orderId     the owning order id
     * @param operatorUid the caller (must be the lock owner)
     * @param contentJson the serialized full content document
     * @return 1 saved, 0 refused (lock conflict or the report not in IN_DIAGNOSIS)
     */
    @Update("UPDATE us_report SET content = #{contentJson}::jsonb, lock_at = NOW(),"
            + " update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE order_id = #{orderId} AND lock_owner_uid = #{operatorUid}"
            + " AND status = 'IN_DIAGNOSIS' AND deleted = 0")
    int saveDraftLocked(@Param("orderId") Integer orderId,
            @Param("operatorUid") Integer operatorUid,
            @Param("contentJson") String contentJson);

    /**
     * SUBMIT: the sign stamp (提交即签 - 报告医师 = the submitting operator, 诊断时间 =
     * the submit moment) riding the SAME owner+stage predicate as the draft - the row
     * signs only when the caller holds the lock AND the report stands in IN_DIAGNOSIS.
     * The paired ORDER-token transition (IN_DIAGNOSIS &rarr; COMPLETED) goes through
     * the kernel state machine inside the caller's transaction. Returns 0 when the
     * predicate fails (the lock-conflict signal, same shape as the draft/abandon).
     *
     * @param orderId     the owning order id
     * @param operatorUid the submitting operator (must be the lock owner)
     * @return 1 signed, 0 refused
     */
    @Update("UPDATE us_report SET status = 'COMPLETED', signed_by = #{operatorUid},"
            + " signed_at = NOW(), update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE order_id = #{orderId} AND lock_owner_uid = #{operatorUid}"
            + " AND status = 'IN_DIAGNOSIS' AND deleted = 0")
    int signOnSubmit(@Param("orderId") Integer orderId,
            @Param("operatorUid") Integer operatorUid);

    /**
     * ABANDON: releases the lock (the pair cleared to NULL) and mirrors the REGISTERED
     * token onto the instance, riding the SAME owner+stage predicate - the report
     * instance itself SURVIVES (content, and by omission the pool/paste children, live
     * on for the next enter). Returns 0 when the predicate fails (the lock-conflict
     * signal; a completed report never abandons).
     *
     * @param orderId     the owning order id
     * @param operatorUid the abandoning operator (must be the lock owner)
     * @return 1 released, 0 refused
     */
    @Update("UPDATE us_report SET lock_owner_uid = NULL, lock_at = NULL,"
            + " status = 'REGISTERED', update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE order_id = #{orderId} AND lock_owner_uid = #{operatorUid}"
            + " AND status = 'IN_DIAGNOSIS' AND deleted = 0")
    int releaseOnAbandon(@Param("orderId") Integer orderId,
            @Param("operatorUid") Integer operatorUid);

    /**
     * CAPTURE/IMAGE NUMBERING SERIALIZATION (us-report-workflow-sev batch 3): takes the
     * report ROW's database lock (FOR UPDATE) inside the caller's transaction, so the
     * number_no mutations (paste append, unpin renumber, drag reorder, and the
     * pool-delete cascade) serialize per report - two near-simultaneous pastes cannot
     * both read the same max numberNo, and a concurrent paste cannot interleave with
     * the cascade's renumber. This is a TRANSACTIONAL ROW LOCK, never a report-lock
     * CHECK: it refuses nothing and touches no column (the pool's 免锁旁路 stays -
     * pool writes run with or without the report lock held). Returns the instance row
     * id, or NULL when the order carries no instance (nothing to serialize either).
     *
     * @param orderId the owning order id
     * @return the instance row id (locked until the caller's transaction ends), or null
     */
    @Select("SELECT id FROM us_report WHERE order_id = #{orderId} AND deleted = 0"
            + " FOR UPDATE")
    Integer selectOrderIdForUpdate(@Param("orderId") Integer orderId);
}
