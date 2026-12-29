package org.birdbro.lumen.endo.report;

import java.util.Arrays;
import java.util.Collections;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterAll;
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
import org.springframework.jdbc.core.JdbcTemplate;

import org.birdbro.common.core.R;
import org.birdbro.lumen.feign.system.RepTempInternalContent;
import org.birdbro.lumen.feign.system.RepTempInternalMeasure;
import org.birdbro.lumen.feign.system.RepTempInternalPersonalCreateRequest;
import org.birdbro.lumen.feign.system.RepTempInternalNode;
import org.birdbro.lumen.feign.system.RepTempInternalNormal;
import org.birdbro.lumen.feign.system.RepTempInternalSection;
import org.birdbro.lumen.endo.EndoApiTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The template aggregation proof (endo-report-workflow-sev batch 4, task 4.1; specs/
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
class EndoReportTemplateApiTests extends EndoApiTestBase {

    private static final String TEMPLATES_URL = "/api/v1/endo/report-templates";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void resetTemplateSeamDefaults() {
        // the base's lenient defaults (empty tree / null content) - re-stubbed per test;
        // the seam mock is the base's inherited @MockBean field (ONE context, ONE mock)
        Mockito.reset(settingRepTempApi);
        when(settingRepTempApi.listInternalTree(any()))
                .thenAnswer(inv -> R.ofSuccess(Collections.emptyList()));
        when(settingRepTempApi.getInternalContent(any())).thenAnswer(inv -> R.ofSuccess(null));
    }

    @BeforeEach
    void sweepTemplateFixturesBeforeTest() {
        EndoReportFixtures.sweep(jdbcTemplate);
    }

    @AfterAll
    void sweepTemplateFixturesAfterClass() {
        EndoReportFixtures.sweep(jdbcTemplate);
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
        when(settingRepTempApi.listInternalTree(eq("ENDO")))
                .thenAnswer(inv -> R.ofSuccess(Collections.singletonList(folder)));

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "?modality=ENDO", null, enterToken()));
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

        // the modality=ENDO filter rides the Feign call verbatim (the ENDO station's scope)
        verify(settingRepTempApi).listInternalTree(eq("ENDO"));
    }

    @Test
    void treeDegradesToTheHonestEmptyTreeWhenTheSettingDomainAnswersNothing() throws Exception {
        // the fallback shape: the degraded tree read answers the HONEST EMPTY tree -
        // the panel is optional-for-correctness, the writing surface works without it
        when(settingRepTempApi.listInternalTree(eq("ENDO")))
                .thenAnswer(inv -> R.ofSuccess(Collections.emptyList()));

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "?modality=ENDO", null, enterToken()));
        assertEquals("200", response.path("code").asText(),
                "the degraded tree read still answers 200: " + response);
        assertEquals(0, response.path("data").size(),
                "the degraded tree is the honest EMPTY tree, never a fabricated panel");
    }

    @Test
    void treeDegradesToTheHonestEmptyTreeWhenTheSettingDomainIsUnreachable() throws Exception {
        // the seam throws (the transport down) - the surface degrades, never a 5xx
        when(settingRepTempApi.listInternalTree(eq("ENDO")))
                .thenThrow(new IllegalStateException("connection refused"));

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "?modality=ENDO", null, enterToken()));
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
    void personalTemplateReadsRefuseABlankModalityWithoutCallingSetting() throws Exception {
        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/personal/tree?modality=", null, enterToken()));
        assertEquals("A0400", response.path("code").asText(),
                "a blank personal-tree modality refuses: " + response);
        verify(settingRepTempApi, Mockito.never()).listInternalPersonalTree(any(), any());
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

    // ------------------------------------------------------- personal scope reads

    @Test
    void personalTreeAggregatesOnlyTheOperatorOwnedSettingTree() throws Exception {
        RepTempInternalNode folder = RepTempInternalNode.builder()
                .id(903).name("我的常用").flag(0).upId(null).sectionCount(null)
                .children(new java.util.ArrayList<>()).build();
        RepTempInternalNode leaf = RepTempInternalNode.builder()
                .id(904).name("我的腹部常规").flag(1).upId(903).sectionCount(1)
                .children(new java.util.ArrayList<>()).build();
        folder.getChildren().add(leaf);
        when(settingRepTempApi.listInternalPersonalTree(eq("ENDO"), eq(runUserId().intValue())))
                .thenAnswer(inv -> R.ofSuccess(Collections.singletonList(folder)));

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/personal/tree?modality=ENDO", null, enterToken()));
        assertEquals("200", response.path("code").asText(),
                "the personal tree read must succeed: " + response);
        JsonNode root = response.path("data").get(0);
        assertEquals(903, root.path("id").asInt(-1), "the folder id round-trips");
        assertEquals(904, root.path("children").get(0).path("id").asInt(-1),
                "the leaf id round-trips");
        assertEquals(1, root.path("children").get(0).path("sectionCount").asInt(-1),
                "the section count round-trips");
        verify(settingRepTempApi).listInternalPersonalTree(eq("ENDO"), eq(runUserId().intValue()));
    }

    @Test
    void personalTreeDegradesToTheHonestEmptyTreeWhenSettingIsUnavailable() throws Exception {
        when(settingRepTempApi.listInternalPersonalTree(any(), any()))
                .thenThrow(new IllegalStateException("setting domain down"));
        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/personal/tree?modality=ENDO", null, enterToken()));
        assertEquals("200", response.path("code").asText(),
                "a display-optional personal tree degrades rather than refusing: " + response);
        assertTrue(response.path("data").isArray() && response.path("data").size() == 0,
                "the degraded personal tree carries no fabricated rows");
    }

    @Test
    void personalApplyMapsStructuredAndProseRowsIntoTheReportSkeleton() throws Exception {
        when(settingRepTempApi.getInternalPersonalContent(eq(905), eq(runUserId().intValue())))
                .thenAnswer(inv -> R.ofSuccess(RepTempInternalContent.builder()
                        .id(905).name("我的结构化模板").version(3)
                        .sections(Collections.singletonList(RepTempInternalSection.builder()
                                .name("肝脏")
                                .measures(Collections.singletonList(RepTempInternalMeasure.builder()
                                        .label("肝脏大小").unit("mm")
                                        .normal(RepTempInternalNormal.builder()
                                                .kind("range").min(null).max(new java.math.BigDecimal("5")).build())
                                        .build()))
                                .build()))
                        .finding("个人模板所见")
                        .impression("个人模板意见")
                        .build()));
        JsonNode structured = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/personal/905/content", null, enterToken()));
        assertEquals("200", structured.path("code").asText(),
                "the structured personal apply must succeed: " + structured);
        assertEquals(1, structured.path("data").path("sections").size(),
                "the personal section skeleton rides the report content");
        assertTrue(structured.path("data").path("sections").get(0).path("measures")
                        .get(0).path("value").isNull()
                        || structured.path("data").path("sections").get(0).path("measures")
                                .get(0).path("value").isMissingNode(),
                "the personal template never carries an operator value");
        assertEquals("个人模板所见", structured.path("data").path("findingsText").asText(),
                "the personal prose pair backfills the findings textarea");

        when(settingRepTempApi.getInternalPersonalContent(eq(906), eq(runUserId().intValue())))
                .thenAnswer(inv -> R.ofSuccess(RepTempInternalContent.builder()
                        .id(906).name("我的散文模板").version(3)
                        .sections(null)
                        .finding("个人散文所见")
                        .impression("个人散文意见")
                        .build()));
        JsonNode prose = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/personal/906/content", null, enterToken()));
        assertEquals("200", prose.path("code").asText(),
                "the prose personal apply must succeed: " + prose);
        assertTrue(prose.path("data").path("sections").isArray()
                        && prose.path("data").path("sections").size() == 0,
                "a prose personal template answers the empty report skeleton");
        assertEquals("个人散文所见", prose.path("data").path("findingsText").asText(),
                "the prose pair still backfills the report");
    }

    @Test
    void personalApplyFailsClosedOnAMissingOrForeignTemplate() throws Exception {
        when(settingRepTempApi.getInternalPersonalContent(any(), any()))
                .thenAnswer(inv -> R.ofSuccess(null));
        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/personal/404/content", null, enterToken()));
        assertEquals("A0400", response.path("code").asText(),
                "a missing/foreign personal template fail-closes: " + response);
        assertTrue(response.path("data").isNull() || response.path("data").isMissingNode(),
                "the refusal carries no fabricated skeleton");
    }

    // ---------------------------------------------------------------- personal save

    @Test
    void personalSaveDerivesTheOwnerAndCreatesAStructuredTemplate() throws Exception {
        when(settingRepTempApi.createInternalPersonalTemplate(any()))
                .thenAnswer(inv -> R.ofSuccess(123));
        String sections = "[{"
                + "\"name\":\"肝脏\",\"measures\":[{"
                + "\"label\":\"肝脏大小\",\"unit\":\"mm\","
                + "\"normal\":{\"kind\":\"range\",\"min\":null,\"max\":5}"
                + "}]}]";
        String body = "{\"modality\":\"ENDO\",\"name\":\"我的腹部常规\","
                + "\"upId\":903,\"finding\":\"当前所见\",\"impression\":\"当前意见\","
                + "\"sections\":" + sections + "}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST,
                TEMPLATES_URL + "/personal", body, draftToken()));
        assertEquals("200", response.path("code").asText(),
                "the personal save must succeed: " + response);
        assertEquals(123, response.path("data").asInt(-1), "the new id rides the response");
        org.mockito.ArgumentCaptor<RepTempInternalPersonalCreateRequest> captor =
                org.mockito.ArgumentCaptor.forClass(RepTempInternalPersonalCreateRequest.class);
        verify(settingRepTempApi).createInternalPersonalTemplate(captor.capture());
        RepTempInternalPersonalCreateRequest sent = captor.getValue();
        assertEquals(runUserId().intValue(), sent.getOwnerUid(),
                "the owner comes from the JWT, never the request");
        assertEquals("ENDO", sent.getModality(), "the report surface's modality rides the save");
        assertEquals("我的腹部常规", sent.getName(), "the template name rides the save");
        assertEquals(Integer.valueOf(903), sent.getUpId(), "the selected folder rides the save");
        assertEquals("当前所见", sent.getFinding(), "the current findings ride the save");
        assertEquals("当前意见", sent.getImpression(), "the current impression rides the save");
        assertEquals(1, sent.getSections().size(), "the section skeleton rides the save");
    }

    @Test
    void personalSaveSupportsAProseTemplateAndFailsClosedOnSettingRefusal() throws Exception {
        when(settingRepTempApi.createInternalPersonalTemplate(any()))
                .thenAnswer(inv -> R.ofSuccess(124));
        String body = "{\"modality\":\"ENDO\",\"name\":\"我的散文模板\","
                + "\"finding\":\"当前所见\",\"impression\":\"当前意见\"}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST,
                TEMPLATES_URL + "/personal", body, draftToken()));
        assertEquals("200", response.path("code").asText(),
                "the prose personal save must succeed: " + response);
        assertEquals(124, response.path("data").asInt(-1), "the new id rides the response");

        Mockito.reset(settingRepTempApi);
        when(settingRepTempApi.createInternalPersonalTemplate(any()))
                .thenAnswer(inv -> org.birdbro.common.core.R.ofFail("A0400", "上级目录不存在或不可用"));
        JsonNode refusal = parse(exchangeJson(HttpMethod.POST,
                TEMPLATES_URL + "/personal", body, draftToken()));
        assertEquals("A0400", refusal.path("code").asText(),
                "the setting-domain refusal surfaces verbatim: " + refusal);
        assertTrue(refusal.path("data").isNull() || refusal.path("data").isMissingNode(),
                "a failed save carries no template id");
    }

    // ---------------------------------------------------------------- perm gates

    @Test
    void personalSaveRidesTheReportDraftPermFamily() throws Exception {
        String body = "{\"modality\":\"ENDO\",\"name\":\"我的模板\","
                + "\"finding\":\"x\",\"impression\":\"y\"}";
        JsonNode tokenless = parse(exchangeJson(HttpMethod.POST,
                TEMPLATES_URL + "/personal", body, null));
        assertEquals("203", tokenless.path("code").asText(),
                "a tokenless personal save answers the entry point's 203: " + tokenless);
        JsonNode denied = parse(exchangeJson(HttpMethod.POST,
                TEMPLATES_URL + "/personal", body, noPermToken()));
        assertEquals("A0301", denied.path("code").asText(),
                "an authenticated perm-less personal save is denied A0301: " + denied);
        verify(settingRepTempApi, Mockito.never()).createInternalPersonalTemplate(any());
    }

    @Test
    void templateReadsRideTheReportPagePermFamily() throws Exception {
        JsonNode tokenless = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "?modality=ENDO", null, null));
        assertEquals("203", tokenless.path("code").asText(),
                "a tokenless tree read answers the entry point's 203: " + tokenless);
        JsonNode deniedTree = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "?modality=ENDO", null, noPermToken()));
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

    // ------------------------------------------------------- expand keys (us-template-body-expand-sev)

    @Test
    void expandKeysReturnTheInternalKeysForTheOrderItems() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        when(settingRepTempApi.listInternalExpandKeys(eq("ENDO"),
                eq(Collections.singletonList(1024))))
                .thenAnswer(inv -> R.ofSuccess(Arrays.asList(901, 903)));

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/expand-keys?orderId=" + orderId + "&modality=ENDO",
                null, enterToken()));
        assertEquals("200", response.path("code").asText(),
                "the expand-keys read must succeed through the real chain: " + response);
        assertTrue(response.path("data").isArray() && response.path("data").size() == 2,
                "the keys ride the internal read verbatim: " + response);
        assertEquals(901, response.path("data").get(0).asInt(-1), "the first key round-trips");
        assertEquals(903, response.path("data").get(1).asInt(-1), "the second key round-trips");
        // the order's collapsed item ids + the modality ride the Feign call verbatim
        verify(settingRepTempApi).listInternalExpandKeys(eq("ENDO"),
                eq(Collections.singletonList(1024)));
    }

    @Test
    void expandKeysAnswerEmptyForAnUnknownOrderWithoutCallingSetting() throws Exception {
        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/expand-keys?orderId=987654321&modality=ENDO",
                null, enterToken()));
        assertEquals("200", response.path("code").asText(),
                "an unknown order degrades to 200, never an error: " + response);
        assertTrue(response.path("data").isArray() && response.path("data").size() == 0,
                "the unknown order answers the EMPTY list (the page keeps its default "
                        + "expansion)");
        verify(settingRepTempApi, Mockito.never()).listInternalExpandKeys(any(), any());
    }

    @Test
    void expandKeysAnswerEmptyWithoutCallingSettingWhenTheOrderCarriesNoItemIds()
            throws Exception {
        int emptyArrayOrder = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null,
                stamp());
        jdbcTemplate.update("UPDATE exam_order SET exam_items = ?::jsonb WHERE id = ?",
                "[]", emptyArrayOrder);
        JsonNode emptyArray = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/expand-keys?orderId=" + emptyArrayOrder + "&modality=ENDO",
                null, enterToken()));
        assertEquals("200", emptyArray.path("code").asText(),
                "an item-less order degrades to 200: " + emptyArray);
        assertTrue(emptyArray.path("data").isArray() && emptyArray.path("data").size() == 0,
                "the empty exam_items answer the EMPTY list");
        verify(settingRepTempApi, Mockito.never()).listInternalExpandKeys(any(), any());

        // the all-refs-null variant: the collapsed item-id set is empty too - no Feign
        // call either (there is nothing to resolve)
        int nullRefsOrder = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null,
                stamp());
        jdbcTemplate.update("UPDATE exam_order SET exam_items = ?::jsonb WHERE id = ?",
                "[{\"itemName\":\"快照项目\"}]", nullRefsOrder);
        JsonNode nullRefs = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/expand-keys?orderId=" + nullRefsOrder + "&modality=ENDO",
                null, enterToken()));
        assertEquals("200", nullRefs.path("code").asText(),
                "an order without item ids degrades to 200: " + nullRefs);
        assertTrue(nullRefs.path("data").isArray() && nullRefs.path("data").size() == 0,
                "refs without item ids carry no anchors - the EMPTY list");
        verify(settingRepTempApi, Mockito.never()).listInternalExpandKeys(any(), any());
    }

    @Test
    void expandKeysDegradeToEmptyWhenTheSettingDomainIsDegradedOrUnreachable() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        // the Sentinel-routed degrade: the fallback's 200 + empty envelope
        when(settingRepTempApi.listInternalExpandKeys(any(), any()))
                .thenAnswer(inv -> R.ofSuccess(Collections.emptyList()));
        JsonNode fallback = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/expand-keys?orderId=" + orderId + "&modality=ENDO",
                null, enterToken()));
        assertEquals("200", fallback.path("code").asText(),
                "the degraded internal read still answers 200: " + fallback);
        assertTrue(fallback.path("data").isArray() && fallback.path("data").size() == 0,
                "the degraded read answers the EMPTY list, never a fabricated panel");

        // the failed-envelope route (a refused/degraded R) - the same empty answer
        Mockito.reset(settingRepTempApi);
        when(settingRepTempApi.listInternalExpandKeys(any(), any()))
                .thenAnswer(inv -> R.ofFail("A0500", "设置域拒绝"));
        JsonNode refused = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/expand-keys?orderId=" + orderId + "&modality=ENDO",
                null, enterToken()));
        assertEquals("200", refused.path("code").asText(),
                "a failed internal envelope degrades to 200 too: " + refused);
        assertTrue(refused.path("data").isArray() && refused.path("data").size() == 0,
                "a failed internal envelope answers the EMPTY list");

        // the transport-throw route - the surface degrades, never a 5xx
        Mockito.reset(settingRepTempApi);
        when(settingRepTempApi.listInternalExpandKeys(any(), any()))
                .thenThrow(new IllegalStateException("connection refused"));
        JsonNode thrown = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/expand-keys?orderId=" + orderId + "&modality=ENDO",
                null, enterToken()));
        assertEquals("200", thrown.path("code").asText(),
                "the unreachable setting domain degrades to 200: " + thrown);
        assertTrue(thrown.path("data").isArray() && thrown.path("data").size() == 0,
                "the unreachable setting domain answers the EMPTY list");
    }

    @Test
    void expandKeysCollapseDuplicateAndNullItemIdsForTheFeignCall() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        jdbcTemplate.update("UPDATE exam_order SET exam_items = ?::jsonb WHERE id = ?",
                "[{\"itemName\":\"快照项目\"},"
                        + "{\"itemId\":55,\"itemName\":\"膀胱\"},"
                        + "{\"itemId\":55,\"itemName\":\"膀胱重复\"},"
                        + "{\"itemId\":66,\"itemName\":\"子宫\"}]",
                orderId);
        when(settingRepTempApi.listInternalExpandKeys(any(), any()))
                .thenAnswer(inv -> R.ofSuccess(Collections.singletonList(901)));

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                TEMPLATES_URL + "/expand-keys?orderId=" + orderId + "&modality=ENDO",
                null, enterToken()));
        assertEquals("200", response.path("code").asText(),
                "the expand-keys read must succeed: " + response);
        verify(settingRepTempApi).listInternalExpandKeys(eq("ENDO"), Mockito.argThat(
                ids -> Arrays.asList(55, 66).equals(ids)));
    }

    // ------------------------------------------------------------------ helpers

    /** Wallclock fixture marker (the print suite's stamp shape - per-call uniqueness
     *  rides the fixture registry's seed sequence). */
    private long stamp() {
        return System.currentTimeMillis();
    }

    /** Token carrying the report page's own data-fetch perm (the enter family head). */
    private String enterToken() {
        return mintToken("endo:report:enter");
    }

    /** Token carrying the report-writing perm (the save-template action's gate). */
    private String draftToken() {
        return mintToken("endo:report:enter", "endo:report:draft");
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
