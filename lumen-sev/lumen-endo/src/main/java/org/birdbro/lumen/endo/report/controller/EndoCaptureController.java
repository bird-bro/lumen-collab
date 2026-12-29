package org.birdbro.lumen.endo.report.controller;

import java.util.List;

import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;

import org.birdbro.lumen.core.report.dto.CaptureFileItem;
import org.birdbro.lumen.core.report.service.CaptureService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * The capture staging pool HTTP surface (us-report-workflow-sev batch 3, task 3.1;
 * specs/exam-report "Capture Staging Pool", coordination contract
 * {@code /api/v1/endo/captures/**}): the upload (PNG/JPG frames and WebM recordings share
 * the ONE endpoint, user ruling #4 两段式; videos stay non-pasteable pool assets), the
 * per-order list and the single delete. The whole surface rides the 免锁旁路: NO lock
 * check anywhere - the pre-registration capture path works from the queue before any
 * enter, and the delete's image cascade runs whatever the report lock says (the
 * pool-delete service handles the cascade + hole-free renumber in one transaction).
 *
 * <p>Perms: every action sits behind {@code the host report-capture pin} (the V63 family's
 * 采图 node) via the framework security chain's method pins (the
 * {@code RegistrationController} precedent).</p>
 *
 * @author birdbro
 */
@Api(tags = "ENDO 采图临时池")
@RestController
@RequestMapping("/api/v1/endo/captures")
public class EndoCaptureController {

    private final CaptureService usCaptureService;

    public EndoCaptureController(CaptureService usCaptureService) {
        this.usCaptureService = usCaptureService;
    }

    /**
     * Uploads a capture frame/recording for the order (multipart {@code file} +
     * {@code orderId}): PNG/JPG/WebM only, the pool row persists, the returned
     * {@code url} serves anonymously via {@code /profile/**}.
     */
    @ApiOperation("采图上传（PNG/JPG/WebM；录像可带 uploadId 幂等重试；免锁旁路）")
    @PreAuthorize("hasAuthority('endo:report:capture')")
    @PostMapping
    public CaptureFileItem upload(@RequestParam("orderId") Integer orderId,
            @RequestParam(value = "uploadId", required = false) String uploadId,
            @RequestPart("file") MultipartFile file) {
        return usCaptureService.upload(orderId, uploadId, file);
    }

    /**
     * Lists the order's staging pool (creation order) - the floating window's pool
     * list and the report page's pasting panel read the same face.
     */
    @ApiOperation("采图列表（按检查单；免锁旁路，任何状态可读）")
    @PreAuthorize("hasAuthority('endo:report:capture')")
    @GetMapping
    public List<CaptureFileItem> list(@RequestParam("orderId") Integer orderId) {
        return usCaptureService.listByOrder(orderId);
    }

    /**
     * Deletes one staged file (免锁旁路): the pool row goes HARD and - design decision
     * 5 - any pasted image sourced from it cascades away with a hole-free renumber of
     * the affected report's surviving images, in one transaction.
     */
    @ApiOperation("删除采图（级联删已贴行并重排补洞；免锁旁路）")
    @PreAuthorize("hasAuthority('endo:report:capture')")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Integer id) {
        usCaptureService.delete(id);
    }
}
