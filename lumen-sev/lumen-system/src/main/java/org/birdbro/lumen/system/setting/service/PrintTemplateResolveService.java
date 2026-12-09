package org.birdbro.lumen.system.setting.service;

import org.birdbro.lumen.system.setting.entity.PrintTemplate;

/**
 * Print-template resolution (report-print-template batch 1 task 1.5 - spec delta
 * exam-setting "Print Template Resolution and Default Fallback"): the chain is
 * repTempId → writing template (rep_temp flag=1) → its directory (up_id) → the
 * type's bound print template. Free-written reports ({@code repTempId} null),
 * missing/dead chain rows and UNBOUND types all fall back to THE default template
 * ({@code is_default}, the seeded US template id 1). A multi-item order produces
 * ONE report instance with one repTempId, so resolution never faces per-item
 * ambiguity.
 *
 * <p>The seam the print pipeline consumes (batch 3's print view + print action
 * aggregate the config + report data around it).</p>
 *
 * @author birdbro
 */
public interface PrintTemplateResolveService {

    /**
     * Resolves the print template for a report recorded against the given writing
     * template.
     *
     * @param repTempId the report's recorded writing-template id (nullable)
     * @return the resolved live template, or null when even the default is absent
     *         (an operator deleted the seeded default - the caller degrades, never
     *         fabricates)
     */
    PrintTemplate resolve(Integer repTempId);
}
