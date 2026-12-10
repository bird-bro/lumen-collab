package org.birdbro.lumen.us;

import org.birdbro.lumen.feign.system.PrintTemplateResolved;
import org.birdbro.lumen.feign.system.SettingPrintTemplateApi;
import org.birdbro.lumen.feign.system.SettingPrintTemplateApiFallback;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The {@link SettingPrintTemplateApi} fallback contract proof (report-print-template
 * batch 3; the {@code SettingRepTempApiFallbackContractTest} precedent): BOTH reads
 * degrade to null data - never a fabricated config or shell. The print VIEW degrades
 * to config-less report data (the renderer reads defensively); the PDF archive
 * fail-closes on the omission and records the failure state on the print log (print
 * itself never refuses - the pipeline is runtime-optional, design D2). Plain unit
 * test - the fallback is a pure {@code @Component}, no Spring context needed.
 *
 * @author birdbro
 */
class SettingPrintTemplateApiFallbackContractTest {

    @Test
    void resolveFallbackAnswersNullForTheConsumerToDegrade() {
        SettingPrintTemplateApi fallback = new SettingPrintTemplateApiFallback();
        PrintTemplateResolved resolved = fallback.resolveInternal("CT").getData();
        assertNull(resolved,
                "the resolve fallback answers null - a fabricated template would print "
                        + "a layout nobody configured; the consumer degrades to the "
                        + "config-less face");
        assertNull(fallback.resolveInternal(null).getData(),
                "the fallback never fabricates rows regardless of the argument");
    }

    @Test
    void shellFallbackAnswersNullForTheArchiveToFailClose() {
        SettingPrintTemplateApi fallback = new SettingPrintTemplateApiFallback();
        String shell = fallback.getRendererShell().getData();
        assertTrue(shell == null || shell.isEmpty(),
                "the shell fallback answers null - a fabricated shell would archive a "
                        + "document nobody designed; the archive records the failure "
                        + "state instead");
    }
}
