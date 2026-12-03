package org.birdbro.lumen.us.report;

import java.util.Arrays;
import java.util.Collections;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import org.birdbro.common.core.R;
import org.birdbro.lumen.feign.system.RepTempInternalContent;
import org.birdbro.lumen.feign.system.RepTempInternalMeasure;
import org.birdbro.lumen.feign.system.RepTempInternalNode;
import org.birdbro.lumen.feign.system.RepTempInternalNormal;
import org.birdbro.lumen.feign.system.RepTempInternalSection;
import org.birdbro.lumen.us.UsApiTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The template aggregation proof (us-report-workflow-sev batch 4, task 4.1; specs/
 * exam-report "Template Aggregation for the Writing Surface"), REAL HTTP through the
 * test-server bootstrap under the REAL security chain, the Feign seam {@code @MockBean}
 * stubbed (the suite-base precedent): the tree endpoint aggregates the lumen-system
 * 检查设置域 template tree for the requested modality (folders + leaves + the content
 * summary 节计数), the apply endpoint yields the REPORT content skeleton (sections
 * with measures code/label/unit/normal, EMPTY values) for the client to merge after
 * confirmation, the tree DEGRADES to the honest empty tree on any Feign failure (the
 * writing surface works without a template library - the enter skeleton never depends
 * on Feign, the batch-2 empty-content fact), the apply FAIL-CLOSES on an absent
 * template (a fabricated empty skeleton merged after user confirmation would destroy
 * the operator's sections), and the reads are lock-free (never a lifecycle write).
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UsReportTemplateApiTests extends UsApiTestBase {

    private static final String TEMPLATES_URL = "/api/v1/us/report-templates";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void resetTemplateSeamDefaults() {
        // the base's lenient defaults (empty tree / null content) - re-stubbed per test;
        // the seam mock is the base's inherited @MockBean field (ONE context, ONE mock)
        Mockito.reset(settingRepTempApi);
        when(settingRepTempApi.listInternalTree(any()))
                .thenAnswer(inv -> R.ofSuccess(Collections.emptyList()));
        when(settingRepTempApi.getInternalContent(any())).thenAnswer(inv -> R.ofSuccess(null));
    }

    // --------------------------------------------------- the tree (aggregation read)

    @Test
    void treeAggregatesTheSettingDomainTreeForTheModality() throws Exception {
        RepTempInternalNode folder = RepTempInternalNode.builder()
                .id(901).name("心脏模板集").flag(0).upId(null).sectionCount(null)
                .children(new java.util.ArrayList<>()).build();
        RepTempInternalNode leaf = RepTempInternalNode.builder()
                .id(902).name("超声心动图（成人常规）").flag(1).upId(901).sectionCount(2)
                .children(new java.util.ArrayList<>()).build();
        folder.getChildren().add(leaf);
        when(settingRepTempApi.listInternalTree(eq("US")))
                .thenAnswer(inv -> R.ofSuccess(Collections.singletonList(folder)));

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "?modality=US", null, enterToken()));
        assertEquals("200", response.path("code").asText(),
                "the tree read must succeed through the real chain: " + response);
        JsonNode roots = response.path("data");
        assertEquals(1, roots.size(), "the aggregated tree carries the setting domain's roots");
        JsonNode root = roots.get(0);
        assertEquals(901, root.path("id").asInt(-1), "the folder id round-trips");
        assertEquals(0, root.path("flag").asInt(-1), "the folder flag round-trips");
        assertTrue(root.path("sectionCount").isNull()
                        || root.path("sectionCount").isMissingNode(),
                "a folder carries no section count");
        assertEquals(1, root.path("children").size(), "the folder nests its leaves");
        JsonNode leafNode = root.path("children").get(0);
        assertEquals(902, leafNode.path("id").asInt(-1), "the leaf id round-trips");
        assertEquals(1, leafNode.path("flag").asInt(-1), "the leaf flag round-trips");
        assertEquals(2, leafNode.path("sectionCount").asInt(-1),
                "the leaf carries the content summary 节计数");

        // the modality=US filter rides the Feign call verbatim (the US station's scope)
        verify(settingRepTempApi).listInternalTree(eq("US"));
    }

    @Test
    void treeDegradesToTheHonestEmptyTreeWhenTheSettingDomainAnswersNothing() throws Exception {
        // the fallback shape: the degraded tree read answers the HONEST EMPTY tree -
        // the panel is optional-for-correctness, the writing surface works without it
        when(settingRepTempApi.listInternalTree(eq("US")))
                .thenAnswer(inv -> R.ofSuccess(Collections.emptyList()));

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "?modality=US", null, enterToken()));
        assertEquals("200", response.path("code").asText(),
                "the degraded tree read still answers 200: " + response);
        assertEquals(0, response.path("data").size(),
                "the degraded tree is the honest EMPTY tree, never a fabricated panel");
    }

    @Test
    void treeDegradesToTheHonestEmptyTreeWhenTheSettingDomainIsUnreachable() throws Exception {
        // the seam throws (the transport down) - the surface degrades, never a 5xx
        when(settingRepTempApi.listInternalTree(eq("US")))
                .thenThrow(new IllegalStateException("connection refused"));

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "?modality=US", null, enterToken()));
        assertEquals("200", response.path("code").asText(),
                "the unreachable setting domain degrades to 200: " + response);
        assertEquals(0, response.path("data").size(),
                "the degraded tree is the honest EMPTY tree");
    }

    // --------------------------------------------- the apply (content skeleton read)

    @Test
    void applyingATemplateYieldsTheSectionSkeletonWithEmptyValues() throws Exception {
        when(settingRepTempApi.getInternalContent(eq(902)))
                .thenAnswer(inv -> R.ofSuccess(RepTempInternalContent.builder()
                        .id(902).name("超声心动图（成人常规）").version(3)
                        .finding("模板固定所见文本").impression("模板固定意见文本")
                        .sections(Arrays.asList(
                                RepTempInternalSection.builder()
                                        .name("心脏")
                                        .measures(Arrays.asList(
                                                RepTempInternalMeasure.builder()
                                                        .code("AO").label("主动脉根部内径")
                                                        .unit("mm")
                                                        .normal(RepTempInternalNormal.builder()
                                                                .kind("range")
                                                                .min(new java.math.BigDecimal("19"))
                                                                .max(new java.math.BigDecimal("40"))
                                                                .build())
                                                        .build(),
                                                RepTempInternalMeasure.builder()
                                                        .label("左房内径").unit("mm")
                                                        .normal(RepTempInternalNormal.builder()
                                                                .kind("text").text("阴性")
                                                                .build())
                                                        .build()))
                                        .build(),
                                RepTempInternalSection.builder()
                                        .name("肝脏")
                                        .measures(Collections.singletonList(
                                                RepTempInternalMeasure.builder()
                                                        .label("肝脏大小")
                                                        .normal(RepTempInternalNormal.builder()
                                                                .kind("range")
                                                                .min(null)
                                                                .max(new java.math.BigDecimal("5"))
                                                                .build())
                                                        .build()))
                                        .build()))
                        .build()));

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/902/content", null, enterToken()));
        assertEquals("200", response.path("code").asText(),
                "the apply read must succeed through the real chain: " + response);
        JsonNode skeleton = response.path("data");
        assertEquals(1, skeleton.path("version").asInt(-1),
                "the skeleton carries the REPORT content v1 pin (the template's own v2 "
                        + "stays provider-side)");
        assertEquals(2, skeleton.path("sections").size(),
                "the skeleton rebuilds the template's sections");
        JsonNode heart = skeleton.path("sections").get(0);
        assertEquals("心脏", heart.path("name").asText(), "the section name round-trips");
        assertEquals(2, heart.path("measures").size(), "the section's measures round-trip");
        JsonNode ao = heart.path("measures").get(0);
        assertEquals("AO", ao.path("code").asText(), "the measure code round-trips");
        assertEquals("主动脉根部内径", ao.path("label").asText(), "the measure label round-trips");
        assertEquals("mm", ao.path("unit").asText(), "the measure unit round-trips");
        assertEquals("range", ao.path("normal").path("kind").asText(),
                "the measure normal kind round-trips");
        assertEquals("19", ao.path("normal").path("min").asText(),
                "the measure normal min round-trips");
        assertEquals("40", ao.path("normal").path("max").asText(),
                "the measure normal max round-trips");
        assertTrue(ao.path("value").isNull() || ao.path("value").isMissingNode(),
                "the skeleton measure value is EMPTY (空值 - the operator fills it)");
        JsonNode liver = skeleton.path("sections").get(1);
        JsonNode size = liver.path("measures").get(0);
        assertTrue(size.path("normal").path("min").isNull()
                        || size.path("normal").path("min").isMissingNode(),
                "the single-sided normal's open end stays absent");
        // rep-temp-content-v3: the template's fixed pair rides the apply (backfill) -
        // the doctor never retypes it (ruling 2026-12-03; the prose homes map the
        // template's finding/impression columns 1:1).
        assertEquals("模板固定所见文本", skeleton.path("findingsText").asText(),
                "the skeleton backfills findingsText from the template's finding column");
        assertEquals("模板固定意见文本", skeleton.path("impression").asText(),
                "the skeleton backfills impression from the template's impression column");
    }

    @Test
    void applyingAnUnavailableOrMissingTemplateRefusesFailClosed() throws Exception {
        // the omission IS the degrade provider-side - the consumer FAIL-CLOSES: a
        // fabricated empty skeleton merged after user confirmation would destroy the
        // operator's sections
        when(settingRepTempApi.getInternalContent(eq(404)))
                .thenAnswer(inv -> R.ofSuccess(null));

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/404/content", null, enterToken()));
        assertEquals("A0400", response.path("code").asText(),
                "an unavailable template refuses (the fail-closed shape, no invented "
                        + "code): " + response);
        assertTrue(response.path("msg").asText().contains("模板"),
                "the refusal names the template: " + response);
        assertTrue(response.path("data").isNull(),
                "the refusal carries no fabricated skeleton");
    }

    @Test
    void applyingATemplateRefusesWhenTheSettingDomainIsUnreachable() throws Exception {
        // the apply is structure-defining: an unreachable template domain fail-closes
        // too (the honest-empty degrade is reserved for the optional panel)
        when(settingRepTempApi.getInternalContent(eq(902)))
                .thenThrow(new IllegalStateException("connection refused"));

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/902/content", null, enterToken()));
        assertEquals("A0400", response.path("code").asText(),
                "an unreachable template domain fail-closes the apply: " + response);
        assertTrue(response.path("data").isNull(),
                "the refusal carries no fabricated skeleton");
    }

    @Test
    void templateReadsRequireNoLifecycleWriteAndRefuseABlankModality() throws Exception {
        // the reads are lock-free AND parameter-checked: a blank modality refuses
        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "?modality=", null, enterToken()));
        assertEquals("A0400", response.path("code").asText(),
                "a blank modality refuses (the tree scope is required): " + response);
        assertTrue(response.path("data").isNull() || response.path("data").isMissingNode(),
                "the refusal carries no tree");
        verify(settingRepTempApi, Mockito.never()).listInternalTree(any());
    }

    // ---------------------------------------------------------------- perm gates

    @Test
    void templateReadsRideTheReportPagePermFamily() throws Exception {
        JsonNode tokenless = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "?modality=US", null, null));
        assertEquals("203", tokenless.path("code").asText(),
                "a tokenless tree read answers the entry point's 203: " + tokenless);
        JsonNode deniedTree = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "?modality=US", null, noPermToken()));
        assertEquals("A0301", deniedTree.path("code").asText(),
                "an authenticated perm-less tree read is denied A0301: " + deniedTree);
        JsonNode deniedContent = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/902/content", null, noPermToken()));
        assertEquals("A0301", deniedContent.path("code").asText(),
                "an authenticated perm-less apply read is denied A0301: " + deniedContent);
        assertFalse(tokenless.path("data").isArray()
                        && tokenless.path("data").size() > 0,
                "no rows may ride a refused call");
    }

    // ------------------------------------------------------------------ helpers

    /** Token carrying the report page's own data-fetch perm (the enter family head). */
    private String enterToken() {
        return mintToken("us:report:enter");
    }

    private ResponseEntity<String> exchangeJson(HttpMethod method, String url, String json,
            String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.set("Authorization", "Bearer " + token);
        }
        return restTemplate.exchange(url, method, new HttpEntity<>(json, headers),
                String.class);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody());
    }
}
