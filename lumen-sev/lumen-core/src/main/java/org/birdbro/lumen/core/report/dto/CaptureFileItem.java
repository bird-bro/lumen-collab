package org.birdbro.lumen.core.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One capture staging-pool row on the instance view (us-report-workflow-sev batch 2,
 * task 2.6; the pool WRITES are batch 3): the fields the floating window's pool list
 * renders today.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CaptureFileItem {

    /** The pool row id (the delete anchor). */
    private Integer id;

    /** The fetch url of the staged frame/upload. */
    private String url;

    /** The mime type (image/png, image/jpeg, or video/webm). */
    private String mime;

    /** The original display name. */
    private String fileName;

    /** The client retry key; null for an upload that did not opt into idempotency. */
    private String uploadId;
}
