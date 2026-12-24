package org.birdbro.lumen.system.setting.service;

import org.birdbro.lumen.system.setting.entity.PrintTemplate;

/**
 * Print-template resolution (report-print-template batch 1 task 1.5; V65 re-anchor
 * + print-template-unbound-fallback - user rulings 2026-12-09): the chain is the
 * report's dict-1024 modality VALUE token (the {@code ExamItemRef.modality} shape,
 * e.g. US) → the modality's bound print template → the 通用 unbound template (the
 * live row carrying NO bindings, lowest id first - no explicit default flag).
 * Free-written reports, a null/blank token and UNBOUND modalities all fall back to
 * it. A multi-item order produces ONE report instance and one modality token, so
 * resolution never faces per-item ambiguity.
 *
 * <p>The seam the print pipeline consumes (batch 3's print view + print action
 * aggregate the config + report data around it).</p>
 *
 * @author birdbro
 */
public interface PrintTemplateResolveService {

    /**
     * Resolves the print template for a report of the given exam type.
     *
     * @param modality the report's dict-1024 modality VALUE token (nullable/blank
     *                 for free-written or token-less reports)
     * @return the resolved live template, or null when no binding matched and no
     *         unbound 通用 template exists (the caller degrades, never fabricates)
     */
    PrintTemplate resolve(String modality);
}
