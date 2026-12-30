package org.birdbro.lumen.endo.report;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import org.birdbro.common.core.R;
import org.birdbro.lumen.endo.EndoApiTestBase;
import org.birdbro.lumen.feign.system.DeviceInternalDetail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * Real-HTTP proof for the stage-D sketch/scope/tag surface.
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EndoSpecialContentApiTests extends EndoApiTestBase {

    private static final String REPORTS_URL = "/api/v1/endo/reports";
    private static final String OPERATOR_D = "itendo3d_" + System.currentTimeMillis();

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
        EndoReportFixtures.sweepOperator(jdbcTemplate, OPERATOR_D);
    }

    @Test
    void sketchSnapshotUploadsOverwritesAndRidesTheDetailRead() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, operatorAToken()));

        JsonNode first = parse(uploadSketch(orderId, "one.png", "one", operatorAToken()));
        assertEquals("200", first.path("code").asText(), "the first upload must succeed: "
                + first);
        String firstUrl = first.path("data").path("url").asText();
        assertTrue(firstUrl.startsWith("/profile/captures/"), "the capture seam stores it");
        JsonNode second = parse(uploadSketch(orderId, "two.png", "two", operatorAToken()));
        String secondUrl = second.path("data").path("url").asText();
        assertTrue(!secondUrl.equals(firstUrl), "a second save overwrites the url");

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT sketch_url, status, lock_owner_uid FROM exam_report_document "
                        + "WHERE order_id = ?", orderId);
        assertEquals(secondUrl, row.get("sketch_url"), "the instance carries the latest url");
        JsonNode detail = parse(exchangeJson(HttpMethod.GET, REPORTS_URL + "/" + orderId,
                null, operatorAToken()));
        assertEquals(secondUrl, detail.path("data").path("sketchUrl").asText(),
                "the report detail read carries sketchUrl");
    }

    @Test
    void scopeDeviceStoresEndoSnapshotAndClearNullsBothColumns() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, operatorAToken()));
        when(systemDeviceApi.getInternalDevice(505)).thenReturn(R.ofSuccess(
                DeviceInternalDetail.builder().id(505).name("胃镜1号")
                        .model("EG-2990").type("ENDO").build()));

        JsonNode set = parse(putJson(REPORTS_URL + "/" + orderId + "/scope-device",
                "{\"deviceId\":505}", operatorAToken()));
        assertEquals("200", set.path("code").asText(), "the ENDO device must be accepted: "
                + set);
        assertEquals(505, set.path("data").path("scopeDeviceId").asInt(-1),
                "the response carries the id");
        assertEquals("胃镜1号（EG-2990）", set.path("data").path("scopeDeviceText").asText(),
                "the response carries the unified display snapshot");

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT scope_device_id, scope_device_text FROM exam_report_document "
                        + "WHERE order_id = ?", orderId);
        assertEquals(505, ((Number) row.get("scope_device_id")).intValue(),
                "the instance stores the device id");
        assertEquals("胃镜1号（EG-2990）", row.get("scope_device_text"),
                "the instance stores the display snapshot");

        JsonNode clear = parse(putJson(REPORTS_URL + "/" + orderId + "/scope-device",
                "{\"deviceId\":null}", operatorAToken()));
        assertEquals("200", clear.path("code").asText(), "clear must succeed: " + clear);
        assertTrue(clear.path("data").path("scopeDeviceId").isNull(),
                "clear answers null id");
        assertTrue(clear.path("data").path("scopeDeviceText").isNull(),
                "clear answers null text");
        Map<String, Object> cleared = jdbcTemplate.queryForMap(
                "SELECT scope_device_id, scope_device_text FROM exam_report_document "
                        + "WHERE order_id = ?", orderId);
        assertTrue(cleared.get("scope_device_id") == null
                        && cleared.get("scope_device_text") == null,
                "clear nulls both columns");
    }

    @Test
    void scopeDeviceRefusesANonEndoDeviceWithoutMutation() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, operatorAToken()));
        when(systemDeviceApi.getInternalDevice(506)).thenReturn(R.ofSuccess(
                DeviceInternalDetail.builder().id(506).name("超声主机")
                        .model("US-1").type("US").build()));
        JsonNode refused = parse(putJson(REPORTS_URL + "/" + orderId + "/scope-device",
                "{\"deviceId\":506}", operatorAToken()));
        assertEquals("A0400", refused.path("code").asText(),
                "a non-ENDO device refuses: " + refused);
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_document WHERE order_id = ? "
                        + "AND scope_device_id IS NULL AND scope_device_text IS NULL",
                Integer.class, orderId);
        assertEquals(Integer.valueOf(1), rows, "the refused selection mutates nothing");
    }

    @Test
    void pasteCarriesTagSnapshotAndReSelectOverwritesOrClears() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int captureId = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, operatorAToken()));
        String payload = "{\"captureFileId\":" + captureId + ",\"lesionTag\":{"
                + "\"tagName\":\"溃疡\",\"tagColor\":\"BLUE\",\"coordX\":25.5,"
                + "\"coordY\":40}}";
        JsonNode pasted = parse(postJson(REPORTS_URL + "/" + orderId + "/images",
                payload, operatorAToken()));
        assertEquals("200", pasted.path("code").asText(), "the paste must succeed: "
                + pasted);
        int imageId = pasted.path("data").path("images").path(0).path("id").asInt();
        assertEquals("溃疡", pasted.path("data").path("images").path(0)
                .path("lesionTag").path("tagName").asText(), "paste stores the snapshot");

        JsonNode reselected = parse(putJson(REPORTS_URL + "/" + orderId + "/images/"
                + imageId + "/tag", "{\"lesionTag\":{\"tagName\":\"息肉\","
                + "\"tagColor\":\"GREEN\",\"coordX\":10,\"coordY\":20}}",
                operatorAToken()));
        JsonNode tag = reselected.path("data").path("images").path(0).path("lesionTag");
        assertEquals("息肉", tag.path("tagName").asText(), "re-select overwrites the name");
        assertEquals("GREEN", tag.path("tagColor").asText(), "re-select overwrites color");

        JsonNode cleared = parse(putJson(REPORTS_URL + "/" + orderId + "/images/"
                + imageId + "/tag", "{}", operatorAToken()));
        assertTrue(cleared.path("data").path("images").path(0).path("lesionTag").isNull(),
                "不标记 clears the nested snapshot");
        Integer nulls = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_image WHERE id = ? AND "
                        + "lesion_tag_name IS NULL AND lesion_tag_color IS NULL",
                Integer.class, imageId);
        assertEquals(Integer.valueOf(1), nulls, "clear nulls every snapshot column");
    }

    private String operatorAToken() {
        return mintToken("endo:report:enter", "endo:report:draft", "endo:report:paste",
                "endo:report:order", "endo:report:pathology", "endo:report:backfill",
                "endo:report:submit");
    }

    private String mintTokenFor(Long uid, String displayName, String... permissions) {
        if (org.springframework.web.context.request.RequestContextHolder.getRequestAttributes()
                == null) {
            org.springframework.mock.web.MockHttpServletRequest mockRequest =
                    new org.springframework.mock.web.MockHttpServletRequest();
            mockRequest.addHeader("User-Agent", "endo-special-tests/1.0");
            mockRequest.setRemoteAddr("127.0.0.1");
            org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(
                    new org.springframework.web.context.request.ServletRequestAttributes(
                            mockRequest));
        }
        org.birdbro.common.core.pojo.user.UserEntry entry =
                new org.birdbro.common.core.pojo.user.UserEntry();
        entry.setOid(RUN_OID);
        org.birdbro.common.core.pojo.user.UserSign sign =
                new org.birdbro.common.core.pojo.user.UserSign();
        sign.setUid(uid.intValue());
        sign.setAccount(OPERATOR_D);
        sign.setName(displayName);
        sign.setEnable(1);
        sign.setEntry(entry);
        java.util.Set<String> perms = new java.util.LinkedHashSet<>();
        for (String permission : permissions) {
            perms.add(permission);
        }
        org.birdbro.common.core.pojo.user.UserLogin login =
                new org.birdbro.common.core.pojo.user.UserLogin(uid.intValue(), sign, perms);
        return tokenService.createToken(login);
    }

    @Test
    void scopeDeviceOptionsServesEndoRowsToTheReportFamilyOnly() throws Exception {
        java.util.List<org.birdbro.lumen.feign.system.DeviceInternalDetail> devices =
                java.util.List.of(
                        org.birdbro.lumen.feign.system.DeviceInternalDetail.builder()
                                .id(505).name("胃镜1号").model("EG-2990").type("ENDO")
                                .build(),
                        org.birdbro.lumen.feign.system.DeviceInternalDetail.builder()
                                .id(507).name("肠镜1号").model("EC-100").type("ENDO")
                                .build());
        when(systemDeviceApi.listInternalEndo()).thenReturn(
                org.birdbro.common.core.R.ofSuccess(devices));
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        JsonNode feed = parse(getJson(REPORTS_URL + "/" + orderId
                + "/scope-device/options", mintToken("endo:report:enter")));
        assertEquals("200", feed.path("code").asText(),
                "the report-family caller gets the feed: " + feed);
        assertEquals(2, feed.path("data").size(), "both ENDO devices ride the feed");
        assertEquals(505, feed.path("data").path(0).path("id").asInt(-1),
                "the feed carries id");
        assertEquals("胃镜1号", feed.path("data").path(0).path("name").asText(),
                "the feed carries name");
        assertEquals("EG-2990", feed.path("data").path(0).path("model").asText(),
                "the feed carries model");

        JsonNode refused = parse(getJson(REPORTS_URL + "/" + orderId
                + "/scope-device/options", mintToken()));
        assertEquals("A0301", refused.path("code").asText(),
                "a no-grant report caller refuses: " + refused);
    }

    @Test
    void specialContentWritesRefuseForeignOwnerOrSignedReport() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, operatorAToken()));
        String foreign = mintOperatorDToken();
        JsonNode foreignSketch = parse(uploadSketch(orderId, "foreign.png", "foreign", foreign));
        assertEquals("A0440", foreignSketch.path("code").asText(),
                "a non-owner sketch upload refuses: " + foreignSketch);
        JsonNode foreignTag = parse(putJson(REPORTS_URL + "/" + orderId + "/images/1/tag",
                "{}", foreign));
        assertEquals("A0440", foreignTag.path("code").asText(),
                "a non-owner tag re-select refuses: " + foreignTag);

        String draft = "{\"version\":1,\"sections\":[],\"findingsText\":\"sign\","
                + "\"impression\":\"sign\"}";
        parse(putJson(REPORTS_URL + "/" + orderId + "/draft", draft, operatorAToken()));
        parse(postJson(REPORTS_URL + "/" + orderId + "/submit", null, operatorAToken()));
        JsonNode signedSketch = parse(uploadSketch(orderId, "signed.png", "signed", operatorAToken()));
        assertEquals("A0440", signedSketch.path("code").asText(),
                "a signed report sketch upload refuses: " + signedSketch);
        JsonNode signedScope = parse(putJson(REPORTS_URL + "/" + orderId + "/scope-device",
                "{\"deviceId\":505}", operatorAToken()));
        assertEquals("A0440", signedScope.path("code").asText(),
                "a signed report scope write refuses: " + signedScope);
    }

    @Test
    void specialContentEndpointsRequireTheirWritePermissions() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, operatorAToken()));
        String noPerm = mintToken("endo:report:enter");
        JsonNode sketch = parse(uploadSketch(orderId, "perm.png", "perm", noPerm));
        assertEquals("A0301", sketch.path("code").asText(),
                "sketch upload requires endo:report:draft: " + sketch);
        JsonNode scope = parse(putJson(REPORTS_URL + "/" + orderId + "/scope-device",
                "{\"deviceId\":null}", noPerm));
        assertEquals("A0301", scope.path("code").asText(),
                "scope write requires endo:report:draft: " + scope);
        JsonNode tag = parse(putJson(REPORTS_URL + "/" + orderId + "/images/1/tag",
                "{}", noPerm));
        assertEquals("A0301", tag.path("code").asText(),
                "tag re-select requires endo:report:draft: " + tag);
    }

    private String mintOperatorDToken() {
        Long uid = EndoReportFixtures.ensureOperatorClone(jdbcTemplate, OPERATOR_D);
        return mintTokenFor(uid, "it-endo3 stage-D operator D", "endo:report:enter",
                "endo:report:draft");
    }

    private ResponseEntity<String> uploadSketch(int orderId, String filename, String content,
            String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.set("Authorization", "Bearer " + token);
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(content.getBytes(StandardCharsets.UTF_8)) {
            @Override public String getFilename() {
                return filename;
            }
        });
        return restTemplate.postForEntity(REPORTS_URL + "/" + orderId + "/sketch-snapshot",
                new HttpEntity<>(body, headers), String.class);
    }

    private ResponseEntity<String> postJson(String url, String json, String token) {
        return exchangeJson(HttpMethod.POST, url, json, token);
    }

    private ResponseEntity<String> getJson(String url, String token) {
        return exchangeJson(HttpMethod.GET, url, null, token);
    }

    private ResponseEntity<String> putJson(String url, String json, String token) {
        return exchangeJson(HttpMethod.PUT, url, json, token);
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

    private long stamp() {
        return System.currentTimeMillis();
    }
}
