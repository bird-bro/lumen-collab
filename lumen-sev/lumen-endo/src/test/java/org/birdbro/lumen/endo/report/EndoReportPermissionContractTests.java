package org.birdbro.lumen.endo.report;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import org.birdbro.lumen.endo.EndoApiTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Pins A0301 denial on every ENDO report endpoint; the scenario suites assert the
 * deeper business contracts after the same security chain.
 *
 * @author birdbro
 */
class EndoReportPermissionContractTests extends EndoApiTestBase {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void everyEndpointDeniesAPermlessAuthenticatedToken() throws Exception {
        MultiValueMap<String, Object> upload = new LinkedMultiValueMap<>();
        upload.add("orderId", "2100000000");
        upload.add("file", new ByteArrayResource("x".getBytes()) {
            @Override public String getFilename() { return "denied.png"; }
        });
        assertDeniedMultipart(HttpMethod.POST, "/api/v1/endo/captures", upload);
        assertDenied(HttpMethod.GET, "/api/v1/endo/captures?orderId=2100000000", null);
        assertDenied(HttpMethod.DELETE, "/api/v1/endo/captures/2100000000", null);
        assertDenied(HttpMethod.POST, "/api/v1/endo/reports/2100000000/enter", null);
        assertDenied(HttpMethod.POST, "/api/v1/endo/reports/2100000000/critical-value",
                "{\"criticalText\":\"危\"}");
        assertDenied(HttpMethod.POST,
                "/api/v1/endo/reports/2100000000/critical-value/confirm", null);
        assertDenied(HttpMethod.POST,
                "/api/v1/endo/reports/2100000000/critical-value/cancel", null);
        assertDenied(HttpMethod.PUT, "/api/v1/endo/reports/2100000000/draft",
                "{\"version\":1}");
        assertDenied(HttpMethod.GET, "/api/v1/endo/reports/record-doctor-options", null);
        assertDenied(HttpMethod.PUT, "/api/v1/endo/reports/2100000000/record-doctor",
                "{\"recordBy\":1}");
        assertDenied(HttpMethod.POST, "/api/v1/endo/reports/2100000000/submit", null);
        assertDenied(HttpMethod.POST, "/api/v1/endo/reports/2100000000/abandon", null);
        assertDenied(HttpMethod.GET, "/api/v1/endo/reports/2100000000", null);
        assertDenied(HttpMethod.GET, "/api/v1/endo/reports/2100000000/operations", null);
        assertDenied(HttpMethod.POST, "/api/v1/endo/reports/2100000000/reopen", null);
        assertDenied(HttpMethod.POST, "/api/v1/endo/reports/2100000000/images",
                "{\"captureFileId\":1}");
        assertDenied(HttpMethod.DELETE,
                "/api/v1/endo/reports/2100000000/images/2100000000", null);
        assertDenied(HttpMethod.PUT, "/api/v1/endo/reports/2100000000/images/order", "[1]");
        assertDenied(HttpMethod.GET,
                "/api/v1/endo/reports/history?patUid=2100000000", null);
        assertDenied(HttpMethod.GET, "/api/v1/endo/reports/history/2100000000", null);
        assertDenied(HttpMethod.GET,
                "/api/v1/endo/reports/compare/candidates?keyword=none", null);
        assertDenied(HttpMethod.GET, "/api/v1/endo/reports/compare/2100000000", null);
        assertDenied(HttpMethod.GET, "/api/v1/endo/reports/2100000000/print-view", null);
        assertDenied(HttpMethod.POST, "/api/v1/endo/reports/2100000000/print", null);
        assertDenied(HttpMethod.GET,
                "/api/v1/endo/reports/2100000000/print-log/latest", null);
        assertDenied(HttpMethod.GET,
                "/api/v1/endo/reports/2100000000/pdf-archive/latest", null);
        assertDenied(HttpMethod.GET,
                "/api/v1/endo/report-templates?modality=ENDO", null);
        assertDenied(HttpMethod.GET, "/api/v1/endo/report-templates/2100000000/content",
                null);
        assertDenied(HttpMethod.GET,
                "/api/v1/endo/report-templates/expand-keys?orderId=2100000000&modality=ENDO",
                null);
        assertDenied(HttpMethod.GET,
                "/api/v1/endo/report-templates/personal/tree?modality=ENDO", null);
        assertDenied(HttpMethod.GET,
                "/api/v1/endo/report-templates/personal/2100000000/content", null);
        assertDenied(HttpMethod.POST, "/api/v1/endo/report-templates/personal",
                "{\"modality\":\"ENDO\",\"name\":\"denied\"}");
    }

    private void assertDeniedMultipart(HttpMethod method, String url,
            MultiValueMap<String, Object> body) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.setBearerAuth(noPermToken());
        ResponseEntity<String> response = restTemplate.exchange(url, method,
                new HttpEntity<>(body, headers), String.class);
        assertEquals("A0301", objectMapper.readTree(response.getBody()).path("code").asText(),
                "a perm-less authenticated capture upload must deny " + url + ": "
                        + response.getBody());
    }

    private void assertDenied(HttpMethod method, String url, String body) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(noPermToken());
        ResponseEntity<String> response = restTemplate.exchange(url, method,
                new HttpEntity<>(body, headers), String.class);
        String payload = response.getBody();
        assertEquals("A0301", objectMapper.readTree(payload).path("code").asText(),
                "a perm-less authenticated call must deny " + method + " " + url + ": "
                        + payload);
    }
}
