package org.birdbro.lumen.core.report.service;

import java.util.List;

import org.birdbro.lumen.core.report.dto.ReportImagePasteRequest;
import org.birdbro.lumen.core.report.dto.ReportInstanceView;
import org.birdbro.lumen.core.report.dto.ReportLesionTagSnapshot;

/**
 * The report image service (报告贴图, us-report-workflow-sev batch 3, tasks 3.2-3.4;
 * specs/exam-report "Report Image Paste and Ordering" - the three scenarios ARE the
 * contract): the ordered formal set pasted from the staging pool, each image carrying
 * the {@code numberNo} sequence that drives the future print layout (user ruling #5 -
 * the paper image strip and the side panel consume the ONE list, read numberNo
 * ascending).
 *
 * <p>Recorded decisions (design.md 5 + the batch-3 report's stage-pin judgment): the
 * paste/unpin/reorder writes mutate the report's FORMAL set, so they ride the SAME
 * owner+stage predicate family as the lifecycle writes (the batch-2 report-write
 * guard) - the caller must hold the enter lock with the order IN_DIAGNOSIS; a foreign
 * operator or a wrong-stage report (e.g. signed) refuses with the lock-conflict shape
 * (the {@code ReportRefusals} family). The pool delete CASCADE stays lock-free (the
 * 免锁旁路). All three operations run in ONE transaction with the numberNo mutations
 * serialized per report through the kernel row lock.</p>
 *
 * @author birdbro
 */
public interface ReportImageService {

    /**
     * PASTE: pins a staged file onto the order's report, IDEMPOTENT per the
     * (staging-file, report) pair (design decision 5): re-pasting the same staged file
     * is a NO-OP returning the existing image (200, never a 4xx). RACE SAFETY rides
     * the serialization row lock (the kernel FOR UPDATE taken FIRST - twin pastes
     * serialize and the second reads the winner's row; the pair index stays the
     * idempotence KEY and the storage-level guarantee). The new image appends at
     * max(numberNo)+1. The staged file must exist and belong to THIS order
     * (cross-order pastes refuse A0400).
     *
     * @param orderId       the order id whose report receives the paste
     * @param captureFileId the staged source file id
     * @return the refreshed instance view (the paste list numberNo ascending)
     */
    ReportInstanceView paste(Integer orderId, Integer captureFileId);

    /**
     * PASTE with an explicit request face (stage D additive overload): the request
     * may carry the frontend-composed lesion-tag snapshot. Existing ids-only callers
     * and behavior stay unchanged.
     *
     * @param orderId the order id whose report receives the paste
     * @param request the staged file and optional tag snapshot
     * @return the refreshed instance view
     */
    ReportInstanceView paste(Integer orderId, ReportImagePasteRequest request);

    /**
     * PASTE with the tag snapshot at paste time (stage D additive overload). A null
     * snapshot is the US 不标记 path; a present snapshot persists exactly as given.
     *
     * @param orderId       the order id whose report receives the paste
     * @param captureFileId the staged source file id
     * @param tag           the frontend-composed snapshot, or null
     * @return the refreshed instance view
     */
    ReportInstanceView paste(Integer orderId, Integer captureFileId,
            ReportLesionTagSnapshot tag);

    /**
     * TAG RE-SELECT (stage D additive seam): overwrites the image's snapshot under
     * the draft-save envelope; null clears the four columns in one update.
     *
     * @param orderId  the order id whose report owns the image
     * @param imageId  the pasted image id
     * @param tag      the replacement snapshot, or null for 不标记
     * @return the refreshed instance view
     */
    ReportInstanceView updateTag(Integer orderId, Integer imageId,
            ReportLesionTagSnapshot tag);

    /**
     * UNPIN: removes ONE pasted image row - the image row only, the staged source file
     * SURVIVES in the pool (spec: unpinning removes the report image WITHOUT deleting
     * the staging file); the remaining images renumber 1..N without gaps (the 补洞
     * write-back). The image must exist on THIS report (A0400 otherwise).
     *
     * @param orderId the order id whose report loses the paste
     * @param imageId the image row id to unpin
     * @return the refreshed instance view (compacted paste list)
     */
    ReportInstanceView unpin(Integer orderId, Integer imageId);

    /**
     * REORDER: the drag-reorder write-back (design decision 5 - 一次事务按提交序列回写
     * 1..N): the submitted image-id list is the NEW sequence - the images renumber
     * 1..N in the submitted order in one transaction, and the next read returns them
     * sorted by the new numberNo. The submitted list must cover EXACTLY the report's
     * current paste set (no unknown ids, no duplicates, no omissions - a partial batch
     * would contradict the hole-free 1..N contract) and refuses A0400 otherwise.
     *
     * @param orderId  the order id whose report is reordered
     * @param imageIds the image row ids in the NEW display order
     * @return the refreshed instance view (the paste list in the submitted order)
     */
    ReportInstanceView reorder(Integer orderId, List<Integer> imageIds);
    // ------------------------------------------------- row variants (report-partition 4.4)

    /** PASTE ROW: the per-row paste - the image pins to the ACTIVE tab's row. */
    ReportInstanceView paste(Integer orderId, Integer repId, Integer captureFileId,
            ReportLesionTagSnapshot tag);

    /** UNPIN ROW: the per-row unpin. */
    ReportInstanceView unpin(Integer orderId, Integer repId, Integer imageId);

    /** UPDATE TAG ROW: the per-row tag rewrite. */
    ReportInstanceView updateTag(Integer orderId, Integer repId, Integer imageId,
            ReportLesionTagSnapshot tag);

    /** REORDER ROW: the per-row sequence write. */
    ReportInstanceView reorder(Integer orderId, Integer repId, List<Integer> imageIds);
}
