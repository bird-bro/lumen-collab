package org.birdbro.lumen.system.manage;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.boot.test.web.client.TestRestTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The per-modality report-status dict catalogs (us-report-status-dict-sev tasks 2.1;
 * user ruling 2026-12-02 with the ids assigned): the diagnostic surfaces' 报告状态
 * vocabularies ride the dict system as THREE seeded catalogs — 1032 超声报告状态
 * (FIVE details, the live /us/worklist vocabulary — the merged chip 待诊断 covers the
 * machine tokens REGISTERED + IN_EXAM per the coordination bridge), 1033 内镜报告状态
 * and 1034 放射报告状态 (EIGHT details each — the two-level audit chain in the RCP
 * {@code RayReportStatusEnum} shape, 含已拒绝; rows without a producing kernel machine
 * state are the DORMANT vocabulary authority for the report-audit workflow). The
 * bridge families follow the V44/V55 disciplines: detail id = catalId*1000 + seq,
 * code = catalId*100 + seq (the 103101 anchor-family shape), tag = the color token,
 * sort = the chip order. The catalogs resolve through the id-anchored lookup exactly
 * like the 1031 登记单状态 seed (the sibling suite's shape) — the stored exam-order
 * status token stays the kernel enum name (the label-authority-only stance).
 *
 * <p>The shared long-lived database may carry operator-tuned labels/tags in these
 * catalogs once 字典管理 edits begin; the seed assertions pin the seeded rows exactly
 * as the 1031 sibling does (the catalogs are new — no operator edits exist yet).</p>
 *
 * @author birdbro
 */
class ReportStatusDictCatalogTests extends AuthIntegrationTestBase {

    private static final String LOGIN_URL = "/api/v1/system/login";
    private static final String ITEMS_BY_ID_URL = "/api/v1/system/dicts/detail/items-by-id";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void usCatalogSeedsTheFiveReportStatesById() throws Exception {
        // 1032 超声报告状态 — the live /us/worklist vocabulary: the FIVE machine-backed
        // report states with the merged chip at 103201 (the coordination bridge table
        // is the recorded contract; the frontend expands 待诊断 to {REGISTERED, IN_EXAM})
        JsonNode items = lookupById(1032);
        assertTrue(items.isArray() && items.size() == 5,
                "the five seeded report states ride the array: " + items);
        List<String> expected = List.of("待诊断", "诊断中", "已诊断", "已打印", "已取消");
        List<String> expectedTags = List.of("blue", "amber", "green", "green", "gray");
        assertSeedFamily(items, 103201, expected, expectedTags);
    }

    @Test
    void endoCatalogSeedsTheOneLevelChainById() throws Exception {
        // 1033 内镜报告状态 — the ENDO report stage one-level chain; the audit rows
        // remain dormant and do not enter the enabled item lookup.
        JsonNode items = lookupById(1033);
        assertTrue(items.isArray() && items.size() == 5,
                "the five live one-level states ride the array: " + items);
        List<String> expected = List.of("待诊断", "诊断中", "已审核", "已打印", "已取消");
        List<String> expectedTags = List.of("blue", "amber", "green", "green", "gray");
        assertSeedFamily(items, List.of(103301, 103302, 103306, 103307, 103309),
                expected, expectedTags);
    }

    @Test
    void radiologyCatalogSeedsTheAuditChainById() throws Exception {
        // 1034 放射报告状态 — the RCP RayReportStatusEnum shape (101301-101308): the
        // same chain as 1033, two levels sharing ONE 审核中 lock state, 含已拒绝
        JsonNode items = lookupById(1034);
        assertTrue(items.isArray() && items.size() == 8,
                "the eight seeded chain states ride the array: " + items);
        List<String> expected = List.of("待诊断", "诊断中", "待初审", "待终审", "审核中",
                "已审核", "已打印", "已拒绝");
        List<String> expectedTags = List.of("blue", "amber", "amber", "amber", "amber",
                "green", "green", "red");
        assertSeedFamily(items, 103401, expected, expectedTags);
    }

    // ===== helpers (the sibling-suite house style) =====

    private JsonNode lookupById(int catalogId) throws Exception {
        String token = adminToken();
        JsonNode body = parse(exchangeJson(HttpMethod.GET,
                ITEMS_BY_ID_URL + "/" + catalogId, null, token));
        assertEquals("200", body.path("code").asText(),
                "the by-id lookup must answer the success envelope: " + body);
        return body.path("data");
    }

    /** The seeded family: ascending sort order carries the code sequence,
     *  the 中文 label and the color token at every position (the 1031 sibling shape). */
    private void assertSeedFamily(JsonNode items, int firstCode,
                                  List<String> values, List<String> tags) {
        List<Integer> codes = new java.util.ArrayList<>();
        for (int i = 0; i < values.size(); i++) {
            codes.add(firstCode + i);
        }
        assertSeedFamily(items, codes, values, tags);
    }

    private void assertSeedFamily(JsonNode items, List<Integer> codes,
                                  List<String> values, List<String> tags) {
        for (int i = 0; i < items.size(); i++) {
            JsonNode item = items.get(i);
            assertEquals(3, item.size(),
                    "the tagged item carries code+value+tag (the color carrier): " + item);
            assertEquals(codes.get(i), item.path("code").asInt(-1),
                    "the code is the bridge half, the catalog-id-prefixed family in "
                            + "sort order: " + item);
            assertEquals(values.get(i), item.path("value").asText(),
                    "the label rides the dict sort order at position " + i + ": " + items);
            assertEquals(tags.get(i), item.path("tag").asText(),
                    "the DB-configured color token rides the tag at position " + i
                            + ": " + items);
        }
    }

    private String adminToken() throws Exception {
        ResponseEntity<String> loginResponse = postJson(LOGIN_URL, runAdminLoginBody());
        JsonNode loginBody = parse(loginResponse);
        assertEquals("200", loginBody.path("code").asText(), "admin login must hand out the token");
        return loginBody.path("data").path("token").asText("");
    }

    private ResponseEntity<String> postJson(String url, String json) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(json, headers), String.class);
    }

    private ResponseEntity<String> exchangeJson(HttpMethod method, String url, String json, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + token); // Constants.TOKEN_PREFIX
        return restTemplate.exchange(url, method, new HttpEntity<>(json, headers), String.class);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody());
    }
}
