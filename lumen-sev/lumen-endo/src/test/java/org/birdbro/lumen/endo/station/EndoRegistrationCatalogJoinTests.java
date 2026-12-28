package org.birdbro.lumen.endo;

import java.util.concurrent.atomic.AtomicInteger;

import com.fasterxml.jackson.databind.JsonNode;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import org.birdbro.lumen.feign.patient.PatientIdentityResponse;
import org.birdbro.lumen.feign.patient.PatientResolveOrRegisterRequest;
import org.birdbro.lumen.feign.patient.PatientResolveOrRegisterResult;
import org.birdbro.lumen.feign.system.ExamItemInternalSummary;
import org.birdbro.lumen.feign.system.SettingExamItemApi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The order page's 检查类型/检查部位 catalog-join proof (endo-order-type-body-projection
 * tasks 3.1-3.3, design D5-D7 - the {@code applyRegistrarNames} mirror): the rows'
 * {@code examItems} item ids resolve through ONE batched internal catalog call per page
 * and land on the view as the DISTINCT 「、」-joined display projections; every degraded
 * band (a dangling/deleted itemId, the honest empty fallback answer, a page with no item
 * refs) leaves both fields null and NEVER fails the page.
 *
 * <p>REAL HTTP through the test-server bootstrap under the REAL security chain (the
 * {@code EndoRegistrationApiTests} idiom). The catalog seam rides the base's ONE-context
 * {@code @MockBean} family (design D7 - the {@code SystemUserApi} stub shape; the base
 * defaults it to the HONEST EMPTY list) and scenario tests re-stub per case in their
 * own {@code @BeforeEach}. Fixtures hard-DELETE on the {@code endo3}/{@code ENDO3-} marker
 * families (user ruling 2026-11-07).</p>
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EndoRegistrationCatalogJoinTests extends EndoApiTestBase {

    private static final String ORDERS_URL = "/api/v1/endo/orders";

    /** The page's marker family (the snapshot-name sweep + filter key). */
    private static final String MARKER = "endo3目录";

    /** Per-create stub-identity sequence inside the suite's swept band. */
    private final AtomicInteger uidSeq = new AtomicInteger(0);

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void sweepAndDefaultTheSeam() {
        EndoRegistrationFixtures.sweep(jdbcTemplate);
        // the HONEST EMPTY default (the fallback shape) - an incidental page read
        // degrades to null projections, never a fabricated column
        when(settingExamItemApi.listInternalByIds(any()))
                .thenReturn(org.birdbro.common.core.R.ofSuccess(java.util.Collections.emptyList()));
    }

    @AfterAll
    void sweepAfterClass() {
        EndoRegistrationFixtures.sweep(jdbcTemplate);
    }

    @Test
    void pageRowsExposeExamTypeAndExamBodyAsPlainFields() throws Exception {
        // task 3.1: the view grows the two additive nullable projections and they ride
        // the page JSON as PLAIN fields (no serializer/wrapper change)
        long ts = stamp();
        int orderId = createOrderWithItems(MARKER + "投影" + ts,
                "[{\"itemId\":501,\"itemName\":\"目录项甲\",\"modality\":\"ENDO\"}]");
        when(settingExamItemApi.listInternalByIds(any()))
                .thenReturn(org.birdbro.common.core.R.ofSuccess(java.util.List.of(
                        ExamItemInternalSummary.builder().id(501).modality("ENDO")
                                .bodyName("肝胆").build())));

        JsonNode page = readPageByMarker(MARKER + "投影" + ts);
        JsonNode row = findRecordByOrderId(page, orderId);
        assertNotNull(row, "the created order rides the page: " + page);
        assertTrue(row.path("examType").isTextual(),
                "examType rides the row as a plain JSON string: " + row);
        assertEquals("ENDO", row.path("examType").asText(null), "the 检查类型 projection");
        assertEquals("肝胆", row.path("examBody").asText(null), "the 检查部位 projection");
    }

    @Test
    void multiItemRowsAggregateDistinctResolvedValuesInInputOrder() throws Exception {
        // ① DISTINCT + 「、」 + input-order-stable: a row's repeated modality token
        // never duplicates; a null bodyName (the dangling binding) never joins
        long ts = stamp();
        int rowA = createOrderWithItems(MARKER + ts + "聚合甲",
                "[{\"itemId\":501,\"itemName\":\"目录项甲\",\"modality\":\"ENDO\"},"
                        + "{\"itemId\":502,\"itemName\":\"目录项乙\",\"modality\":\"ENDO\"}]");
        int rowB = createOrderWithItems(MARKER + ts + "聚合乙",
                "[{\"itemId\":503,\"itemName\":\"目录项丙\",\"modality\":\"CT\"},"
                        + "{\"itemId\":504,\"itemName\":\"目录项丁\",\"modality\":\"MR\"},"
                        + "{\"itemId\":505,\"itemName\":\"目录项戊\",\"modality\":\"MR\"}]");
        when(settingExamItemApi.listInternalByIds(any()))
                .thenReturn(org.birdbro.common.core.R.ofSuccess(java.util.List.of(
                        ExamItemInternalSummary.builder().id(501).modality("ENDO")
                                .bodyName("肝胆").build(),
                        ExamItemInternalSummary.builder().id(502).modality("ENDO")
                                .bodyName("肾脏").build(),
                        ExamItemInternalSummary.builder().id(503).modality("CT")
                                .bodyName("胰腺").build(),
                        ExamItemInternalSummary.builder().id(504).modality("MR")
                                .bodyName(null).build(),
                        ExamItemInternalSummary.builder().id(505).modality("MR")
                                .bodyName("脾脏").build())));

        JsonNode page = readPageByMarker(MARKER + ts);
        JsonNode joinedA = findRecordByOrderId(page, rowA);
        assertNotNull(joinedA, "the multi-item row rides the page");
        assertEquals("ENDO", joinedA.path("examType").asText(null),
                "the same modality token never duplicates: one ENDO, not ENDO、ENDO");
        assertEquals("肝胆、肾脏", joinedA.path("examBody").asText(null),
                "the distinct body names join in the row's item order");
        JsonNode joinedB = findRecordByOrderId(page, rowB);
        assertNotNull(joinedB, "the dangling-body row rides the page");
        assertEquals("CT、MR", joinedB.path("examType").asText(null),
                "the modality tokens join in input order, deduped");
        assertEquals("胰腺、脾脏", joinedB.path("examBody").asText(null),
                "the null bodyName never joins (the dangling binding degrades)");
    }

    @Test
    void danglingItemIdsAndEmptyCatalogAnswerLeaveNullFieldsWithoutFailing() throws Exception {
        // ② dangling/deleted itemIds + the feign empty answer (the fallback shape) →
        // null fields; the page NEVER fails on an unresolvable item id
        long ts = stamp();
        int resolved = createOrderWithItems(MARKER + ts + "散落甲",
                "[{\"itemId\":601,\"itemName\":\"目录项己\",\"modality\":\"ENDO\"}]");
        int dangling = createOrderWithItems(MARKER + ts + "散落乙",
                "[{\"itemId\":99701,\"itemName\":\"已删项目\"}]");
        when(settingExamItemApi.listInternalByIds(any()))
                .thenReturn(org.birdbro.common.core.R.ofSuccess(java.util.List.of(
                        ExamItemInternalSummary.builder().id(601).modality("ENDO")
                                .bodyName("肝胆").build())));

        JsonNode partial = readPageByMarker(MARKER + ts);
        assertEquals("200", partial.path("code").asText(),
                "a dangling itemId never fails the page: " + partial);
        JsonNode resolvedRow = findRecordByOrderId(partial, resolved);
        assertNotNull(resolvedRow, "the resolvable row rides the page");
        assertEquals("ENDO", resolvedRow.path("examType").asText(null),
                "the resolvable row still joins");
        JsonNode danglingRow = findRecordByOrderId(partial, dangling);
        assertNotNull(danglingRow, "the dangling row still rides the page");
        assertNull(danglingRow.path("examType").asText(null),
                "a dangling itemId leaves examType null (the em dash)");
        assertNull(danglingRow.path("examBody").asText(null),
                "a dangling itemId leaves examBody null (the em dash)");

        // the HONEST EMPTY answer (the fallback / a deleted catalog): EVERY row's
        // projection degrades to null, the page still answers 200
        when(settingExamItemApi.listInternalByIds(any()))
                .thenReturn(org.birdbro.common.core.R.ofSuccess(java.util.Collections.emptyList()));
        JsonNode degraded = readPageByMarker(MARKER + ts);
        assertEquals("200", degraded.path("code").asText(),
                "the empty catalog answer never fails the page: " + degraded);
        JsonNode degradedResolved = findRecordByOrderId(degraded, resolved);
        assertNotNull(degradedResolved, "the degraded page still returns the resolved row");
        assertNull(degradedResolved.path("examType").asText(null),
                "the empty answer leaves the resolved row's examType null");
        assertNull(degradedResolved.path("examBody").asText(null),
                "the empty answer leaves the resolved row's examBody null");
        JsonNode degradedDangling = findRecordByOrderId(degraded, dangling);
        assertNotNull(degradedDangling, "the degraded page still returns the dangling row");
        assertNull(degradedDangling.path("examType").asText(null),
                "the empty answer leaves the dangling row's examType null");
    }

    @Test
    void pageResolvesOneBatchedCatalogCallWithTheDistinctItemIdSet() throws Exception {
        // ③ exactly ONE catalog call per page; duplicates across rows collapse into the
        // DISTINCT itemId set (502 rides BOTH rows yet is sent once)
        long ts = stamp();
        createOrderWithItems(MARKER + ts + "批量甲",
                "[{\"itemId\":501,\"itemName\":\"目录项甲\",\"modality\":\"ENDO\"},"
                        + "{\"itemId\":502,\"itemName\":\"目录项乙\",\"modality\":\"ENDO\"}]");
        createOrderWithItems(MARKER + ts + "批量乙",
                "[{\"itemId\":502,\"itemName\":\"目录项乙\",\"modality\":\"ENDO\"},"
                        + "{\"itemId\":503,\"itemName\":\"目录项丙\",\"modality\":\"CT\"}]");
        when(settingExamItemApi.listInternalByIds(any()))
                .thenReturn(org.birdbro.common.core.R.ofSuccess(java.util.Collections.emptyList()));

        readPageByMarker(MARKER + ts);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<java.util.List<Integer>> ids = ArgumentCaptor.forClass(java.util.List.class);
        verify(settingExamItemApi, times(1)).listInternalByIds(ids.capture());
        java.util.List<Integer> sent = ids.getValue();
        assertEquals(3, sent.size(),
                "the DISTINCT itemId set - 502 rides two rows yet is sent once: " + sent);
        assertTrue(sent.containsAll(java.util.List.of(501, 502, 503)),
                "the page's whole distinct item set rides ONE call: " + sent);
    }

    @Test
    void pageWithNoItemRefsTriggersNoCatalogCall() throws Exception {
        // ④ a page with NO item refs triggers NO call: an empty page AND a page whose
        // only row carries no exam_items refs both return untouched
        long ts = stamp();
        int bare = createOrderWithoutItems(MARKER + ts + "无项");

        JsonNode empty = readPageByMarker(MARKER + ts + "无页");
        assertEquals("200", empty.path("code").asText(), "the empty page answers 200");
        assertEquals(0, empty.path("data").path("records").size(),
                "the unmatched marker filters the page to zero rows");

        JsonNode page = readPageByMarker(MARKER + ts);
        assertEquals("200", page.path("code").asText(), "the bare-row page answers 200");
        assertNotNull(findRecordByOrderId(page, bare),
                "the item-less row rides the page (no refs, no call)");

        verify(settingExamItemApi, never()).listInternalByIds(any());
    }

    // ---------------------------------------------------------------- helpers

    /**
     * Creates one live (REGISTERED) walk-in order through the real route, whose archive
     * identity carries the given marker name and whose exam_items jsonb is the given
     * array JSON verbatim (the item ids/modality tokens are client-originated - the
     * kernel neither validates nor defaults them).
     */
    private int createOrderWithItems(String name, String itemsJson) throws Exception {
        return createOrder(name, itemsJson);
    }

    /** Creates one live walk-in order with NO exam_items refs at all (the ④ shape). */
    private int createOrderWithoutItems(String name) throws Exception {
        return createOrder(name, null);
    }

    private int createOrder(String name, String itemsJson) throws Exception {
        when(patientApi.resolveOrRegister(any(PatientResolveOrRegisterRequest.class)))
                .thenReturn(org.birdbro.common.core.R.ofSuccess(
                        PatientResolveOrRegisterResult.builder()
                                .result(PatientResolveOrRegisterResult.RESULT_MATCHED)
                                .identity(PatientIdentityResponse.builder()
                                        .patUid(EndoIntegrationTestBase.STUB_UID_BASE + 800
                                                + uidSeq.incrementAndGet())
                                        .patId("ENDO3-CAT")
                                        .name(name)
                                        .gender(1)
                                        .state("RESOLVED")
                                        .build())
                                .build()));
        long ts = stamp();
        String body = "{\"idType\":\"01\",\"idNo\":\"ENDO3CAT-" + ts + "-"
                + uidSeq.get() + "\",\"name\":\"" + name + "\",\"gender\":1,"
                + "\"phone\":\"139" + (ts % 1000000000) + "\",\"roomId\":90307"
                + (itemsJson == null ? "" : ",\"examItems\":" + itemsJson) + "}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the create helper must succeed: " + response);
        int orderId = response.path("data").path("orderId").asInt(-1);
        assertTrue(orderId > 0, "the create helper returns the order id: " + response);
        EndoRegistrationFixtures.registerOrder(orderId);
        return orderId;
    }

    /** The page filtered to this batch's marker family (the snapshot-name predicate). */
    private JsonNode readPageByMarker(String marker) {
        return parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&patientName=" + marker,
                null, fullPermToken()));
    }

    /** The page record with the given order id, or null when absent. */
    private JsonNode findRecordByOrderId(JsonNode pageResponse, int orderId) {
        for (JsonNode record : pageResponse.path("data").path("records")) {
            if (record.path("orderId").asInt(-1) == orderId) {
                return record;
            }
        }
        return null;
    }

    private JsonNode parse(ResponseEntity<String> response) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().readTree(response.getBody());
        } catch (Exception e) {
            throw new IllegalStateException("the page body never parses: " + response.getBody(), e);
        }
    }

    private ResponseEntity<String> exchangeJson(HttpMethod method, String url, String body,
            String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.set("Authorization", "Bearer " + token);
        }
        return restTemplate.exchange(url, method,
                new HttpEntity<>(body, headers), String.class);
    }

    private long stamp() {
        return System.currentTimeMillis();
    }
}
