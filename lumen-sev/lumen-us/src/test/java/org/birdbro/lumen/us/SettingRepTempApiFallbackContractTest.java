package org.birdbro.lumen.us;

import java.util.List;

import org.birdbro.lumen.feign.system.RepTempInternalContent;
import org.birdbro.lumen.feign.system.RepTempInternalNode;
import org.birdbro.lumen.feign.system.SettingRepTempApi;
import org.birdbro.lumen.feign.system.SettingRepTempApiFallback;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The {@link SettingRepTempApi} fallback contract proof (us-report-workflow-sev batch
 * 4, task 4.1; the {@code SystemRoomApiFallbackContractTest} SPLIT-semantics
 * precedent): the template TREE read degrades to the HONEST EMPTY tree (a template
 * panel is optional-for-correctness - the writing surface works without a template
 * library and the enter skeleton never depends on Feign, the batch-2 empty-content
 * fact; the degradation warning rides the fallback - the production degrade point),
 * while the template CONTENT read (the apply's structure source) answers null - the
 * consumer FAIL-CLOSES on it, because a fabricated empty skeleton merged after the
 * user's confirm dialog would destroy the operator's sections (the fail-closed shape
 * reserved for structure-defining reads). Plain unit test - the fallback is a pure
 * {@code @Component}, no Spring context needed.
 *
 * @author birdbro
 */
class SettingRepTempApiFallbackContractTest {

    @Test
    void treeFallbackAnswersTheHonestEmptyTree() {
        SettingRepTempApi fallback = new SettingRepTempApiFallback();
        List<RepTempInternalNode> tree = fallback.listInternalTree("US").getData();
        assertTrue(tree != null && tree.isEmpty(),
                "the tree fallback degrades to the honest EMPTY tree - the panel is "
                + "optional-for-correctness and the outage surfaces in the log");
    }

    @Test
    void treeFallbackAnswersEmptyRegardlessOfTheModality() {
        SettingRepTempApi fallback = new SettingRepTempApiFallback();
        assertEquals(0, fallback.listInternalTree(null).getData().size(),
                "the fallback never fabricates rows regardless of the argument");
    }

    @Test
    void contentFallbackAnswersNullForTheConsumerToFailClose() {
        SettingRepTempApi fallback = new SettingRepTempApiFallback();
        RepTempInternalContent content = fallback.getInternalContent(902).getData();
        assertNull(content,
                "the content fallback answers null - a fabricated skeleton merged "
                        + "after user confirmation would destroy the operator's "
                        + "sections; the consumer fail-closes on the omission");
    }
}
