package org.birdbro.lumen.endo.report;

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

import org.birdbro.lumen.endo.EndoApiTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the print-view sketch seam: snapshot-bearing fills, absent rides null.
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EndoPrintSketchApiTests extends EndoApiTestBase {

    private static final String REPORTS_URL = "/api/v1/endo/reports";
    private static final String DRAFT_JSON = "{\"version\":1,\"sections\":[],"
            + "\"findingsText\":\"sketch seam\",\"impression\":\"sketch seam\"}";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void sweepBeforeTest() {
        EndoReportFixtures.sweep(jdbcTemplate);
    }

    @AfterAll
    void sweepAfterClass() {
        EndoReportFixtures.sweep(jdbcTemplate);
    }

    @Test
    void printViewFillsSketchOnlyWhenSnapshotExists() throws Exception {
        int withSketch = seedSignedOrder(stamp());
        jdbcTemplate.update("UPDATE exam_report_document SET sketch_url = ? "
                + "WHERE order_id = ?", "/profile/captures/endo-sketch.png", withSketch);
        JsonNode filled = parse(getJson(REPORTS_URL + "/" + withSketch + "/print-view",
                operatorAToken()));
        assertEquals("200", filled.path("code").asText(), "print view succeeds: " + filled);
        assertEquals("/profile/captures/endo-sketch.png",
                filled.path("data").path("report").path("sketch").path("url").asText(),
                "the sketch slot fills from the stored url");

        int absent = seedSignedOrder(stamp() + 1);
        JsonNode nullRide = parse(getJson(REPORTS_URL + "/" + absent + "/print-view",
                operatorAToken()));
        assertTrue(nullRide.path("data").path("report").path("sketch").isNull(),
                "no snapshot answers null without fabrication");
    }

    private int seedSignedOrder(long marker) throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, marker);
        parse(postJson(REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
        parse(putJson(REPORTS_URL + "/" + orderId + "/draft", DRAFT_JSON,
                operatorAToken()));
        parse(postJson(REPORTS_URL + "/" + orderId + "/submit", null, operatorAToken()));
        return orderId;
    }

    private String operatorAToken() {
        return mintToken("endo:report:enter", "endo:report:draft", "endo:report:submit");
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
