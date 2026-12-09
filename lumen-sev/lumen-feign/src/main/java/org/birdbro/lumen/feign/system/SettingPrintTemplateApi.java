package org.birdbro.lumen.feign.system;

import org.birdbro.common.core.R;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The print-template INTERNAL Feign contract (report-print-template batch 3): the
 * print pipeline's aggregation reads - the RESOLVED template (repTempId → writing
 * template → directory → bound print template; free-written null → the default) and
 * the single-source RENDERER ASSET (design D1: the self-contained HTML shell the PDF
 * assembly injects {@code window.__PRINT_DATA__} into). The provider is lumen-system's
 * internal family {@code /api/v1/setting/print-templates/internal/**} - X-Internal-Key
 * guarded (the rep-temps internal family precedent; the console print-template
 * endpoints stay JWT + setting:printTemp:* gated and are NOT this contract). The
 * client REUSES the existing {@code lumen.feign.system.url} target key and the
 * consumer's context-wide {@code X-Internal-Key} request interceptor.
 *
 * <p>Degradation semantics: BOTH reads answer null data on outage - the print VIEW
 * still serves the report data (config null, the renderer reads defensively) and the
 * PDF archive records the failure state on the print log (never a print refusal - the
 * sidecar/template service are runtime-optional by design).</p>
 *
 * @author birdbro
 */
@FeignClient(name = "lumen-system-print-templates", url = "${lumen.feign.system.url:}",
        fallback = SettingPrintTemplateApiFallback.class)
public interface SettingPrintTemplateApi {

    /**
     * Resolves the print template for a report recorded against the given writing
     * template (the batch-1 chain verbatim). {@code repTempId} may be null
     * (free-written) - the chain falls to THE default template.
     *
     * @param repTempId the report's recorded writing-template id (nullable)
     * @return the envelope carrying the resolved template (with the full config map),
     *         or {@code data = null} when even the default is absent / the provider
     *         degraded
     */
    @GetMapping("/api/v1/setting/print-templates/internal/resolve")
    R<PrintTemplateResolved> resolveInternal(
            @RequestParam(value = "repTempId", required = false) Integer repTempId);

    /**
     * Serves the self-contained renderer asset (HTML shell + layout script + CSS
     * inlined - design D1 single source) as the {@code data} string.
     *
     * @return the envelope carrying the full HTML document, or {@code data = null} on
     *         outage (the archive fail-closes on the omission)
     */
    @GetMapping("/api/v1/setting/print-templates/internal/renderer")
    R<String> getRendererShell();
}
