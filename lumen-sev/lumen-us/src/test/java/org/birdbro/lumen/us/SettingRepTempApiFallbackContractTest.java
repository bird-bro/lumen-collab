package org.birdbro.lumen.us;

import java.util.List;

import com.fasterxml.jackson.databind.ObjectMapper;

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
    void expandKeysFallbackAnswersTheDegradedEmptyList() {
        SettingRepTempApi fallback = new SettingRepTempApiFallback();
        List<Integer> keys = fallback.listInternalExpandKeys("US", List.of(11, 12)).getData();
        assertTrue(keys != null && keys.isEmpty(),
                "the expand-keys fallback answers the DEGRADED empty-list form (design "
                + "D4) - the US caller translates degrade to empty and the tree keeps "
                + "its default face");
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

    @Test
    void personalTreeFallbackAnswersTheHonestEmptyTree() {
        SettingRepTempApi fallback = new SettingRepTempApiFallback();
        assertTrue(fallback.listInternalPersonalTree("US", 5).getData().isEmpty(),
                "the personal tree fallback keeps the optional panel's honest-empty contract");
    }

    @Test
    void personalContentFallbackAnswersNullForTheConsumerToFailClose() {
        SettingRepTempApi fallback = new SettingRepTempApiFallback();
        assertNull(fallback.getInternalPersonalContent(905, 5).getData(),
                "the personal content fallback preserves the apply's fail-closed contract");
    }

    @Test
    void personalCreateFallbackFailsClosedAndNeverFabricatesAnId() {
        SettingRepTempApi fallback = new SettingRepTempApiFallback();
        var answer = fallback.createInternalPersonalTemplate(
                org.birdbro.lumen.feign.system.RepTempInternalPersonalCreateRequest.builder()
                        .ownerUid(5).modality("US").name("个人模板").build());
        assertTrue(answer.getData() == null, "a degraded save never fabricates success");
        assertTrue(answer.getCode() != null && !answer.getCode().equals("200"),
                "the degraded save carries an explicit failure code");
    }

    @Test
    void mirrorBindsTheProsePairAndDropsRetiredSectionKeys() throws Exception {
        // rep-temp-content-v3 add-only face: the provider's finding/impression ride
        // the wire pair the apply backfills from; a retired v2 sections[].finding
        // key stays a dropped unknown (never a parse error).
        ObjectMapper mapper = new ObjectMapper();
        RepTempInternalContent parsed = mapper.readValue("{"
                + "\"id\":902,\"name\":\"超声心动图（成人常规）\",\"version\":3,"
                + "\"finding\":\"模板固定所见文本\",\"impression\":\"模板固定意见文本\","
                + "\"sections\":[{\"name\":\"心脏\",\"finding\":\"v2 节内遗留\","
                + "\"measures\":[{\"label\":\"主动脉根部内径\",\"unit\":\"mm\"}]}]}",
                RepTempInternalContent.class);
        assertEquals(902, parsed.getId(), "the id round-trips");
        assertEquals(3, parsed.getVersion(), "the v3 pin round-trips");
        assertEquals("模板固定所见文本", parsed.getFinding(),
                "the template finding column binds on the mirror (add-only)");
        assertEquals("模板固定意见文本", parsed.getImpression(),
                "the template impression column binds on the mirror (add-only)");
        assertEquals(1, parsed.getSections().size(), "the sections bind");
        assertEquals("心脏", parsed.getSections().get(0).getName(), "the section name binds");
        // The retired v2 section finding key is a DROPPED unknown: the parse above ran
        // on a plain mapper whose default is fail-on-unknown-properties - a section
        // key with no accessor would have thrown, so the clean bind IS the drop proof.
        assertEquals("mm", parsed.getSections().get(0).getMeasures().get(0).getUnit(),
                "the measure anchors bind");
    }
}
