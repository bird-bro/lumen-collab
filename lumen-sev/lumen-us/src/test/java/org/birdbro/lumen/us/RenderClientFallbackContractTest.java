package org.birdbro.lumen.us;

import org.birdbro.lumen.feign.render.RenderClient;
import org.birdbro.lumen.feign.render.RenderClientFallback;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * The {@link RenderClient} fallback contract proof (report-print-template batch 3,
 * design D2; the {@code SettingRepTempApiFallbackContractTest} precedent): the
 * sidecar fallback answers NULL = ARCHIVE-UNAVAILABLE - the production degrade point.
 * The print already succeeded (log row + status transition committed); the archive
 * pipeline records the failure state on the log row and a later print regenerates.
 * Plain unit test - the fallback is a pure {@code @Component}, no Spring context.
 *
 * @author birdbro
 */
class RenderClientFallbackContractTest {

    @Test
    void renderFallbackAnswersNullForTheArchiveToDegrade() {
        RenderClient fallback = new RenderClientFallback();
        assertNull(fallback.render("<html>self-contained document</html>"),
                "the sidecar fallback answers null = ARCHIVE-UNAVAILABLE - a fabricated "
                        + "PDF would archive bytes nobody rendered; the log row records "
                        + "the failure state instead");
    }
}
