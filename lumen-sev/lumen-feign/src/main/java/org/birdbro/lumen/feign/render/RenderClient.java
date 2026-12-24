package org.birdbro.lumen.feign.render;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * The renderer-sidecar Feign contract (report-print-template design D2): the backend
 * assembles the FULLY self-contained HTML document (template config + report data +
 * images embedded as data URIs - no runtime fetches, no auth) and POSTs it; the
 * sidecar answers the PDF bytes. Direct URL, driven by the {@code pdf.render.url}
 * config (the compose entry; the committed default points at the not-yet-running
 * sidecar). NOT a lumen service - no envelope, no internal key: the sidecar is a
 * local render worker (bounded by its own timeout).
 *
 * <p>Degradation semantics (design D2): the Sentinel fallback answers {@code null}
 * = ARCHIVE-UNAVAILABLE - the print already succeeded, the log row records the
 * failure state, and a later print regenerates. Never a print refusal.</p>
 *
 * @author birdbro
 */
@FeignClient(name = "lumen-render-sidecar", url = "${pdf.render.url:}",
        fallback = RenderClientFallback.class)
public interface RenderClient {

    /**
     * Renders one self-contained HTML document to PDF bytes.
     *
     * @param html the complete HTML document (the injected {@code window.__PRINT_DATA__}
     *             payload rides inside)
     * @return the PDF bytes, or {@code null} when the sidecar is unreachable (the
     *         archive-degrade signal)
     */
    @PostMapping(value = "/render", consumes = MediaType.TEXT_HTML_VALUE,
            produces = MediaType.APPLICATION_PDF_VALUE)
    byte[] render(@RequestBody String html);
}
