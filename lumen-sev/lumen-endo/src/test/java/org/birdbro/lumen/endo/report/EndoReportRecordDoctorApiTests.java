package org.birdbro.lumen.endo.report;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.Set;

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
import org.birdbro.common.core.pojo.user.UserEntry;
import org.birdbro.common.core.pojo.user.UserLogin;
import org.birdbro.common.core.pojo.user.UserSign;
import org.birdbro.lumen.feign.system.UserInternalSummary;
import org.birdbro.lumen.endo.EndoApiTestBase;
import org.birdbro.lumen.endo.EndoIntegrationTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;

/**
 * The record-doctor acceptance suite (endo-report-record-doctor-sev task 4.1): REAL HTTP
 * under the report perm family. The Feign directory seam is stubbed (the ONE-context
 * discipline) while the SQL, lock, operation log, lifecycle and print assembly are real.
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EndoReportRecordDoctorApiTests extends EndoApiTestBase {

    private static final String REPORTS_URL = "/api/v1/endo/reports";
    private static final int RECORD_UID = EndoIntegrationTestBase.STUB_UID_BASE + 91;
    private static final String RECORD_NAME = "记录医生甲";
    private static final String RECORD_SIGNATURE = "/upload/record-doctor.png";
    private static final String RUN_ACCOUNT_B = "itus3c_record_" + System.currentTimeMillis();

    private static volatile Long runUserIdB;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void sweepAndStubDirectory() {
        EndoReportFixtures.sweep(jdbcTemplate);
        Mockito.reset(systemUserApi);
        Mockito.when(systemUserApi.listInternalEnabled())
                .thenAnswer(inv -> R.ofSuccess(List.of(
                        UserInternalSummary.builder().id(runUserId().intValue())
                                .name("报告医生甲").signature("/upload/report-doctor.png").build(),
                        UserInternalSummary.builder().id(RECORD_UID).name(RECORD_NAME)
                                .signature(RECORD_SIGNATURE).build())));
        Mockito.when(systemUserApi.listInternalByIds(any()))
                .thenAnswer(inv -> {
                    List<Integer> ids = inv.getArgument(0);
                    List<UserInternalSummary> users = List.of(
                            UserInternalSummary.builder().id(runUserId().intValue())
                                    .name("报告医生甲")
                                    .signature("/upload/report-doctor.png").build(),
                            UserInternalSummary.builder().id(RECORD_UID).name(RECORD_NAME)
                                    .signature(RECORD_SIGNATURE).build());
                    return R.ofSuccess(users.stream()
                            .filter(user -> ids.contains(user.getId()))
                            .collect(Collectors.toList()));
                });
    }

    @AfterAll
    void sweepFixtures() {
        EndoReportFixtures.sweep(jdbcTemplate);
        EndoReportFixtures.sweepOperator(jdbcTemplate, RUN_ACCOUNT_B);
    }

    @Test
    void recordDoctorOptionsServeTheSlimEnabledDirectory() throws Exception {
        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/record-doctor-options", null, operatorAToken()));
        assertEquals("200", response.path("code").asText(), "the options read succeeds: "
                + response);
        JsonNode options = response.path("data");
        assertEquals(2, options.size(), "the directory's enabled users return");
        assertTrue(options.toString().contains(RECORD_NAME)
                        && options.toString().contains(String.valueOf(RECORD_UID)),
                "the option carries the uid and display name");
        assertTrue(!options.toString().contains("password"),
                "the picker projection never leaks credential fields");
    }

    @Test
    void ownerSelectionPersistsLogsSignsAndPrints() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));

        JsonNode selected = parse(exchangeJson(HttpMethod.PUT,
                REPORTS_URL + "/" + orderId + "/record-doctor",
                "{\"recordBy\":" + RECORD_UID + "}", operatorAToken()));
        assertEquals("200", selected.path("code").asText(), "the owner selection succeeds: "
                + selected);
        assertEquals(RECORD_UID, selected.path("data").path("recordBy").asInt(),
                "the selected uid rides the instance view");
        assertEquals(RECORD_NAME, selected.path("data").path("recordByName").asText(),
                "the display name resolves server-side");
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT record_by FROM exam_report_document WHERE order_id = ?", orderId);
        assertEquals(RECORD_UID, ((Number) row.get("record_by")).intValue(),
                "the explicit uid persists");

        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/submit", null,
                operatorAToken()));
        JsonNode signed = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId, null, operatorAToken()));
        assertEquals("COMPLETED", signed.path("data").path("status").asText());
        assertEquals(RECORD_UID, signed.path("data").path("recordBy").asInt(),
                "submit keeps the explicit record doctor");
        assertEquals(RECORD_NAME, signed.path("data").path("recordByName").asText());
        assertEquals("报告医生甲", signed.path("data").path("signedByName").asText(),
                "signed doctor identity is backend-resolved");

        JsonNode print = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/print-view", null, operatorAToken()));
        assertEquals("200", print.path("code").asText(), "the print view succeeds: " + print);
        assertEquals(RECORD_NAME, print.path("data").path("report").path("signing")
                .path("recordDoctor").asText(), "the print sign strip carries the recorder");
        assertEquals(RECORD_SIGNATURE, print.path("data").path("report").path("signing")
                .path("recordDoctorSig").asText(), "the recorder's signature path rides print");

        Integer changeRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order_operation_log WHERE order_id = ? "
                        + "AND action = 'SET_RECORD_DOCTOR'",
                Integer.class, orderId);
        assertEquals(1, changeRows.intValue(), "one explicit selection leaves one log row");
    }

    @Test
    void nonOwnerAndSignedSelectionsRefuseWithoutChanges() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));

        JsonNode foreign = parse(exchangeJson(HttpMethod.PUT,
                REPORTS_URL + "/" + orderId + "/record-doctor",
                "{\"recordBy\":" + RECORD_UID + "}", operatorBToken()));
        assertEquals("A0440", foreign.path("code").asText(),
                "a non-owner selection is the lock-conflict shape: " + foreign);
        assertNull(jdbcTemplate.queryForObject(
                "SELECT record_by FROM exam_report_document WHERE order_id = ?", Integer.class, orderId));

        // pin the explicit choice before signing so the signed-refusal check proves the
        // selected value is immutable (not the submit-time operator fallback)
        parse(exchangeJson(HttpMethod.PUT,
                REPORTS_URL + "/" + orderId + "/record-doctor",
                "{\"recordBy\":" + RECORD_UID + "}", operatorAToken()));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/submit", null,
                operatorAToken()));
        JsonNode signedRefusal = parse(exchangeJson(HttpMethod.PUT,
                REPORTS_URL + "/" + orderId + "/record-doctor",
                "{\"recordBy\":" + runUserId().intValue() + "}", operatorAToken()));
        assertEquals("A0440", signedRefusal.path("code").asText(),
                "a signed report cannot change its record doctor: " + signedRefusal);
        assertEquals(RECORD_UID, jdbcTemplate.queryForObject(
                "SELECT record_by FROM exam_report_document WHERE order_id = ?", Integer.class, orderId),
                "the refused signed selection persists nothing");
    }

    @Test
    void submitFallsBackToTheSubmittingOperator() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/submit", null,
                operatorAToken()));

        JsonNode signed = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId, null, operatorAToken()));
        assertEquals(runUserId().intValue(), signed.path("data").path("recordBy").asInt(),
                "a report without an explicit pick records the submitter");
        assertEquals("报告医生甲", signed.path("data").path("recordByName").asText(),
                "the fallback name resolves server-side");
    }

    @Test
    void abandonClearsAndReopenPreservesRecordDoctor() throws Exception {
        int abandonedOrderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null,
                stamp());
        parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + abandonedOrderId + "/enter", null, operatorAToken()));
        parse(exchangeJson(HttpMethod.PUT,
                REPORTS_URL + "/" + abandonedOrderId + "/record-doctor",
                "{\"recordBy\":" + RECORD_UID + "}", operatorAToken()));
        parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + abandonedOrderId + "/abandon", null, operatorAToken()));
        assertNull(jdbcTemplate.queryForObject(
                "SELECT record_by FROM exam_report_document WHERE order_id = ?",
                Integer.class, abandonedOrderId), "abandon clears the picker choice");

        int reopenedOrderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null,
                stamp());
        parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + reopenedOrderId + "/enter", null, operatorAToken()));
        parse(exchangeJson(HttpMethod.PUT,
                REPORTS_URL + "/" + reopenedOrderId + "/record-doctor",
                "{\"recordBy\":" + RECORD_UID + "}", operatorAToken()));
        parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + reopenedOrderId + "/submit", null, operatorAToken()));
        parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + reopenedOrderId + "/reopen", null, operatorAToken()));
        assertEquals(RECORD_UID, jdbcTemplate.queryForObject(
                "SELECT record_by FROM exam_report_document WHERE order_id = ?",
                Integer.class, reopenedOrderId), "reopen preserves the recorder");
    }

    // ------------------------------------------------------------------ helpers

    private String operatorAToken() {
        return mintToken("endo:report:enter", "endo:report:draft",
                "endo:report:submit", "endo:report:abandon");
    }

    private String operatorBToken() {
        Long uid = EndoReportFixtures.ensureOperatorClone(jdbcTemplate, RUN_ACCOUNT_B);
        runUserIdB = uid;
        if (org.springframework.web.context.request.RequestContextHolder.getRequestAttributes()
                == null) {
            org.springframework.mock.web.MockHttpServletRequest mockRequest =
                    new org.springframework.mock.web.MockHttpServletRequest();
            mockRequest.addHeader("User-Agent", "endo-report-record-doctor-tests/1.0");
            mockRequest.setRemoteAddr("127.0.0.1");
            org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(
                    new org.springframework.web.context.request.ServletRequestAttributes(
                            mockRequest));
        }
        UserEntry entry = new UserEntry();
        entry.setOid(RUN_OID);
        UserSign sign = new UserSign();
        sign.setUid(uid.intValue());
        sign.setAccount(RUN_ACCOUNT_B);
        sign.setName("it-us record doctor foreign operator");
        sign.setEnable(1);
        sign.setEntry(entry);
        Set<String> perms = new LinkedHashSet<>();
        perms.add("endo:report:enter");
        perms.add("endo:report:draft");
        UserLogin login = new UserLogin(uid.intValue(), sign, perms);
        return tokenService.createToken(login);
    }

    private long stamp() {
        return System.currentTimeMillis();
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
