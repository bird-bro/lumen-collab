package org.birdbro.lumen.system.setting;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Print-template perm pins (report-print-template batch 1 task 1.3): every endpoint
 * of the {@code setting:printTemp:*} family refuses a token WITHOUT its perm with
 * the A0301 envelope - the list-perm class gate covers the bare list, and each
 * mutating/asset pin admits exactly its own perm (a list-only token cannot save).
 *
 * @author birdbro
 */
class PrintTemplatePermPinTests extends SettingIntegrationTestBase {

    private static final String URL = "/api/v1/setting/print-templates";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void noPermTokenIsRefusedOnEveryEndpoint() throws Exception {
        String token = noPermToken();
        int template = firstLiveTemplateId();
        assertDenied(HttpMethod.GET, URL, null, token, "the bare list rides the class gate");
        assertDenied(HttpMethod.GET, URL + "/" + template, null, token,
                "the detail read pins its own perm");
        assertDenied(HttpMethod.POST, URL,
                body("{\"name\":\"ut打印模板_x\"}"), token, "save pins save");
        assertDenied(HttpMethod.PUT, URL + "/" + template,
                body("{\"name\":\"ut打印模板_x\"}"), token, "update pins update");
        assertDenied(HttpMethod.DELETE, URL + "/" + template, null, token,
                "delete pins delete");
        assertDenied(HttpMethod.PUT, URL + "/" + template + "/bindings",
                body("{\"typeIds\":[]}"), token, "bind pins bind");
        assertDenied(HttpMethod.PUT, URL + "/" + template + "/default", null, token,
                "the default switch rides the update perm");
        assertDenied(HttpMethod.GET, URL + "/renderer", null, token,
                "the renderer asset pins its own perm (doctors hold it via grants)");
    }

    @Test
    void listOnlyTokenCannotMutate() throws Exception {
        String token = mintToken("setting:printTemp:list");
        int template = firstLiveTemplateId();
        assertDenied(HttpMethod.POST, URL, body("{\"name\":\"ut打印模板_x\"}"), token,
                "the class gate admits the request, the save pin refuses it");
        assertDenied(HttpMethod.GET, URL + "/" + template, null, token,
                "list alone does not read details");
    }

    // ===================== helpers =====================

    /** Any live template row id (the seeded default id 1 always exists). */
    private int firstLiveTemplateId() {
        Integer id = jdbcTemplate.queryForObject(
                "SELECT id FROM system.rep_print_template WHERE deleted = 0 "
                        + "ORDER BY id LIMIT 1", Integer.class);
        assertNotNull(id, "the seeded default must exist for the pin probes");
        return id;
    }

    private void assertDenied(HttpMethod method, String url, HttpEntity<String> entity,
            String token, String message) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        if (entity != null && entity.getHeaders() != null) {
            headers.addAll(entity.getHeaders());
        }
        headers.set(AUTH_HEADER, "Bearer " + token);
        ResponseEntity<String> response = restTemplate.exchange(url, method,
                new HttpEntity<>(entity != null ? entity.getBody() : null, headers),
                String.class);
        JsonNode body = objectMapper.readTree(response.getBody());
        assertEquals("A0301", body.path("code").asText(), message + ": " + response);
    }

    private HttpEntity<String> body(String json) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(json, headers);
    }
}
