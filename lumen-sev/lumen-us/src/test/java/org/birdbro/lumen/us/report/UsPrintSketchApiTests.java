package org.birdbro.lumen.us.report;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import org.birdbro.lumen.us.UsApiTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * US parity anchor: the print sketch slot rides null without an endo snapshot.
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UsPrintSketchApiTests extends UsApiTestBase {

    private static final String REPORTS_URL = "/api/v1/us/reports";
    private static final String DRAFT_JSON = "{\"version\":1,\"sections\":[],"
            + "\"findingsText\":\"US sketch parity\",\"impression\":\"US sketch parity\"}";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void sweepBeforeTest() {
        UsReportFixtures.sweep(jdbcTemplate);
    }

    @AfterAll
    void sweepAfterClass() {
        UsReportFixtures.sweep(jdbcTemplate);
    }

    @Test
    void usPasteWithoutTagLeavesEverySnapshotColumnNull() throws Exception {
        int orderId = UsReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int captureId = UsReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());
        parse(postJson(REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
        JsonNode pasted = parse(postJson(REPORTS_URL + "/" + orderId + "/images",
                "{\"captureFileId\":" + captureId + "}", operatorAToken()));
        assertEquals("200", pasted.path("code").asText(), "the US paste stays 200: "
                + pasted);
        assertTrue(pasted.path("data").path("images").path(0).path("lesionTag").isNull(),
                "the US signature path carries no tag snapshot");
        Integer nulls = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_image WHERE capture_file_id = ? AND "
                        + "lesion_tag_name IS NULL AND lesion_tag_color IS NULL",
                Integer.class, captureId);
        assertEquals(Integer.valueOf(1), nulls.intValue(),
                "all snapshot columns ride null");
    }

    @Test
    void usPrintViewKeepsTheSketchSlotNull() throws Exception {
        int orderId = UsReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(postJson(REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
        parse(putJson(REPORTS_URL + "/" + orderId + "/draft", DRAFT_JSON,
                operatorAToken()));
        parse(postJson(REPORTS_URL + "/" + orderId + "/submit", null, operatorAToken()));
        JsonNode view = parse(getJson(REPORTS_URL + "/" + orderId + "/print-view",
                operatorAToken()));
        assertEquals("200", view.path("code").asText(), "the US print view succeeds: "
                + view);
        assertTrue(view.path("data").path("report").path("sketch").isNull(),
                "US reports carry no sketch snapshot");
    }

    private String operatorAToken() {
        return mintToken("us:report:enter", "us:report:draft", "us:report:submit",
                "us:report:paste");
    }

    private ResponseEntity<String> getJson(String url, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + token);
        return restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers),
                String.class);
    }

    private ResponseEntity<String> postJson(String url, String json, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + token);
        return restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(json, headers),
                String.class);
    }

    private ResponseEntity<String> putJson(String url, String json, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + token);
        return restTemplate.exchange(url, HttpMethod.PUT, new HttpEntity<>(json, headers),
                String.class);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody());
    }

    private long stamp() {
        return System.currentTimeMillis();
    }
}
