package org.birdbro.lumen.core.report.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.birdbro.lumen.core.report.entity.ReportInstance;

/**
 * MyBatis-Plus mapper for {@code exam_report_document} (us-report-workflow-sev batch 1, task 1.2
 * - the kernel report domain's raw persistence surface). Batch 2 adds the LIFECYCLE's
 * conditional lock/stage SQL (design.md decision 1: the lock predicate is one
 * conditional UPDATE - acquire via the insert-or-grab upsert whose guard is the
 * predicate {@code lock_owner_uid IS NULL OR = :me}, validate via the owner-only arm;
 * a 0-row result is the caller's lock-conflict signal). Every method name is unique
 * (never shadows a {@link BaseMapper} statement - the mapper same-name hazard rule);
 * the jsonb content rides the explicit {@code ::jsonb} cast on the raw-SQL route (the
 * typed handler stays the entity-CRUD route). The LIFECYCLE service layer that drives
 * these lives in the consumer's surface ({@code org.birdbro.lumen.core.report}).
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
     * free or already the caller's own (re-enter) AND the row still stands IN_DIAGNOSIS
     * (user ruling 2026-12-08: a SIGNED row is a view target - the enter never grabs
     * its pair nor flips its token; the explicit 修改报告 reopen verb owns the recall),
     * stamping {@code lock_owner_uid}/{@code lock_at} and mirroring the IN_DIAGNOSIS
     * token. Returns 1 when the lock is held by the caller afterwards, 0 when another
     * operator holds it or the row moved signed (the lock-conflict signal). The
     * content argument is the SERIALIZED empty skeleton document (the insert branch's
     * starting content); the conflict-update branch never touches it.
     *
     * @param orderId     the owning order id
     * @param operatorUid the entering operator (the lock owner)
     * @param contentJson the serialized skeleton content (insert branch only)
     * @return 1 acquired (insert or re-grab), 0 lock conflict / signed row
     */
    @Update("INSERT INTO exam_report_document (order_id, content, status, lock_owner_uid, lock_at,"
            + " create_by) VALUES (#{orderId}, #{contentJson}::jsonb, 'IN_DIAGNOSIS',"
            + " #{operatorUid}, NOW(), #{operatorUid})"
            + " ON CONFLICT (order_id) DO UPDATE"
            + " SET lock_owner_uid = EXCLUDED.lock_owner_uid, lock_at = EXCLUDED.lock_at,"
            + " status = 'IN_DIAGNOSIS', update_time = NOW()"
            + " WHERE (exam_report_document.lock_owner_uid IS NULL"
            + " OR exam_report_document.lock_owner_uid = EXCLUDED.lock_owner_uid)"
            + " AND exam_report_document.status IN ('IN_DIAGNOSIS', 'REGISTERED')")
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
    @Update("UPDATE exam_report_document SET content = #{contentJson}::jsonb, lock_at = NOW(),"
            + " update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE order_id = #{orderId} AND lock_owner_uid = #{operatorUid}"
            + " AND status = 'IN_DIAGNOSIS' AND deleted = 0")
    int saveDraftLocked(@Param("orderId") Integer orderId,
            @Param("operatorUid") Integer operatorUid,
            @Param("contentJson") String contentJson);

    /**
     * RECORD DOCTOR: the explicit picker write, riding the same owner+stage predicate as the
     * draft (us-report-record-doctor-sev D3). The write is immediate but never crosses a stage
     * or owner boundary; a 0-row answer is the caller's lock-conflict/wrong-stage signal. The
     * service validates the uid against the directory before calling this.
     *
     * @param orderId     the owning order id
     * @param operatorUid the caller (must be the lock owner)
     * @param recordBy    the selected record doctor uid
     * @return 1 selected, 0 refused
     */
    @Update("UPDATE exam_report_document SET record_by = #{recordBy},"
            + " update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE order_id = #{orderId} AND lock_owner_uid = #{operatorUid}"
            + " AND status = 'IN_DIAGNOSIS' AND deleted = 0")
    int setRecordDoctorLocked(@Param("orderId") Integer orderId,
            @Param("operatorUid") Integer operatorUid,
            @Param("recordBy") Integer recordBy);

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
    @Update("UPDATE exam_report_document SET status = 'COMPLETED', signed_by = #{operatorUid},"
            + " signed_at = NOW(), update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE order_id = #{orderId} AND lock_owner_uid = #{operatorUid}"
            + " AND status = 'IN_DIAGNOSIS' AND deleted = 0")
    int signOnSubmit(@Param("orderId") Integer orderId,
            @Param("operatorUid") Integer operatorUid);

    /**
     * SUBMIT WITH RECORD DOCTOR FALLBACK (us-report-record-doctor-sev D3): the sign stamp keeps
     * an explicit record doctor; a NULL selection falls back to the submitting operator so every
     * signed report has one. The owner+stage predicate is identical to
     * {@link #signOnSubmit(Integer, Integer)}; this NEW method leaves that existing statement
     * untouched.
     *
     * @param orderId     the owning order id
     * @param operatorUid the submitting operator (must be the lock owner)
     * @return 1 signed, 0 refused
     */
    @Update("UPDATE exam_report_document SET status = 'COMPLETED', signed_by = #{operatorUid},"
            + " signed_at = NOW(), record_by = COALESCE(record_by, #{operatorUid}),"
            + " update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE order_id = #{orderId} AND lock_owner_uid = #{operatorUid}"
            + " AND status = 'IN_DIAGNOSIS' AND deleted = 0")
    int signOnSubmitWithRecordDoctor(@Param("orderId") Integer orderId,
            @Param("operatorUid") Integer operatorUid);

    /**
     * SUBMIT RELEASE (user ruling 2026-12-08, the RCP-aligned status-keyed lock): a
     * COMPLETED report is SIGNED, never "being written" - the lock pair must not
     * survive the sign landing, or another doctor's enter hits the lock-conflict mask
     * on a report nobody is editing (the recall edge re-opens it freely). The
     * owner+COMPLETED predicate mirrors the sign's own arm (the caller runs it inside
     * the submit transaction, right after {@link #signOnSubmit}).
     *
     * @param orderId     the owning order id
     * @param operatorUid the signing operator (must be the lock owner)
     * @return 1 released, 0 nothing to release
     */
    @Update("UPDATE exam_report_document SET lock_owner_uid = NULL, lock_at = NULL,"
            + " update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE order_id = #{orderId} AND lock_owner_uid = #{operatorUid}"
            + " AND status = 'COMPLETED' AND deleted = 0")
    int releaseOnSubmit(@Param("orderId") Integer orderId,
            @Param("operatorUid") Integer operatorUid);

    /**
     * REOPEN GRAB (user ruling 2026-12-08, the explicit 修改报告 verb): the signed
     * recall re-opens the instance - the token flips back to IN_DIAGNOSIS and the
     * caller's pair pins in ONE statement, stage-pinned to the signed states (the
     * enter's own grab refuses signed rows; only this verb may grab them). Ownerless
     * by design: any doctor may re-open a signed report for correction (the machine's
     * recall edge + the REOPEN log row carry the who/when).
     *
     * @param orderId     the owning order id
     * @param operatorUid the re-opening operator (the new lock owner)
     * @return 1 re-opened, 0 the row is not signed (nothing to recall)
     */
    @Update("UPDATE exam_report_document SET status = 'IN_DIAGNOSIS', lock_owner_uid = #{operatorUid},"
            + " lock_at = NOW(), update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE order_id = #{orderId}"
            + " AND status IN ('COMPLETED', 'PRINTED') AND deleted = 0")
    int grabOnReopen(@Param("orderId") Integer orderId,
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
    @Update("UPDATE exam_report_document SET lock_owner_uid = NULL, lock_at = NULL,"
            + " status = 'REGISTERED', update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE order_id = #{orderId} AND lock_owner_uid = #{operatorUid}"
            + " AND status = 'IN_DIAGNOSIS' AND deleted = 0")
    int releaseOnAbandon(@Param("orderId") Integer orderId,
            @Param("operatorUid") Integer operatorUid);

    /**
     * ABANDON WITH RECORD DOCTOR CLEAR (us-report-record-doctor-sev D3): the backward release
     * also clears the explicit picker choice - a new operator may pick up the abandoned report.
     * The predicate mirrors {@link #releaseOnAbandon(Integer, Integer)}; the existing statement
     * stays untouched.
     *
     * @param orderId     the owning order id
     * @param operatorUid the abandoning operator (must be the lock owner)
     * @return 1 released, 0 refused
     */
    @Update("UPDATE exam_report_document SET lock_owner_uid = NULL, lock_at = NULL,"
            + " status = 'REGISTERED', record_by = NULL,"
            + " update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE order_id = #{orderId} AND lock_owner_uid = #{operatorUid}"
            + " AND status = 'IN_DIAGNOSIS' AND deleted = 0")
    int releaseOnAbandonClearingRecordDoctor(@Param("orderId") Integer orderId,
            @Param("operatorUid") Integer operatorUid);

    // ------------------------------------------------------------------
    // report-partition task 4 (2026-12-30): the per-ROW variants. The partition
    // retired the order-based 1:1 (K >= 1 document rows per order, keyed by
    // report_id), so every lifecycle write keys ITS OWN row - the orderId-keyed
    // statements above stay untouched (the additive-first discipline; the abandon
    // release intentionally remains ORDER-level: abandoning releases the whole
    // order's held rows in one statement).

    /**
     * ENTER ROW: the per-report-row skeleton + lock grab (the
     * {@link #acquireEnterLock(Integer, Integer, String)} counterpart keyed by
     * {@code report_id}): INSERTs the row's skeleton document (content = the
     * serialized empty skeleton, item_ids = the row's partition) when absent, or
     * re-grabs the free/own lock on the stage-pinned live row. The unique
     * {@code uk_exam_report_document_report} index is the conflict target.
     *
     * @param reportId    the owning status row (exam_report.id)
     * @param orderId     the owning order id
     * @param operatorUid the entering operator (the lock owner)
     * @param contentJson the serialized skeleton content (insert branch only)
     * @param itemIdsJson the serialized item_ids partition (insert branch only)
     * @return 1 acquired (insert or re-grab), 0 lock conflict / signed row
     */
    @Update("INSERT INTO exam_report_document (order_id, report_id, content, status,"
            + " lock_owner_uid, lock_at, item_ids, create_by)"
            + " VALUES (#{orderId}, #{reportId}, #{contentJson}::jsonb, 'IN_DIAGNOSIS',"
            + " #{operatorUid}, NOW(), #{itemIdsJson}::jsonb, #{operatorUid})"
            + " ON CONFLICT (report_id) DO UPDATE"
            + " SET lock_owner_uid = EXCLUDED.lock_owner_uid, lock_at = EXCLUDED.lock_at,"
            + " status = 'IN_DIAGNOSIS', update_time = NOW()"
            + " WHERE (exam_report_document.lock_owner_uid IS NULL"
            + " OR exam_report_document.lock_owner_uid = EXCLUDED.lock_owner_uid)"
            + " AND exam_report_document.status IN ('IN_DIAGNOSIS', 'REGISTERED')")
    int acquireEnterLockRow(@Param("reportId") Integer reportId,
            @Param("orderId") Integer orderId,
            @Param("operatorUid") Integer operatorUid,
            @Param("contentJson") String contentJson,
            @Param("itemIdsJson") String itemIdsJson);

    /**
     * DRAFT ROW: the per-row autosave write (the {@link #saveDraftLocked} counterpart
     * keyed by report_id, same owner+stage predicate shape).
     *
     * @return 1 saved, 0 refused (lock conflict or the row not in IN_DIAGNOSIS)
     */
    @Update("UPDATE exam_report_document SET content = #{contentJson}::jsonb, lock_at = NOW(),"
            + " update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE report_id = #{reportId} AND lock_owner_uid = #{operatorUid}"
            + " AND status = 'IN_DIAGNOSIS' AND deleted = 0")
    int saveDraftRowLocked(@Param("reportId") Integer reportId,
            @Param("operatorUid") Integer operatorUid,
            @Param("contentJson") String contentJson);

    /**
     * SIGN ROW: the per-row sign stamp (the
     * {@link #signOnSubmitWithRecordDoctor(Integer, Integer)} counterpart keyed by
     * report_id) - signing ONE row of the order; the ORDER flips COMPLETED only when
     * this was the last unsigned row (the caller's aggregation).
     *
     * @return 1 signed, 0 refused (lock conflict or the row not in IN_DIAGNOSIS)
     */
    @Update("UPDATE exam_report_document SET status = 'COMPLETED', signed_by = #{operatorUid},"
            + " signed_at = NOW(), record_by = COALESCE(record_by, #{operatorUid}),"
            + " update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE report_id = #{reportId} AND lock_owner_uid = #{operatorUid}"
            + " AND status = 'IN_DIAGNOSIS' AND deleted = 0")
    int signOnSubmitRowWithRecordDoctor(@Param("reportId") Integer reportId,
            @Param("operatorUid") Integer operatorUid);

    /**
     * SIGN ROW RELEASE (the {@link #releaseOnSubmit} counterpart keyed by report_id):
     * the signed ROW's lock pair clears - the OTHER rows of the order keep the held
     * lock while the operator works on (the order-level release rides abandon only).
     *
     * @return 1 released, 0 nothing to release
     */
    @Update("UPDATE exam_report_document SET lock_owner_uid = NULL, lock_at = NULL,"
            + " update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE report_id = #{reportId} AND lock_owner_uid = #{operatorUid}"
            + " AND status = 'COMPLETED' AND deleted = 0")
    int releaseOnSubmitRow(@Param("reportId") Integer reportId,
            @Param("operatorUid") Integer operatorUid);

    /**
     * PARTITION MIRROR (report-partition task 5): the kept row's document row mirrors
     * the adjusted partition (merge union / split first-item) - the document row may
     * not exist yet (never entered), a 0-row answer is the normal no-document case.
     *
     * @param reportId    the owning status row (exam_report.id)
     * @param itemIdsJson the serialized adjusted item_ids partition
     * @return 1 mirrored, 0 no document row yet
     */
    @Update("UPDATE exam_report_document SET item_ids = #{itemIdsJson}::jsonb,"
            + " update_time = NOW() WHERE report_id = #{reportId} AND deleted = 0")
    int updateItemIds(@Param("reportId") Integer reportId,
            @Param("itemIdsJson") String itemIdsJson);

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
    @Select("SELECT id FROM exam_report_document WHERE order_id = #{orderId} AND deleted = 0"
            + " FOR UPDATE")
    Integer selectOrderIdForUpdate(@Param("orderId") Integer orderId);

    /**
     * ROW SERIALIZATION (report-partition task 4.4): the per-row counterpart - the
     * paste/unpin/reorder numbering serializes PER REPORT ROW now (K rows per order).
     *
     * @param reportId the owning status row (exam_report.id)
     * @return the document row id (locked until the caller's transaction ends), or null
     */
    @Select("SELECT id FROM exam_report_document WHERE report_id = #{reportId}"
            + " AND deleted = 0 FOR UPDATE")
    Integer selectReportIdForUpdate(@Param("reportId") Integer reportId);

    /**
     * TEMPLATE ANCHOR RECORD (report-print-template batch 3, task 3.2): stamps the
     * applied writing-template id onto the instance, riding the SAME owner+stage
     * predicate as the draft save it accompanies (the recording joins the draft's
     * transaction, never runs alone). Re-applying a template overwrites with the
     * latest id; a save without an applied template never calls this (null-safe
     * omission - the column stays as-is). Returns 0 when the predicate fails.
     *
     * @param orderId     the owning order id
     * @param operatorUid the caller (must be the lock owner)
     * @param repTempId   the applied writing-template id
     * @return 1 recorded, 0 refused
     */
    @Update("UPDATE exam_report_document SET rep_temp_id = #{repTempId},"
            + " update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE order_id = #{orderId} AND lock_owner_uid = #{operatorUid}"
            + " AND status = 'IN_DIAGNOSIS' AND deleted = 0")
    int recordAppliedTemplate(@Param("orderId") Integer orderId,
            @Param("operatorUid") Integer operatorUid,
            @Param("repTempId") Integer repTempId);

    /**
     * RECORD APPLIED TEMPLATE ROW (report-partition task 4): the per-row counterpart
     * keyed by report_id - the active tab's applied template stamps ITS row only.
     *
     * @return 1 recorded, 0 refused
     */
    @Update("UPDATE exam_report_document SET rep_temp_id = #{repTempId},"
            + " update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE report_id = #{reportId} AND lock_owner_uid = #{operatorUid}"
            + " AND status = 'IN_DIAGNOSIS' AND deleted = 0")
    int recordAppliedTemplateRow(@Param("reportId") Integer reportId,
            @Param("operatorUid") Integer operatorUid,
            @Param("repTempId") Integer repTempId);

    /**
     * RECORD DOCTOR ROW (report-partition task 4): the per-row counterpart keyed by
     * report_id - the picker acts on the ACTIVE tab's row only.
     *
     * @return 1 selected, 0 refused
     */
    @Update("UPDATE exam_report_document SET record_by = #{recordBy},"
            + " update_by = #{operatorUid}, update_time = NOW()"
            + " WHERE report_id = #{reportId} AND lock_owner_uid = #{operatorUid}"
            + " AND status = 'IN_DIAGNOSIS' AND deleted = 0")
    int setRecordDoctorRowLocked(@Param("reportId") Integer reportId,
            @Param("operatorUid") Integer operatorUid,
            @Param("recordBy") Integer recordBy);

    /**
     * PRINT MIRROR (report-print-template batch 3, task 3.3): flips the instance's
     * mirrored token to PRINTED alongside the order machine's COMPLETED &rarr; PRINTED
     * transition inside the print transaction (the instance mirrors the order token,
     * the sign/abandon shape). Ownerless by design: ANY operator may print a signed
     * report - the signed states are the whole predicate, the enter lock is not
     * involved. Reprints (already PRINTED) never call this. Returns 0 when the row
     * moved under the caller (the refusal rolls the transaction back).
     *
     * @param orderId the owning order id
     * @return 1 marked, 0 the instance is not COMPLETED anymore
     */
    @Update("UPDATE exam_report_document SET status = 'PRINTED', update_time = NOW()"
            + " WHERE order_id = #{orderId} AND status = 'COMPLETED' AND deleted = 0")
    int markPrinted(@Param("orderId") Integer orderId);

    /**
     * MARK PRINTED ROW (report-partition 4.4): the per-row counterpart - the printed
     * ROW mirrors the PRINTED token; the other rows keep their own states.
     *
     * @return 1 mirrored, 0 nothing to mirror
     */
    @Update("UPDATE exam_report_document SET status = 'PRINTED', update_time = NOW()"
            + " WHERE report_id = #{reportId} AND deleted = 0")
    int markPrintedRow(@Param("reportId") Integer reportId);
}
