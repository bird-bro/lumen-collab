package org.birdbro.lumen.core.report.service;

import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import org.birdbro.lumen.core.report.dto.CaptureFileItem;

/**
 * The capture staging pool service (采图临时池, us-report-workflow-sev batch 3, task
 * 3.1; specs/exam-report "Capture Staging Pool" - the two scenarios ARE the contract):
 * collects camera frames, uploads, and WebM recordings as per-order staging files BEFORE they
 * become report images (user ruling #4 两段式 - the floating-window frames and the
 * manual uploads and recordings share the ONE endpoint). Staging operates as the 免锁旁路: NONE of
 * the three operations requires or touches the report lock - the pre-registration
 * capture path works from the queue before any enter, and a capture lands even while
 * ANOTHER operator holds the report lock (spec Scenario "Staging capture bypasses the
 * report lock": no lock check, no token change). Staging files survive abandon and
 * re-enter.
 *
 * <p>Recorded decisions (design.md 5): the delete cascades - deleting a staged file
 * that is already pasted removes the pasted image rows too and renumbers each
 * affected report's surviving set 1..N without gaps; the whole cascade is ONE
 * transaction. The numberNo mutations serialize per report through the kernel row
 * lock ({@code ReportInstanceMapper#selectOrderIdForUpdate} - a transactional DB row
 * lock, never a report-lock CHECK, so the 免锁旁路 stays honest).</p>
 *
 * @author birdbro
 */
public interface CaptureService {

    /**
     * UPLOAD: stores a PNG/JPG frame/upload or WebM recording for the order (the org-logo-upload storage
     * convention - FileUtils under {@code upload.home}, the returned value is the
     * {@code /profile/captures/...} url served anonymously) and persists the pool row
     * (order anchor, url, mime, original display name). The order must exist; the
     * extension whitelist is png/jpg/jpeg/webm (case-insensitive); every rejection answers
     * A0400 and persists nothing. NO lock check (免锁旁路).
     *
     * @param orderId the owning order id
     * @param file    the multipart part (the endpoint's {@code file} field)
     * @return the created pool item (id/url/mime/fileName)
     */
    CaptureFileItem upload(Integer orderId, MultipartFile file);

    /**
     * UPLOAD (idempotent): same storage contract as {@link #upload(Integer, MultipartFile)};
     * {@code uploadId} identifies one client Blob so a response-lost retry returns the
     * original pool row instead of creating a duplicate. The key is scoped per order.
     *
     * @param orderId  the owning order id
     * @param uploadId the client retry key (optional; blank/short uploads retain old behavior)
     * @param file     the multipart part (the endpoint's {@code file} field)
     * @return the created or existing pool item
     */
    CaptureFileItem upload(Integer orderId, String uploadId, MultipartFile file);

    /**
     * LIST: the order's staging pool in creation order (id ascending). Lock-free, any
     * status.
     *
     * @param orderId the owning order id
     * @return the pool items (creation order)
     */
    List<CaptureFileItem> listByOrder(Integer orderId);

    /**
     * DELETE: removes the staged file row (hard) and - design decision 5 - CASCADES:
     * every pasted image sourced from the file is removed too, and each affected
     * report's surviving images renumber 1..N without gaps, all in one transaction.
     * Lock-free (免锁旁路): the cascade runs whatever the report lock or the order
     * token says; the staged file must exist (A0400 otherwise).
     *
     * @param captureFileId the pool row id to delete
     */
    void delete(Integer captureFileId);
}
