package org.birdbro.lumen.us;

import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.Map;
import java.util.TimeZone;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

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
import org.birdbro.lumen.feign.patient.PatientLookupResult;
import org.birdbro.lumen.feign.patient.PatientResolveOrRegisterRequest;
import org.birdbro.lumen.feign.patient.PatientResolveOrRegisterResult;
import org.birdbro.lumen.feign.number.NumberIssueRequest;
import org.birdbro.lumen.feign.number.NumberIssueResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The registration-surface proof (us-station-registration-sev task 3.2, design D6/D8;
 * specs/us-station "Registration Surface" / "Patient Registry Adapter" / "US Registration
 * Extension" - the WHEN/THEN scenarios ARE the acceptance gate), REAL HTTP through the
 * test-server bootstrap under the REAL security chain: create-with-accession (the
 * platform number minted INSIDE the creation path through the number-issuer port, the
 * identity linked from the patient-registry port, the snapshot stored, the ext persisted
 * 1:1 through the kernel RegistrationHook seam), the state-machine refusal VERBATIM (the
 * kernel's own message, the stored status unchanged), the cancel branch split by stage
 * with reasons stored, the ext round-trip through the page query, the resolve passthrough's
 * three outcomes (exact/candidates/none, NO side effect), and the {@code us:order:*} perm
 * gates (tokenless 203, perm-less A0301, nothing written).
 *
 * <p>The counterparties are stubbed at the Feign seam ({@code UsIntegrationTestBase}'s
 * {@code @MockBean} - design D8: no patient/system service runs in this JVM, and the
 * adapters must never fabricate); the DB, the security chain, the kernel services, and
 * the hook are all REAL. Fixtures hard-DELETE on the stub band + the {@code us3}/{@code
 * US3-} markers (user ruling 2026-11-07).</p>
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UsRegistrationApiTests extends UsApiTestBase {

    private static final String RESOLVE_URL = "/api/v1/us/patients/resolve";
    private static final String ORDERS_URL = "/api/v1/us/orders";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void sweepBeforeTest() {
        UsRegistrationFixtures.sweep(jdbcTemplate);
    }

    @AfterAll
    void sweepAfterClass() {
        UsRegistrationFixtures.sweep(jdbcTemplate);
    }

    // ------------------------------------ Create a booked order (+ ext via hook)

    @Test
    void createWalkInOrderIssuesAccessionLinksIdentityAndPersistsExt() throws Exception {
        // distinctive stub outcomes for this scenario: a MATCHED archive identity and a
        // platform number the kernel issues INSIDE the creation path
        int stubUid = STUB_UID_BASE + 101;
        when(patientApi.resolveOrRegister(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                PatientResolveOrRegisterResult.builder()
                        .result(PatientResolveOrRegisterResult.RESULT_MATCHED)
                        .identity(PatientIdentityResponse.builder()
                                .patUid(stubUid)
                                .patId("US3-CREATE")
                                .name("us3建档张三")
                                .gender(2)
                                .phone("13800000101")
                                .state("RESOLVED")
                                .build())
                        .build()));
        when(numberApi.issue(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                NumberIssueResponse.builder().number(STUB_ACCESSION_PREFIX + "ACC001").build()));

        long ts = stamp();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3CREATE-" + ts + "\","
                + "\"cardNo\":\"US3CARD-" + ts + "\","
                + "\"name\":\"us3建档张三\",\"gender\":2,\"phone\":\"13800000101\","
                + "\"age\":\"30\",\"patientSource\":\"门诊\","
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"腹部超声\"}],"
                + "\"emgFlag\":1,"
                + "\"ext\":{\"pregnancyStatus\":\"孕12周\",\"gestationalWeeks\":12,"
                + "\"note\":\"us3 ext 备注\",\"applyDept\":\"门诊内科\","
                + "\"applyDoctor\":\"李临床\",\"applyTime\":\"2026-11-24 08:30:00\","
                + "\"applyDeptId\":\"HIS-DEP-01\",\"applyDoctorId\":\"HIS-DOC-07\"}}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the create must succeed through the real chain: " + response);
        int orderId = response.path("data").path("orderId").asInt(-1);
        assertTrue(orderId > 0, "the create returns the persisted order id: " + response);
        assertEquals(STUB_ACCESSION_PREFIX + "ACC001", response.path("data").path("accessionNo").asText(),
                "the accession rides the platform number issued INSIDE the creation path");
        // us-registration-redesign-api task 2.1 (拍板 02-B 提交即登记): a walk-in create
        // (no bookingTime) derives REGISTERED - the legacy FIXED-BOOKED entry retires
        assertEquals("REGISTERED", response.path("data").path("status").asText(),
                "the derived entry state for a walk-in is REGISTERED");
        // us-walkin-exam-anchor (2026-12-01 fixed-anchor ruling): booking_time is the
        // FIXED 检查时间 anchor - the walk-in stamps the registration moment, never NULL
        assertFalse(response.path("data").path("bookingTime").isNull()
                        || response.path("data").path("bookingTime").isMissingNode(),
                "the walk-in result echoes bookingTime (the registration moment)");
        // us-prereg-as-registered: the entry category rides the response and the row -
        // the walk-in branch stamps WALK_IN (server-owned; the body cannot set it)
        assertEquals("WALK_IN", response.path("data").path("registrationType").asText(),
                "the walk-in create echoes registrationType WALK_IN");
        UsRegistrationFixtures.registerOrder(orderId);

        // the order document: the port identity linked, the snapshot stored, the
        // exam-item references + emg flag carried
        Map<String, Object> order = jdbcTemplate.queryForMap(
                "SELECT status, accession_no, patient_uid, emg_flag, "
                        + "registration_type::text AS reg_type, "
                        + "patient_snapshot->>'name' AS snap_name, "
                        + "patient_snapshot->>'patId' AS snap_pat_id, "
                        + "patient_snapshot->>'age' AS snap_age, "
                        + "patient_snapshot->>'patientSource' AS snap_source "
                        + "FROM exam_order WHERE id = ?", orderId);
        assertEquals("REGISTERED", order.get("status"),
                "the order persists with the derived REGISTERED entry");
        assertEquals("WALK_IN", order.get("reg_type"),
                "the walk-in row stamps registration_type WALK_IN");
        // us-walkin-exam-anchor: the ROW carries the anchor too - the registration
        // moment (the create_time instant, never NULL); the two stamps agree within
        // 5s (sub-second normally - the window rides out full-suite JVM load, which
        // the 1s window misread as an anchor break; a wrong/missing anchor blows
        // far past this)
        Map<String, Object> anchor = jdbcTemplate.queryForMap(
                "SELECT booking_time AS bt, create_time AS ct,"
                        + " (ABS(EXTRACT(EPOCH FROM (booking_time - create_time))) <= 5) AS same"
                        + " FROM exam_order WHERE id = ?", orderId);
        assertNotNull(anchor.get("bt"), "the walk-in row's booking_time is stamped (never NULL)");
        assertEquals(Boolean.TRUE, anchor.get("same"),
                "the walk-in anchor reads the registration moment (create_time ± the build gap)");
        assertEquals(STUB_ACCESSION_PREFIX + "ACC001", order.get("accession_no"),
                "the accession_no column carries the issued number");
        assertEquals(stubUid, ((Number) order.get("patient_uid")).intValue(),
                "the order links the port result's patUid");
        assertEquals(1, ((Number) order.get("emg_flag")).intValue(),
                "the 急诊 flag persists");
        assertEquals("us3建档张三", order.get("snap_name"),
                "the snapshot carries the DELIVERED archive name");
        assertEquals("US3-CREATE", order.get("snap_pat_id"),
                "the snapshot carries the delivered pat_id");
        assertEquals("30", order.get("snap_age"),
                "the snapshot carries the exam-time age from the create body");
        assertEquals("门诊", order.get("snap_source"),
                "the snapshot carries the exam-time patient source");
        Integer itemCount = jdbcTemplate.queryForObject(
                "SELECT jsonb_array_length(exam_items) FROM exam_order WHERE id = ?",
                Integer.class, orderId);
        assertEquals(Integer.valueOf(1), itemCount,
                "the exam-item reference array persists");
        Integer itemId = jdbcTemplate.queryForObject(
                "SELECT (exam_items->0->>'itemId')::int FROM exam_order WHERE id = ?",
                Integer.class, orderId);
        assertEquals(Integer.valueOf(1024), itemId, "the item reference snapshot carries the catalog id");

        // the ext row: the HOOK persisted it 1:1 inside the registration transaction
        Map<String, Object> ext = jdbcTemplate.queryForMap(
                "SELECT pregnancy_status, gestational_weeks, note, apply_dept, apply_doctor, apply_time,"
                + " apply_dept_id, apply_doctor_id FROM us_registration_ext WHERE order_id = ?", orderId);
        assertEquals("孕12周", ext.get("pregnancy_status"), "the ext block persists 1:1");
        assertEquals(12, ((Number) ext.get("gestational_weeks")).intValue(),
                "the gestational weeks persist");
        assertEquals("us3 ext 备注", ext.get("note"), "the ext note persists");
        // us-apply-info-sev: the HIS application origin rides the ext block verbatim
        assertEquals("门诊内科", ext.get("apply_dept"), "the HIS apply department persists");
        assertEquals("李临床", ext.get("apply_doctor"), "the HIS apply doctor persists");
        assertEquals("2026-11-24 08:30:00", ext.get("apply_time"),
                "the raw-text apply-time stamp persists verbatim");
        assertEquals("HIS-DEP-01", ext.get("apply_dept_id"),
                "the reserved department id anchor persists");
        assertEquals("HIS-DOC-07", ext.get("apply_doctor_id"),
                "the reserved doctor id anchor persists");

        // the snapshot carries the body's cardNo (us-registration-redesign-api task 1.4 -
        // the additive jsonb key feeding the card-no workbench query condition)
        String cardNo = jdbcTemplate.queryForObject(
                "SELECT patient_snapshot->>'cardNo' FROM exam_order WHERE id = ?",
                String.class, orderId);
        assertEquals("US3CARD-" + ts, cardNo,
                "the create stores the body's cardNo into the snapshot");

        // the aggregate members: the kernel inserted the 1:1 execution + report members
        Integer executionRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_execution WHERE order_id = ?", Integer.class, orderId);
        Integer reportRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report WHERE order_id = ?", Integer.class, orderId);
        assertEquals(Integer.valueOf(1), executionRows, "the execution member exists");
        assertEquals(Integer.valueOf(1), reportRows, "the report placeholder member exists");
    }

    @Test
    void createWalkInCarriesBirthDateIntoTheRegistryChain() throws Exception {
        // us-registration-birthdate-sev task 1.1 (specs/us-station "Birth Date Capture"):
        // the create body's birthDate rides the port chain - the resolve-or-register
        // contract carries it as a soft key (the archive stores it); absent keeps null
        // (regression guard).
        int stubUid = STUB_UID_BASE + 111;
        when(patientApi.resolveOrRegister(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                PatientResolveOrRegisterResult.builder()
                        .result(PatientResolveOrRegisterResult.RESULT_MATCHED)
                        .identity(PatientIdentityResponse.builder()
                                .patUid(stubUid)
                                .patId("US3-BD")
                                .name("us3建档生日")
                                .gender(1)
                                .state("RESOLVED")
                                .build())
                        .build()));
        when(numberApi.issue(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                NumberIssueResponse.builder().number(STUB_ACCESSION_PREFIX + "ACC111").build()));

        long ts = stamp();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3BD-" + ts + "\","
                + "\"cardNo\":\"US3BDCARD-" + ts + "\","
                + "\"name\":\"us3建档生日\",\"gender\":1,"
                + "\"birthDate\":\"1990-05-20\","
                + "\"age\":\"36\",\"patientSource\":\"门诊\","
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"腹部超声\"}]}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the create with birthDate succeeds through the real chain: " + response);

        ArgumentCaptor<PatientResolveOrRegisterRequest> captor =
                ArgumentCaptor.forClass(PatientResolveOrRegisterRequest.class);
        verify(patientApi).resolveOrRegister(captor.capture());
        SimpleDateFormat dayKey = new SimpleDateFormat("yyyy-MM-dd");
        dayKey.setTimeZone(TimeZone.getTimeZone("GMT+8"));
        assertEquals("1990-05-20", dayKey.format(captor.getValue().getBirthDate()),
                "the registry contract carries the body's birth date as a soft key");

        // the absent path: no birthDate field -> the contract's birth date stays null
        when(numberApi.issue(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                NumberIssueResponse.builder().number(STUB_ACCESSION_PREFIX + "ACC112").build()));
        String bodyNoBirth = "{\"idType\":\"01\",\"idNo\":\"US3BDN-" + ts + "\","
                + "\"cardNo\":\"US3BDNCARD-" + ts + "\","
                + "\"name\":\"us3建档无生日\",\"gender\":1,"
                + "\"age\":\"36\",\"patientSource\":\"门诊\","
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"腹部超声\"}]}";
        JsonNode responseNoBirth = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, bodyNoBirth,
                fullPermToken()));
        assertEquals("200", responseNoBirth.path("code").asText(),
                "the create without birthDate succeeds unchanged: " + responseNoBirth);
        ArgumentCaptor<PatientResolveOrRegisterRequest> captorNoBirth =
                ArgumentCaptor.forClass(PatientResolveOrRegisterRequest.class);
        verify(patientApi, times(2)).resolveOrRegister(captorNoBirth.capture());
        assertNull(captorNoBirth.getAllValues().get(1).getBirthDate(),
                "the absent birthDate keeps the contract null (regression guard)");
    }

    // ---------------- Booking slot options (us-booking-slot-picker: the prototype's
    // ---------------- 满员标灰 slot dropdown - config grid × live occupancy)

    @Test
    void slotOptionsExposeTheConfiguredGridWithLiveOccupancy() throws Exception {
        String modality = uniqueModality();
        seedSlotConfig(modality, 2); // granularity 30, window 08:00-12:00 → 8 slots
        // one LIVE order in tomorrow's 09:00-09:30 slot (the create path's
        // count predicate: live not-cancelled + booking_time in the window + first-item modality)
        long ts = stamp();
        int uid = STUB_UID_BASE + 801 + (int) (ts % 5000);
        jdbcTemplate.update(
                "INSERT INTO exam_order (accession_no, status, patient_uid, booking_time,"
                + " registration_type, exam_items, patient_snapshot)"
                + " VALUES (?, 'REGISTERED', ?, ?::timestamp, 'PRE_REGISTERED',"
                + " ?::jsonb, ?::jsonb)",
                "US3-SEED-" + ts, uid,
                java.time.LocalDate.now().plusDays(1).atTime(9, 17) + ":00",
                "[{\"itemId\":1024,\"itemName\":\"腹部超声\",\"modality\":\"" + modality + "\"}]",
                "{\"patId\":\"US3-SEED\",\"name\":\"us3slot余量A\"}");
        String tomorrow = java.time.LocalDate.now().plusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/slot-options?date=" + tomorrow + "&modality=" + modality,
                null, fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the slot-options read must succeed: " + response);
        assertTrue(response.path("data").path("configured").asBoolean(false),
                "the configured modality answers configured=true");
        JsonNode slots = response.path("data").path("slots");
        assertEquals(8, slots.size(),
                "the 08:00-12:00 window floors onto the 30-minute grid (8 slots)");
        assertEquals("08:00", slots.path(0).path("start").asText(), "the grid opens at the window start");
        assertEquals("09:00", slots.path(2).path("start").asText(), "the third slot starts 09:00");
        assertEquals("09:30", slots.path(2).path("end").asText(), "the third slot ends 09:30");
        assertEquals(1, slots.path(2).path("booked").asInt(-1),
                "the live seeded order counts against its slot (the create predicate)");
        assertEquals(2, slots.path(2).path("capacity").asInt(-1),
                "the capacity rides the config's slot_capacity");
        assertEquals(0, slots.path(0).path("booked").asInt(-1),
                "untouched slots report zero occupancy");

        // an unconfigured modality fails SOFT (configured=false) - the create path
        // stays the fail-closed half (该检查类型未开通预登记)
        JsonNode none = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/slot-options?date=" + tomorrow + "&modality=US3NOPE-" + ts,
                null, fullPermToken()));
        assertEquals("200", none.path("code").asText(), "the soft answer is still 200");
        assertTrue(!none.path("data").path("configured").asBoolean(true),
                "an unconfigured modality answers configured=false");
        assertEquals(0, none.path("data").path("slots").size(),
                "the soft answer carries no slots");
    }

    // ---------------- Window semantics alignment (us-slot-options-window-fix)

    @Test
    void slotOptionsTerminatesOnWrapAroundGranularity() throws Exception {
        // us-slot-options-window-fix task 1.1a (specs/us-station "Wrap-around
        // granularity cannot pin the enumeration"): LocalTime.plusMinutes wraps for
        // 1440 - the old loop never advanced and pinned the thread; the fixed
        // enumeration answers finite/empty within latency.
        String modality = uniqueModality();
        seedSlotConfigWindow(modality, 2, 1440, "[{\"start\":\"08:00\",\"end\":\"12:00\"}]");
        String tomorrow = java.time.LocalDate.now().plusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/slot-options?date=" + tomorrow + "&modality=" + modality,
                null, fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the wrap-around granularity answers normally: " + response);
        assertTrue(response.path("data").path("configured").asBoolean(),
                "the config is live (configured=true)");
        assertEquals(0, response.path("data").path("slots").size(),
                "no midnight grid point falls inside the 08:00-12:00 window at g=1440");
    }

    @Test
    void slotOptionsOffersExactlyTheBookableGridPoints() throws Exception {
        // us-slot-options-window-fix task 1.1b (specs/us-station "Off-grid windows
        // offer exactly the bookable grid points"): the create floors onto the
        // midnight grid - the picker must offer exactly those grid points, and the
        // occupancy must count the same cell the create validates.
        String modality = uniqueModality();
        seedSlotConfigWindow(modality, 3, 45, "[{\"start\":\"08:00\",\"end\":\"12:00\"}]");
        long ts = stamp();
        int uid = STUB_UID_BASE + 811 + (int) (ts % 5000);
        jdbcTemplate.update(
                "INSERT INTO exam_order (accession_no, status, patient_uid, booking_time,"
                + " registration_type, exam_items, patient_snapshot)"
                + " VALUES (?, 'REGISTERED', ?, ?::timestamp, 'PRE_REGISTERED',"
                + " ?::jsonb, ?::jsonb)",
                "US3-SEED-" + ts, uid,
                java.time.LocalDate.now().plusDays(1).atTime(8, 30) + ":00",
                "[{\"itemId\":1024,\"itemName\":\"腹部超声\",\"modality\":\"" + modality + "\"}]",
                "{\"patId\":\"US3-SEED\",\"name\":\"us3离格占位\"}");
        String tomorrow = java.time.LocalDate.now().plusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        JsonNode slots = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/slot-options?date=" + tomorrow + "&modality=" + modality,
                null, fullPermToken())).path("data").path("slots");
        assertEquals(5, slots.size(),
                "the 08:00-12:00 window at g=45 holds five midnight-grid points");
        assertEquals("08:15", slots.path(0).path("start").asText(),
                "the first grid point >= 08:00 is 08:15 (not the raw window start)");
        assertEquals("11:15", slots.path(4).path("start").asText(),
                "the last grid point below 12:00 is 11:15");
        assertEquals(1, slots.path(0).path("booked").asInt(-1),
                "the 08:30 order floors into the 08:15-09:00 cell");
        assertEquals(0, slots.path(1).path("booked").asInt(-1),
                "the 09:00-09:45 cell stays empty");

        // the create accepts the offered slot start and lands in the SAME cell the
        // picker counted
        stubMatchedIdentity(STUB_UID_BASE + 812, "us3离格受试者");
        stubNumber();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3GRID-" + ts + "\","
                + "\"name\":\"us3离格受试者\",\"gender\":2,"
                + "\"bookingTime\":\"" + tomorrowAt(8, 15) + "\","
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"离格项目\","
                + "\"modality\":\"" + modality + "\"}]}";
        JsonNode created = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", created.path("code").asText(),
                "the create accepts the offered grid point: " + created);
        UsRegistrationFixtures.registerOrder(created.path("data").path("orderId").asInt(-1));
        JsonNode after = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/slot-options?date=" + tomorrow + "&modality=" + modality,
                null, fullPermToken())).path("data").path("slots");
        assertEquals(2, after.path(0).path("booked").asInt(-1),
                "the new booking counts into the same 08:15-09:00 cell the picker showed");
    }

    @Test
    void slotOptionsDeadEndsAtTheFirstMalformedWindow() throws Exception {
        // us-slot-options-window-fix task 1.4 (specs/us-station "Malformed windows
        // dead-end the enumeration" — review-corrected 2026-11-26): the create
        // validates windows LAZILY in order, so the read offers the valid windows
        // BEFORE a malformed one and nothing from it or any later window.
        String modality = uniqueModality();
        seedSlotConfigWindow(modality, 2, 30,
                "[{\"start\":\"08:00\",\"end\":\"12:00\"},{\"start\":\"08:00:00\",\"end\":\"12:00\"}]");
        String tomorrow = java.time.LocalDate.now().plusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        JsonNode slots = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/slot-options?date=" + tomorrow + "&modality=" + modality,
                null, fullPermToken())).path("data").path("slots");
        assertEquals(8, slots.size(),
                "the valid window's grid points stay offered despite the later malformed one");
        assertEquals("08:00", slots.path(0).path("start").asText(),
                "the valid first window enumerates normally");
    }

    @Test
    void slotOptionsAnswersEmptyWhenTheFirstWindowIsMalformed() throws Exception {
        // us-slot-options-window-fix task 1.4 (the [malformed-first] half): every
        // booking would reach the malformed window and refuse, so nothing is
        // bookable - the read answers configured=true with an empty list, it does
        // not refuse.
        String modality = uniqueModality();
        seedSlotConfigWindow(modality, 2, 30,
                "[{\"start\":\"08:00:00\",\"end\":\"12:00\"},{\"start\":\"14:00\",\"end\":\"18:00\"}]");
        String tomorrow = java.time.LocalDate.now().plusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/slot-options?date=" + tomorrow + "&modality=" + modality,
                null, fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the dead-end mirror is a read answer, not a refusal: " + response);
        assertTrue(response.path("data").path("configured").asBoolean(),
                "the config is live");
        assertEquals(0, response.path("data").path("slots").size(),
                "nothing is bookable behind a malformed first window - the later valid"
                        + " window is unreachable for the create");
    }

    @Test
    void slotOptionsOffersNothingOnAPastDate() throws Exception {
        // us-slot-options-window-fix task 1.4 (specs/us-station "A past date offers
        // nothing"): the create's future-only guard (预登记时间不能早于当前时间) is
        // part of bookability - a past calendar day offers zero slots.
        String modality = uniqueModality();
        seedSlotConfigWindow(modality, 2, 30, "[{\"start\":\"08:00\",\"end\":\"12:00\"}]");
        String yesterday = java.time.LocalDate.now().minusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/slot-options?date=" + yesterday + "&modality=" + modality,
                null, fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the past-date read answers normally: " + response);
        assertTrue(response.path("data").path("configured").asBoolean(),
                "the config is live");
        assertEquals(0, response.path("data").path("slots").size(),
                "every cell of a past day starts at or before the DB clock");
    }

    @Test
    void slotOptionsSortsAndDeduplicatesAcrossWindows() throws Exception {
        // us-slot-options-window-fix review round 2 (2026-11-26): stored windows can
        // be out-of-order or overlapping - the offered grid is the sorted, deduped
        // union (the web groups by start and keys rows on slot.start).
        String modality = uniqueModality();
        seedSlotConfigWindow(modality, 2, 30,
                "[{\"start\":\"14:00\",\"end\":\"18:00\"},{\"start\":\"08:00\",\"end\":\"12:00\"},"
                + "{\"start\":\"10:00\",\"end\":\"14:00\"}]");
        String tomorrow = java.time.LocalDate.now().plusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        JsonNode slots = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/slot-options?date=" + tomorrow + "&modality=" + modality,
                null, fullPermToken())).path("data").path("slots");
        // 08:00-12:00 ∪ 10:00-14:00 = 08:00..13:30 (12 cells), then 14:00..17:30 (8)
        assertEquals(20, slots.size(),
                "the union of the three windows dedupes the overlapping 10:00-12:00 cells");
        assertEquals("08:00", slots.path(0).path("start").asText(),
                "the grid opens with the earliest window despite its stored position");
        assertEquals("13:30", slots.path(11).path("start").asText(),
                "the overlap tail runs to 13:30 without duplicate cells");
        assertEquals("14:00", slots.path(12).path("start").asText(),
                "the stored-first window's cells sort last");
    }

    @Test
    void slotOptionsCountsCrossMidnightTails() throws Exception {
        // us-slot-options-window-fix task 1.4 (specs/us-station "Cross-midnight cells
        // count their tails"): g=50 puts the last cell's tail on the next day - the
        // tail's bookings count, exactly as the create's [t, t+g) range query does.
        String modality = uniqueModality();
        seedSlotConfigWindow(modality, 5, 50, "[{\"start\":\"00:00\",\"end\":\"23:59\"}]");
        long ts = stamp();
        int uid = STUB_UID_BASE + 821 + (int) (ts % 5000);
        String dayAfter = java.time.LocalDate.now().plusDays(2)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        for (int i = 0; i < 3; i++) {
            jdbcTemplate.update(
                    "INSERT INTO exam_order (accession_no, status, patient_uid, booking_time,"
                    + " registration_type, exam_items, patient_snapshot)"
                    + " VALUES (?, 'REGISTERED', ?, ?::timestamp, 'PRE_REGISTERED',"
                    + " ?::jsonb, ?::jsonb)",
                    "US3-SEED-" + ts + "-" + i, uid + i,
                    dayAfter + " 00:0" + (2 + i) + ":00",
                    "[{\"itemId\":1024,\"itemName\":\"腹部超声\",\"modality\":\"" + modality + "\"}]",
                    "{\"patId\":\"US3-SEED\",\"name\":\"us3跨午夜尾格\"}");
        }
        String tomorrow = java.time.LocalDate.now().plusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        JsonNode slots = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/slot-options?date=" + tomorrow + "&modality=" + modality,
                null, fullPermToken())).path("data").path("slots");
        assertEquals("23:20", slots.path(slots.size() - 1).path("start").asText(),
                "the day's last grid point is 23:20 at g=50");
        assertEquals(3, slots.path(slots.size() - 1).path("booked").asInt(-1),
                "the next-day tail bookings count into the 23:20 cell [23:20, 00:10)");
    }

    // ---------------- Occupancy re-anchor (us-prereg-as-registered: 未取消即占位)

    @Test
    void registeredPreRegistrationOccupiesTheSlotAndCancelledFreesIt() throws Exception {
        String modality = uniqueModality();
        seedSlotConfig(modality, 1); // capacity 1 - a single live row fills the slot
        long ts = stamp();
        int uid = STUB_UID_BASE + 802 + (int) (ts % 5000);
        // a live slot-anchored REGISTERED row in tomorrow's 09:00-09:30 slot - under
        // the NEW occupancy predicate (未取消即占位) it occupies; the retired
        // BOOKED-only count ignored it entirely
        jdbcTemplate.update(
                "INSERT INTO exam_order (accession_no, status, patient_uid, booking_time,"
                + " registration_type, exam_items, patient_snapshot)"
                + " VALUES (?, 'REGISTERED', ?, ?::timestamp, 'PRE_REGISTERED',"
                + " ?::jsonb, ?::jsonb)",
                "US3-SEED-" + ts, uid,
                java.time.LocalDate.now().plusDays(1).atTime(9, 17) + ":00",
                "[{\"itemId\":1024,\"itemName\":\"腹部超声\",\"modality\":\"" + modality + "\"}]",
                "{\"patId\":\"US3-SEED\",\"name\":\"us3占位已登记\"}");
        String tomorrow = java.time.LocalDate.now().plusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));

        // the picker mirrors the SAME predicate: the REGISTERED row books the 09:00 slot
        JsonNode slots = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/slot-options?date=" + tomorrow + "&modality=" + modality,
                null, fullPermToken())).path("data").path("slots");
        assertEquals(1, slots.path(2).path("booked").asInt(-1),
                "the REGISTERED pre-registered row counts against its slot (未取消即占位)");

        // the create refuses the now-full slot
        stubMatchedIdentity(STUB_UID_BASE + 207, "us3占位受试者");
        stubNumber();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3OCC-" + ts + "\","
                + "\"name\":\"us3占位受试者\",\"gender\":2,"
                + "\"bookingTime\":\"" + tomorrowAt(9, 17) + "\","
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"占位项目\","
                + "\"modality\":\"" + modality + "\"}]}";
        JsonNode refused = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("A0400", refused.path("code").asText(),
                "the REGISTERED row occupies - the slot is at capacity: " + refused);
        assertTrue(refused.path("msg").asText().contains("该时段已满"),
                "the capacity token surfaces verbatim: " + refused);

        // flipping the row to CANCELLED frees the slot - the same create now succeeds
        jdbcTemplate.update("UPDATE exam_order SET status = 'CANCELLED' WHERE accession_no = ?",
                "US3-SEED-" + ts);
        JsonNode freed = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", freed.path("code").asText(),
                "a cancelled row no longer occupies - the slot frees: " + freed);
        UsRegistrationFixtures.registerOrder(freed.path("data").path("orderId").asInt(-1));
    }

    // ---------------- Modality reaches the issuer port (number-rule-modality-scope 2.3)

    // ------------- Occupancy scope (us-walkin-exam-anchor: WALK_IN never occupies)

    @Test
    void walkInAnchorNeverOccupiesSlotCapacity() throws Exception {
        // us-walkin-exam-anchor (2026-12-01 fixed-anchor ruling): the walk-in stamps a
        // NON-NULL anchor (the registration moment) - the occupancy count excludes the
        // WALK_IN category, or every today-walk-in would inflate a bookable slot
        String modality = uniqueModality();
        seedSlotConfig(modality, 1); // capacity 1 - a counted row fills the slot
        long ts = stamp();
        int uid = STUB_UID_BASE + 812 + (int) (ts % 5000);
        // a raw WALK_IN row whose anchor (registration moment) sits INSIDE tomorrow's
        // 09:00-09:30 cell - the shape a stamped walk-in carries after the ruling
        jdbcTemplate.update(
                "INSERT INTO exam_order (accession_no, status, patient_uid, booking_time,"
                + " registration_type, exam_items, patient_snapshot)"
                + " VALUES (?, 'REGISTERED', ?, ?::timestamp, 'WALK_IN', ?::jsonb, ?::jsonb)",
                "US3-SEED-" + ts, uid,
                java.time.LocalDate.now().plusDays(1).atTime(9, 10) + ":00",
                "[{\"itemId\":1024,\"itemName\":\"腹部超声\",\"modality\":\"" + modality + "\"}]",
                "{\"patId\":\"US3-SEED\",\"name\":\"us3占位现场种子\"}");

        // the picker mirrors the SAME scope: the walk-in does not book the 09:00 cell
        String tomorrow = java.time.LocalDate.now().plusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        JsonNode slots = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/slot-options?date=" + tomorrow + "&modality=" + modality,
                null, fullPermToken())).path("data").path("slots");
        assertEquals(0, slots.path(2).path("booked").asInt(-1),
                "the WALK_IN row never counts against the slot grid");

        // the create dance excludes it too: the capacity-1 pre-reg at the same cell
        // succeeds against the walk-in's presence
        stubMatchedIdentity(STUB_UID_BASE + 212, "us3占位现场受试者");
        stubNumber();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3OCCW-" + ts + "\","
                + "\"name\":\"us3占位现场受试者\",\"gender\":2,"
                + "\"bookingTime\":\"" + tomorrowAt(9, 17) + "\","
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"占位项目\","
                + "\"modality\":\"" + modality + "\"}]}";
        JsonNode freed = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", freed.path("code").asText(),
                "the walk-in seed must not occupy the slot the create targets: " + freed);
        UsRegistrationFixtures.registerOrder(freed.path("data").path("orderId").asInt(-1));
    }

    // ------------------- Pre-registration create (us-registration-redesign-api 拍板 02-B)

    @Test
    void createPreRegistrationPersistsBookedAndOccupiesTheSlot() throws Exception {
        String modality = uniqueModality();
        seedSlotConfig(modality, 4);
        int stubUid = STUB_UID_BASE + 201;
        String stubAccession = stubNumber();
        when(patientApi.resolveOrRegister(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                PatientResolveOrRegisterResult.builder()
                        .result(PatientResolveOrRegisterResult.RESULT_MATCHED)
                        .identity(PatientIdentityResponse.builder()
                                .patUid(stubUid)
                                .patId("US3-PRE")
                                .name("us3预登记档案")
                                .gender(2)
                                .state("RESOLVED")
                                .build())
                        .build()));

        String bookingTime = tomorrowAt(9, 17);
        String body = "{\"idType\":\"01\",\"idNo\":\"US3PRE-" + stamp() + "\","
                + "\"name\":\"us3预登记档案\",\"gender\":2,"
                + "\"bookingTime\":\"" + bookingTime + "\","
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"预登记项目\","
                + "\"modality\":\"" + modality + "\"}]}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the below-capacity pre-registration must succeed: " + response);
        int orderId = response.path("data").path("orderId").asInt(-1);
        assertTrue(orderId > 0, "the order persists: " + response);
        UsRegistrationFixtures.registerOrder(orderId);
        // us-prereg-as-registered (user ruling 2026-11-24 预约=预登记): a future slot
        // enters REGISTERED as well - the slot anchor records the appointment, not a
        // pending state; the branch stamps PRE_REGISTERED server-side
        assertEquals("REGISTERED", response.path("data").path("status").asText(),
                "a strictly-future booking derives REGISTERED (预登记=已登记)");
        assertEquals("PRE_REGISTERED", response.path("data").path("registrationType").asText(),
                "the pre-registration create echoes registrationType PRE_REGISTERED");
        assertEquals(bookingTime, response.path("data").path("bookingTime").asText(),
                "the result echoes the booking time");
        Map<String, Object> order = jdbcTemplate.queryForMap(
                "SELECT status, booking_time::text AS bt, registration_type::text AS reg_type"
                + " FROM exam_order WHERE id = ?", orderId);
        assertEquals("REGISTERED", order.get("status"),
                "the slot anchor persists with the REGISTERED (预登记) entry");
        assertEquals("PRE_REGISTERED", order.get("reg_type"),
                "the pre-registration row stamps registration_type PRE_REGISTERED");
        assertEquals(bookingTime, order.get("bt"), "the requested booking_time round-trips");

        // the window count grew by one - the NEW occupancy predicate (未取消即占位):
        // live not-cancelled orders in the window occupy, regardless of live stage
        Integer windowCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order WHERE deleted = 0"
                + " AND status NOT IN ('CANCELLED')"
                + " AND booking_time >= ?::timestamp AND booking_time < ?::timestamp"
                + " AND exam_items->0->>'modality' = ?",
                Integer.class, tomorrowAt(9, 0), tomorrowAt(9, 30), modality);
        assertEquals(Integer.valueOf(1), windowCount,
                "the created pre-registered order occupies the resolved slot window");
        assertTrue(stubAccession != null, "the stub number was minted for this run");
    }

    @Test
    void createBodyRegistrationTypeIsIgnoredTheStampIsServerOwned() throws Exception {
        // us-prereg-as-registered task 2.4: the entry category is a SERVER-OWNED stamp -
        // a client body posting registrationType has no effect (the create DTO carries
        // no such property; Boot's mapper drops the unknown field silently)
        String modality = uniqueModality();
        seedSlotConfig(modality, 4);
        int stubUid = STUB_UID_BASE + 206;
        when(patientApi.resolveOrRegister(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                PatientResolveOrRegisterResult.builder()
                        .result(PatientResolveOrRegisterResult.RESULT_MATCHED)
                        .identity(PatientIdentityResponse.builder()
                                .patUid(stubUid)
                                .patId("US3-FORGE")
                                .name("us3伪造类别")
                                .gender(2)
                                .state("RESOLVED")
                                .build())
                        .build()));
        stubNumber();
        // a WALK-IN body (no bookingTime) that FORGES the pre-registered category
        String body = "{\"idType\":\"01\",\"idNo\":\"US3FORGE-" + stamp() + "\","
                + "\"name\":\"us3伪造类别\",\"gender\":2,"
                + "\"registrationType\":\"PRE_REGISTERED\","
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"伪造类别项目\","
                + "\"modality\":\"" + modality + "\"}]}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the forged-category walk-in create still succeeds: " + response);
        int orderId = response.path("data").path("orderId").asInt(-1);
        assertTrue(orderId > 0, "the order persists: " + response);
        UsRegistrationFixtures.registerOrder(orderId);
        assertEquals("WALK_IN", response.path("data").path("registrationType").asText(),
                "the response echoes the SERVER-derived category, not the body's");
        String regType = jdbcTemplate.queryForObject(
                "SELECT registration_type::text FROM exam_order WHERE id = ?",
                String.class, orderId);
        assertEquals("WALK_IN", regType,
                "the forged registrationType never reaches the row - the branch stamps WALK_IN");
    }

    @Test
    void createRefusesPastBookingTimeAndPersistsNothing() throws Exception {
        String modality = uniqueModality();
        seedSlotConfig(modality, 4);
        stubMatchedIdentity(STUB_UID_BASE + 202, "us3过期预登记");
        String stubAccession = stubNumber();
        String past = java.time.LocalDateTime.now().minusSeconds(60)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String body = "{\"idType\":\"01\",\"idNo\":\"US3PAST-" + stamp() + "\","
                + "\"name\":\"us3过期预登记\",\"gender\":2,"
                + "\"bookingTime\":\"" + past + "\","
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"预登记项目\","
                + "\"modality\":\"" + modality + "\"}]}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("A0400", response.path("code").asText(),
                "the past pre-registration refuses: " + response);
        assertTrue(response.path("msg").asText().contains("预登记时间不能早于当前时间"),
                "the D5 past token surfaces verbatim: " + response);
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order WHERE accession_no = ?",
                Integer.class, stubAccession);
        assertEquals(Integer.valueOf(0), rows, "nothing persisted on the refusal");
    }

    @Test
    void createRefusesUnconfiguredModality() throws Exception {
        String modality = uniqueModality(); // NO config row - the fail-closed default
        stubMatchedIdentity(STUB_UID_BASE + 203, "us3未开通预登记");
        String stubAccession = stubNumber();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3UNCONF-" + stamp() + "\","
                + "\"name\":\"us3未开通预登记\",\"gender\":2,"
                + "\"bookingTime\":\"" + tomorrowAt(9, 17) + "\","
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"预登记项目\","
                + "\"modality\":\"" + modality + "\"}]}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("A0400", response.path("code").asText(),
                "the unconfigured modality refuses (opt-in per modality): " + response);
        assertTrue(response.path("msg").asText().contains("该检查类型未开通预登记"),
                "the D5 unconfigured token surfaces verbatim: " + response);
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order WHERE accession_no = ?",
                Integer.class, stubAccession);
        assertEquals(Integer.valueOf(0), rows, "nothing persisted on the refusal");
    }

    @Test
    void createRefusesOutsideTheOpenWindows() throws Exception {
        String modality = uniqueModality();
        seedSlotConfig(modality, 4); // windows 08:00-12:00
        stubMatchedIdentity(STUB_UID_BASE + 204, "us3窗外预登记");
        stubNumber();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3OUTW-" + stamp() + "\","
                + "\"name\":\"us3窗外预登记\",\"gender\":2,"
                + "\"bookingTime\":\"" + tomorrowAt(13, 30) + "\","
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"预登记项目\","
                + "\"modality\":\"" + modality + "\"}]}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("A0400", response.path("code").asText(),
                "the outside-window pre-registration refuses: " + response);
        assertTrue(response.path("msg").asText().contains("不在开台时间窗内"),
                "the D5 window token surfaces verbatim: " + response);
    }

    @Test
    void createRefusesWhenTheSlotIsAtCapacity() throws Exception {
        String modality = uniqueModality();
        seedSlotConfig(modality, 4);
        long ts = stamp();
        int stubUid = STUB_UID_BASE + 205;
        // seed the slot to capacity with REAL live rows (the service's own count
        // predicate reads them - the caller count is not hand-fed)
        for (int i = 0; i < 4; i++) {
            jdbcTemplate.update(
                    "INSERT INTO exam_order (accession_no, status, patient_uid, booking_time,"
                    + " registration_type, exam_items)"
                    + " VALUES (?, 'REGISTERED', ?, ?::timestamp, 'PRE_REGISTERED', ?::jsonb)",
                    "US3-CAP-" + ts + "-" + i, stubUid, tomorrowAt(9, 17),
                    "[{\"itemId\":1024,\"itemName\":\"容量种子\",\"modality\":\"" + modality + "\"}]");
        }
        stubMatchedIdentity(stubUid, "us3满时段预登记");
        stubNumber();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3CAP-" + ts + "\","
                + "\"name\":\"us3满时段预登记\",\"gender\":2,"
                + "\"bookingTime\":\"" + tomorrowAt(9, 17) + "\","
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"预登记项目\","
                + "\"modality\":\"" + modality + "\"}]}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("A0400", response.path("code").asText(),
                "the at-capacity pre-registration refuses: " + response);
        assertTrue(response.path("msg").asText().contains("该时段已满"),
                "the D5 capacity token surfaces verbatim: " + response);
        Integer windowCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order WHERE status = 'REGISTERED' AND deleted = 0"
                + " AND booking_time >= ?::timestamp AND booking_time < ?::timestamp"
                + " AND exam_items->0->>'modality' = ?",
                Integer.class, tomorrowAt(9, 0), tomorrowAt(9, 30), modality);
        assertEquals(Integer.valueOf(4), windowCount,
                "the refused create left no row - the count stays at capacity");
    }

    // the 登记 transition endpoint is REMOVED (registration-order-status-dict-sev task
    // 2.1: the six-state machine has no BOOKED arrival edge - user ruling 2026-11-26);
    // the kernel-refusal-surfaces-verbatim proof rides the re-cancel refusal below

    // ------------------- Workbench query surface (us-registration-redesign-api 拍板 03-B)

    @Test
    void statusMultiSelectComposesWithWideConditions() throws Exception {
        int registeredA = createOrder("us3多选在册甲" + stamp());
        int registeredB = createOrder("us3多选在册乙" + stamp());
        int examId = seedInExamOrder("us3多选检查中" + stamp());

        JsonNode multi = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&status=REGISTERED,CANCELLED",
                null, fullPermToken()));
        assertEquals("200", multi.path("code").asText(), "the multi-select must succeed");
        assertNotNull(findRecordByOrderId(multi, registeredA), "the first REGISTERED matches");
        assertNotNull(findRecordByOrderId(multi, registeredB), "the second REGISTERED matches");
        assertNull(findRecordByOrderId(multi, examId),
                "the IN_EXAM order is OUTSIDE the multi-select set");

        JsonNode union = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&status=REGISTERED,IN_EXAM",
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(union, registeredA), "the union keeps the walk-ins");
        assertNotNull(findRecordByOrderId(union, examId), "the union keeps the exam-stage row");
    }

    @Test
    void snapshotConditionsHitTheJsonbDocument() throws Exception {
        long ts = stamp();
        int stubUid = STUB_UID_BASE + 301;
        stubMatchedIdentity(stubUid, "us3快照条件" + ts);
        stubNumber();
        String cardNo = "US3CARDQ-" + ts;
        String body = "{\"idType\":\"01\",\"idNo\":\"US3SNAP-" + ts + "\","
                + "\"cardNo\":\"" + cardNo + "\","
                + "\"name\":\"us3快照条件" + ts + "\",\"gender\":1,"
                + "\"patientSource\":\"体检\","
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"超声检查\"}]}";
        JsonNode create = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", create.path("code").asText(), "the create must succeed: " + create);
        int orderId = create.path("data").path("orderId").asInt(-1);
        UsRegistrationFixtures.registerOrder(orderId);

        JsonNode byCard = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&cardNo=" + cardNo, null, fullPermToken()));
        assertNotNull(findRecordByOrderId(byCard, orderId),
                "the card-no condition reads the snapshot jsonb (exact)");
        JsonNode byCardMiss = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&cardNo=US3NOPE-" + ts, null, fullPermToken()));
        assertEquals(0, byCardMiss.path("data").path("records").size(),
                "a card-no matching nothing narrows to an EMPTY page (the condition is real)");
        JsonNode byPatId = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&patientId=US3-PREREG", null, fullPermToken()));
        assertNotNull(findRecordByOrderId(byPatId, orderId),
                "the patient-id condition reads the snapshot patId (exact)");
        JsonNode byPatIdMiss = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&patientId=US3-NOPE", null, fullPermToken()));
        assertEquals(0, byPatIdMiss.path("data").path("records").size(),
                "a patient-id matching nothing narrows to an EMPTY page");
        JsonNode bySource = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&patientSource=体检", null, fullPermToken()));
        assertNotNull(findRecordByOrderId(bySource, orderId),
                "the patient-source condition reads the snapshot (exact)");
        JsonNode bySourceMiss = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&patientSource=不存在的来源" + ts,
                null, fullPermToken()));
        assertEquals(0, bySourceMiss.path("data").path("records").size(),
                "a patient-source matching nothing narrows to an EMPTY page");

        // us-order-query-extend-2: the patient-source condition widens to the
        // multi-select IN-set over the snapshot key - any listed source matches; the
        // one-element scalar above IS the wire-compat case
        JsonNode bySourceIn = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&patientSource=门诊,体检",
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(bySourceIn, orderId),
                "the IN-set matches the snapshot source (any listed source)");
        JsonNode bySourceMissSet = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&patientSource=门诊",
                null, fullPermToken()));
        assertNull(findRecordByOrderId(bySourceMissSet, orderId),
                "a non-matching one-element set excludes the order");
        JsonNode bySourceEmpty = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&patientSource=",
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(bySourceEmpty, orderId),
                "an EMPTY patientSource applies no source condition");

        // the meter narrows identically under the source IN-set (the shared builder
        // parity; the marker makes the count exact)
        JsonNode meterSource = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/status-counts?patientName=" + "us3快照条件" + ts
                        + "&patientSource=体检",
                null, fullPermToken()));
        assertEquals(1L, meterSource.path("data").path("REGISTERED").asLong(-1),
                "the meter counts the 体检 order under the source IN-set (parity)");
        JsonNode meterSourceMiss = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/status-counts?patientName=" + "us3快照条件" + ts
                        + "&patientSource=门诊",
                null, fullPermToken()));
        assertEquals(0L, meterSourceMiss.path("data").path("REGISTERED").asLong(-1),
                "the meter narrows to zero under a non-matching source set (parity)");
    }

    @Test
    void examItemNameMatchesFuzzilyAcrossTheJsonbArray() throws Exception {
        long ts = stamp();
        stubMatchedIdentity(STUB_UID_BASE + 302, "us3项目模糊" + ts);
        stubNumber();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3ITEM-" + ts + "\","
                + "\"name\":\"us3项目模糊" + ts + "\",\"gender\":1,"
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"胆囊超声检查\","
                + "\"modality\":\"UR3GALLX\"}]}";
        JsonNode create = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", create.path("code").asText(), "the create must succeed: " + create);
        int orderId = create.path("data").path("orderId").asInt(-1);
        UsRegistrationFixtures.registerOrder(orderId);

        JsonNode byItem = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&examItemName=胆囊", null, fullPermToken()));
        assertNotNull(findRecordByOrderId(byItem, orderId),
                "the item-name fragment matches per-element (itemName contains)");

        JsonNode byFalsePositive = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&examItemName=GALLX", null, fullPermToken()));
        assertNull(findRecordByOrderId(byFalsePositive, orderId),
                "a fragment that only exists in ANOTHER jsonb key (modality) must NOT match");
    }

    @Test
    void applyTimeRangeBoundsTheRegistrationMoment() throws Exception {
        long ts = stamp();
        int orderId = createOrder("us3申请时间" + ts);
        String yesterday = java.time.LocalDate.now().minusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String tomorrow = java.time.LocalDate.now().plusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));

        JsonNode inside = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&applyTimeStart=" + yesterday
                        + " 00:00:00&applyTimeEnd=" + tomorrow + " 00:00:00",
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(inside, orderId),
                "the order created NOW falls inside the range (apply-time = create_time)");

        JsonNode future = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&applyTimeStart=" + tomorrow
                        + " 00:00:00",
                null, fullPermToken()));
        assertNull(findRecordByOrderId(future, orderId),
                "the order is OUTSIDE a future-only range");
    }

    @Test
    void roomConditionFiltersByTheOrdersRoom() throws Exception {
        // us-order-query-extend 拍板 04-A: the 检查室 condition rides the shared wide
        // builder (page + meter); the room_id model landed with us-order-exam-room
        long ts = stamp();
        int orderA = createOrder("us3房间甲" + ts);
        int orderB = createOrder("us3房间乙" + ts);
        // move B to a room no other fixture uses (the QUERY predicate is under test,
        // not the create-time directory validation)
        jdbcTemplate.update("UPDATE exam_order SET room_id = 90999 WHERE id = ?", orderB);

        JsonNode byRoom = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&roomId=90307", null, fullPermToken()));
        assertNotNull(findRecordByOrderId(byRoom, orderA),
                "room A's order matches its own room");
        assertNull(findRecordByOrderId(byRoom, orderB),
                "the moved order is OUTSIDE room A's filter (a wrong-impl query returns it)");

        JsonNode byOtherRoom = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&roomId=90999", null, fullPermToken()));
        assertNotNull(findRecordByOrderId(byOtherRoom, orderB),
                "the moved order matches its own room");

        JsonNode noRoom = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100", null, fullPermToken()));
        assertNotNull(findRecordByOrderId(noRoom, orderA),
                "an absent roomId applies no room condition (A)");
        assertNotNull(findRecordByOrderId(noRoom, orderB),
                "an absent roomId applies no room condition (B)");

        // the meter narrows identically (the shared builder parity)
        JsonNode meter = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/status-counts?roomId=90999", null, fullPermToken()));
        assertEquals(1L, meter.path("data").path("REGISTERED").asLong(-1),
                "the meter counts exactly the 90999 room's live order (parity)");

        // us-order-query-extend-2: the room condition widens to the multi-select IN-set
        // (comma-joined binding) - the scalar queries above ARE the one-element
        // wire-compat case; empty/absent = no filter; null-room rows exclude
        int orderC = createOrder("us3房间丙" + ts);
        int orderD = createOrder("us3房间丁" + ts);
        jdbcTemplate.update("UPDATE exam_order SET room_id = 90778 WHERE id = ?", orderC);
        jdbcTemplate.update("UPDATE exam_order SET room_id = NULL WHERE id = ?", orderD);

        JsonNode inSet = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&roomId=90307,90999",
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(inSet, orderA),
                "the IN-set keeps room A's order");
        assertNotNull(findRecordByOrderId(inSet, orderB),
                "the IN-set keeps room 90999's order");
        assertNull(findRecordByOrderId(inSet, orderC),
                "a room outside the set does not match the IN predicate");
        assertNull(findRecordByOrderId(inSet, orderD),
                "a null-room row is excluded under a non-empty set");

        JsonNode inSetOther = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&roomId=90778,90999",
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(inSetOther, orderC),
                "the IN-set keeps room 90778's order");
        assertNull(findRecordByOrderId(inSetOther, orderA),
                "the IN-set excludes the order outside ITS set");

        JsonNode emptyRoom = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&roomId=", null, fullPermToken()));
        assertNotNull(findRecordByOrderId(emptyRoom, orderD),
                "an EMPTY roomId applies no room condition (the null-room row rides)");

        // the meter narrows identically under the IN-set (the shared builder parity;
        // 90778/90999 are this test's exclusive rooms, so the count is exact)
        JsonNode meterSet = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/status-counts?roomId=90778,90999", null, fullPermToken()));
        assertEquals(2L, meterSet.path("data").path("REGISTERED").asLong(-1),
                "the meter counts exactly the IN-set's live orders (parity)");
    }

    @Test
    void preRegisteredOrderAnchorsItsBookedDay() throws Exception {
        // us-order-query-extend 拍板 05-A: the time range bounds COALESCE(booking_time,
        // create_time) — the pre-2026-11-27 predicate bounded create_time, so a 预登记单
        // vanished from its booked day (v2 拍板⑩ 到日出现在当日列表)
        long ts = stamp();
        String modality = uniqueModality();
        seedSlotConfig(modality, 4);
        stubMatchedIdentity(STUB_UID_BASE + 311, "us3锚点预登" + ts);
        stubNumber();
        String bookingTime = tomorrowAt(9, 17);
        String body = "{\"idType\":\"01\",\"idNo\":\"US3ANCH-" + ts + "\","
                + "\"name\":\"us3锚点预登" + ts + "\",\"gender\":1,"
                + "\"bookingTime\":\"" + bookingTime + "\","
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"锚点项目\","
                + "\"modality\":\"" + modality + "\"}]}";
        JsonNode create = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", create.path("code").asText(),
                "the pre-registration must succeed: " + create);
        int orderId = create.path("data").path("orderId").asInt(-1);
        UsRegistrationFixtures.registerOrder(orderId);

        String tomorrow = bookingTime.substring(0, 10);
        String yesterday = java.time.LocalDate.now().minusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));

        JsonNode bookedDay = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&applyTimeStart=" + tomorrow
                        + " 00:00:00&applyTimeEnd=" + tomorrow + " 23:59:59",
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(bookedDay, orderId),
                "the pre-registered order appears on its BOOKED day (到日出现)");

        JsonNode createdDay = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&applyTimeStart=" + yesterday
                        + " 00:00:00&applyTimeEnd=" + yesterday + " 23:59:59",
                null, fullPermToken()));
        assertNull(findRecordByOrderId(createdDay, orderId),
                "a D1-only range excludes the D2-anchored pre-registration");

        JsonNode meter = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/status-counts?applyTimeStart=" + tomorrow
                        + " 00:00:00&applyTimeEnd=" + tomorrow + " 23:59:59",
                null, fullPermToken()));
        assertTrue(meter.path("data").path("REGISTERED").asLong(0) >= 1,
                "the meter counts the tomorrow arrival under the anchor predicate (parity)");
    }

    @Test
    void createTimeRangeBoundsTheCreationMoment() throws Exception {
        // us-order-query-extend-2: the NEW 登记时间 range bounds create_time - the audit
        // registration moment, independent of the 检查时间 anchor; the meter narrows with it
        long ts = stamp();
        String marker = "us3登记时间" + ts;
        int orderId = createOrderWithArchivedName(marker);
        String yesterday = java.time.LocalDate.now().minusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String tomorrow = java.time.LocalDate.now().plusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));

        JsonNode inside = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&patientName=" + marker
                        + "&createTimeStart=" + yesterday + " 00:00:00"
                        + "&createTimeEnd=" + tomorrow + " 23:59:59",
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(inside, orderId),
                "the order created NOW falls inside the creation-time range");

        JsonNode future = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&patientName=" + marker
                        + "&createTimeStart=" + tomorrow + " 00:00:00",
                null, fullPermToken()));
        assertNull(findRecordByOrderId(future, orderId),
                "the order is OUTSIDE a future-only creation-time range");

        // the meter narrows identically (the shared builder parity; the marker makes
        // the count exact)
        JsonNode meterInside = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/status-counts?patientName=" + marker
                        + "&createTimeStart=" + yesterday + " 00:00:00"
                        + "&createTimeEnd=" + tomorrow + " 23:59:59",
                null, fullPermToken()));
        assertEquals(1L, meterInside.path("data").path("REGISTERED").asLong(-1),
                "the meter counts the order under the matching creation-time range (parity)");
        JsonNode meterFuture = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/status-counts?patientName=" + marker
                        + "&createTimeStart=" + tomorrow + " 00:00:00",
                null, fullPermToken()));
        assertEquals(0L, meterFuture.path("data").path("REGISTERED").asLong(-1),
                "the meter narrows to zero under the future-only range (parity)");
    }

    @Test
    void reportPlaceholdersMatchTruthfullyEmpty() throws Exception {
        // us-order-query-extend-2 (占位定契约): the report params BIND but NO order
        // carries a report source yet - a report condition truthfully matches ZERO rows,
        // never a silent no-op; the predicate swaps onto the real columns with the same
        // param names when the report-workflow proposal lands the source
        long ts = stamp();
        int orderA = createOrderWithArchivedName("us3报告占位甲" + ts);
        createOrderWithArchivedName("us3报告占位乙" + ts);

        // the control: WITHOUT a report param the same row set answers rows
        JsonNode plain = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100", null, fullPermToken()));
        assertTrue(plain.path("data").path("total").asLong(0) >= 2,
                "the control page without a report param carries rows (the fixtures persist)");

        JsonNode byDoc = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&reportDoc=李", null, fullPermToken()));
        assertEquals(0, byDoc.path("data").path("records").size(),
                "a report-doctor condition truthfully matches NOTHING");

        JsonNode byTime = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100"
                        + "&reportTimeStart=2000-01-01 00:00:00"
                        + "&reportTimeEnd=2099-12-31 23:59:59",
                null, fullPermToken()));
        assertEquals(0, byTime.path("data").path("records").size(),
                "a report-time condition truthfully matches NOTHING (even a maximal range)");

        JsonNode composed = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&patientName=us3报告占位甲" + ts
                        + "&reportDoc=x",
                null, fullPermToken()));
        assertEquals(0, composed.path("data").path("records").size(),
                "the report condition AND-composes (over a matching row set: still empty)");

        JsonNode meter = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/status-counts?reportDoc=李", null, fullPermToken()));
        for (String status : new String[]{"REGISTERED", "IN_EXAM", "IN_DIAGNOSIS",
                "COMPLETED", "PRINTED", "CANCELLED"}) {
            assertEquals(0L, meter.path("data").path(status).asLong(-1),
                    "the meter narrows to zero under the report placeholder: " + status);
        }
        assertTrue(orderA > 0, "the fixture order persisted");
    }

    @Test
    void hisApplyTimeRangeCastsTheFreeTextAtDateLevel() throws Exception {
        // us-order-query-extend-2: the 申请时间 range casts the ext apply_time varchar
        // free text at DATE level - the first 10 regex-guarded characters (V5 ruling:
        // no parse policy on the raw column; malformed/blank rows silently exclude, the
        // cast never errors). The param family hisApply* - applyTime* stays the 检查时间
        // anchor's.
        String markerA = "us3申请时间甲" + stamp();
        String markerB = "us3申请时间乙" + stamp();
        String markerC = "us3申请时间丙" + stamp();
        int wellFormed = createOrderWithArchivedNameAndExt(markerA,
                "门诊内科", "李临床", "2026-11-26 14:32:00");
        int malformed = createOrderWithArchivedNameAndExt(markerB,
                "急诊科", "王临床", "not-a-date");
        int blank = createOrderWithArchivedNameAndExt(markerC,
                "健康管理科", "赵体检", "");

        // the wide range answers ONLY the well-formed row - the malformed and blank rows
        // silently exclude (and the 200 envelope proves the cast never errored)
        JsonNode wide = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100"
                        + "&hisApplyTimeStart=2000-01-01 00:00:00"
                        + "&hisApplyTimeEnd=2099-12-31 23:59:59",
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(wide, wellFormed),
                "the well-formed apply_time matches (date-level cast)");
        assertNull(findRecordByOrderId(wide, malformed),
                "a malformed apply_time silently excludes (no SQL error)");
        assertNull(findRecordByOrderId(wide, blank),
                "a blank apply_time silently excludes");

        JsonNode booked = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100"
                        + "&hisApplyTimeStart=2026-11-26 00:00:00"
                        + "&hisApplyTimeEnd=2026-11-26 23:59:59",
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(booked, wellFormed),
                "the well-formed row matches its own day");
        JsonNode otherDay = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100"
                        + "&hisApplyTimeStart=2026-11-27 00:00:00"
                        + "&hisApplyTimeEnd=2026-11-28 23:59:59",
                null, fullPermToken()));
        assertNull(findRecordByOrderId(otherDay, wellFormed),
                "an out-of-range day does not match");

        // a single-ended range binds only its end (the anchor's independence semantics)
        JsonNode startOnly = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100"
                        + "&hisApplyTimeStart=2026-11-26 00:00:00",
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(startOnly, wellFormed),
                "a start-only range still matches the well-formed row");
        JsonNode endOnly = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100"
                        + "&hisApplyTimeEnd=2026-11-26 23:59:59",
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(endOnly, wellFormed),
                "an end-only range still matches the well-formed row (the <= bind)");
        JsonNode endBefore = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100"
                        + "&hisApplyTimeEnd=2026-11-25 23:59:59",
                null, fullPermToken()));
        assertNull(findRecordByOrderId(endBefore, wellFormed),
                "an end BEFORE the row's day does not match");

        // the meter narrows identically (the shared builder parity; the marker makes
        // the count exact)
        JsonNode meter = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/status-counts?patientName=" + markerA
                        + "&hisApplyTimeStart=2000-01-01 00:00:00"
                        + "&hisApplyTimeEnd=2099-12-31 23:59:59",
                null, fullPermToken()));
        assertEquals(1L, meter.path("data").path("REGISTERED").asLong(-1),
                "the meter counts the well-formed row under the range (parity)");
        JsonNode meterOut = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/status-counts?patientName=" + markerA
                        + "&hisApplyTimeStart=2026-11-27 00:00:00"
                        + "&hisApplyTimeEnd=2026-11-28 23:59:59",
                null, fullPermToken()));
        assertEquals(0L, meterOut.path("data").path("REGISTERED").asLong(-1),
                "the meter narrows to zero outside the range (parity)");
    }

    @Test
    void hisApplyTimeCastNeverThrowsOnCalendarInvalidDates() throws Exception {
        // batch-1 review (design D3 round-trip hardening): the bare shape regex admits
        // calendar-invalid dates (2026-13-01, 2026-02-31) whose ::date cast THROWS -
        // an HTTP 500 breaks the delta's "the cast never errors" clause. The hardened
        // shape (to_date is lenient - overflow ROLLS; the to_char round-trip equality
        // rejects every rolled date) makes invalid rows silently exclude and the query
        // answer the 200 envelope
        String markerOk = "us3申请日历甲" + stamp();
        String markerM1 = "us3申请日历乙" + stamp();
        String markerM2 = "us3申请日历丙" + stamp();
        String markerM3 = "us3申请日历丁" + stamp();
        int wellFormed = createOrderWithArchivedNameAndExt(markerOk,
                "门诊内科", "李临床", "2026-11-26 10:00:00");
        int month13 = createOrderWithArchivedNameAndExt(markerM1,
                "急诊科", "王临床", "2026-13-01 10:00:00");
        int feb31 = createOrderWithArchivedNameAndExt(markerM2,
                "健康管理科", "赵体检", "2026-02-31 09:30:00");
        // year 0000: the server's date input rejects it outright ("date/time field
        // value out of range") - a loose \d{4} year segment would let the construction
        // throw, so the guard bounds the year to [1-9]\d{3} (contemporary HIS dates)
        int yearZero = createOrderWithArchivedNameAndExt(markerM3,
                "康复科", "钱康复", "0000-01-01 00:00:00");

        JsonNode wide = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100"
                        + "&hisApplyTimeStart=2000-01-01 00:00:00"
                        + "&hisApplyTimeEnd=2099-12-31 23:59:59",
                null, fullPermToken()));
        assertEquals("200", wide.path("code").asText(),
                "the cast never errors: the range query over calendar-invalid "
                        + "apply_time rows answers the 200 envelope, never 500: " + wide);
        assertNotNull(findRecordByOrderId(wide, wellFormed),
                "the well-formed row still matches");
        assertNull(findRecordByOrderId(wide, month13),
                "2026-13-01 rolls under the lenient cast - the round-trip rejects it "
                        + "(silently excluded)");
        assertNull(findRecordByOrderId(wide, feb31),
                "2026-02-31 rolls under the lenient cast - the round-trip rejects it "
                        + "(silently excluded)");
        assertNull(findRecordByOrderId(wide, yearZero),
                "0000-01-01 never reaches the date construction (the year-bounded "
                        + "guard excludes it like any malformed value)");
    }

    @Test
    void hisApplyOriginFieldsMatchFuzzilyOverTheExtColumns() throws Exception {
        // us-order-query-extend-2: the 申请医生/申请科室 conditions contain-match (LIKE)
        // the ext varchar columns - HIS free text, the patient-name/exam-item precedent
        String markerA = "us3申请医生甲" + stamp();
        String markerB = "us3申请医生乙" + stamp();
        int liOrder = createOrderWithArchivedNameAndExt(markerA,
                "门诊内科", "李临床", "2026-11-26 10:00:00");
        int wangOrder = createOrderWithArchivedNameAndExt(markerB,
                "急诊科", "王临床", "2026-11-26 11:00:00");

        JsonNode byDoctor = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&hisApplyDoctor=李临床",
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(byDoctor, liOrder), "the doctor name matches");
        assertNull(findRecordByOrderId(byDoctor, wangOrder),
                "the other doctor's order stays outside the contains set");

        JsonNode byFragment = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&hisApplyDoctor=李",
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(byFragment, liOrder),
                "a fragment contains-matches (LIKE)");

        JsonNode byDept = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&hisApplyDept=急诊",
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(byDept, wangOrder),
                "the department contains-matches");
        assertNull(findRecordByOrderId(byDept, liOrder),
                "the other department's order stays outside");

        JsonNode absent = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&hisApplyDept=",
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(absent, liOrder),
                "an empty param applies no condition (A)");
        assertNotNull(findRecordByOrderId(absent, wangOrder),
                "an empty param applies no condition (B)");

        // the meter narrows identically (the shared builder parity; the marker makes
        // the count exact)
        JsonNode meterHit = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/status-counts?patientName=" + markerA + "&hisApplyDoctor=李",
                null, fullPermToken()));
        assertEquals(1L, meterHit.path("data").path("REGISTERED").asLong(-1),
                "the meter counts the matching doctor's order (parity)");
        JsonNode meterMiss = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/status-counts?patientName=" + markerA + "&hisApplyDoctor=王",
                null, fullPermToken()));
        assertEquals(0L, meterMiss.path("data").path("REGISTERED").asLong(-1),
                "the meter narrows to zero under the non-matching doctor (parity)");
    }

    @Test
    void pageRowsCarryTheRegistrarDisplayName() throws Exception {
        // us-order-registrar-column task 2.1: the 检查医生 column's data source - the
        // row's create_by uid resolved through ONE batched internal-directory call per
        // page; an unresolvable uid degrades to a null name (the em dash), never a
        // failed page; the meter call stays row-free
        long ts = stamp();
        int orderId = createOrder("us3登记医生" + ts);
        Integer registrarUid = jdbcTemplate.queryForObject(
                "SELECT create_by FROM exam_order WHERE id = ?", Integer.class, orderId);
        when(systemUserApi.listInternalByIds(any()))
                .thenReturn(org.birdbro.common.core.R.ofSuccess(java.util.List.of(
                        org.birdbro.lumen.feign.system.UserInternalSummary.builder()
                                .id(registrarUid).name("登记医生甲" + ts).build())));

        JsonNode page = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100", null, fullPermToken()));
        JsonNode row = findRecordByOrderId(page, orderId);
        assertNotNull(row, "the created order rides the page");
        assertEquals("登记医生甲" + ts, row.path("registrarName").asText(null),
                "the registrar display name rides the page row");
        org.mockito.Mockito.verify(systemUserApi, org.mockito.Mockito.times(1))
                .listInternalByIds(any());

        // the degraded band: an empty directory answer (the fallback shape) leaves the
        // name null - the page NEVER fails on an unresolvable uid
        when(systemUserApi.listInternalByIds(any()))
                .thenReturn(org.birdbro.common.core.R.ofSuccess(java.util.Collections.emptyList()));
        JsonNode degraded = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100", null, fullPermToken()));
        JsonNode degradedRow = findRecordByOrderId(degraded, orderId);
        assertNotNull(degradedRow, "the degraded page still returns the row");
        assertTrue(degradedRow.path("registrarName").isNull(),
                "an unresolvable registrar renders null (the frontend em dash)");
    }

    @Test
    void statusCountsRespectTheFilters() throws Exception {
        String marker = "us3计数" + stamp();
        // the snapshot name is the DELIVERED archive name - the name-filtered half
        // needs archived-name creates (the pageQueryFiltersByStatusAndPatientName lesson)
        createOrderWithArchivedName(marker + "甲");
        createOrderWithArchivedName(marker + "乙");
        int examId = seedInExamOrder(marker + "检");

        JsonNode counts = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/status-counts", null, fullPermToken()));
        assertEquals("200", counts.path("code").asText(),
                "the status-count endpoint must exist: " + counts);
        assertTrue(counts.path("data").path("REGISTERED").asLong(0) >= 2,
                "the walk-ins count under REGISTERED");
        assertTrue(counts.path("data").path("IN_EXAM").asLong(0) >= 1,
                "the seeded exam-stage row counts under IN_EXAM");
        for (String status : new String[]{"IN_DIAGNOSIS", "COMPLETED",
                "PRINTED", "CANCELLED"}) {
            assertTrue(counts.path("data").has(status),
                    "the meter zero-fills every six-state key: missing " + status);
        }

        JsonNode filtered = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/status-counts?patientName=" + marker, null, fullPermToken()));
        assertEquals(2, filtered.path("data").path("REGISTERED").asLong(-1),
                "the counts respect the remaining filters (the name marker narrows to 2)");
        assertEquals(1, filtered.path("data").path("IN_EXAM").asLong(-1),
                "the seeded exam-stage row counts under the same filter");
    }

    @Test
    void railQuickSearchOrMatchesTheIdentityHandles() throws Exception {
        // the rail quick-search (user ruling 2026-11-26): ONE keyword OR-matches
        // name / accession / snapshot patId / cardNo, AND-composed with the rest -
        // the counts ride the same condition (the meter narrows with the search)
        // the snapshot name is the DELIVERED archive name (the pageQueryFiltersByStatusAndPatientName
        // lesson) - the keyword's name half needs archived-name creates
        long kwTs = stamp();
        int byName = createOrderWithArchivedName("us3快搜张三" + kwTs);
        int byAccession = createOrderWithArchivedName("us3快搜李四" + kwTs);

        JsonNode byNameHit = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&keyword=us3快搜张三" + kwTs,
                null, fullPermToken()));
        assertEquals("200", byNameHit.path("code").asText(), "the keyword query must succeed");
        assertNotNull(findRecordByOrderId(byNameHit, byName), "the name hit matches");
        assertNull(findRecordByOrderId(byNameHit, byAccession),
                "the non-matching order stays OUTSIDE the keyword set");

        String accession = jdbcTemplate.queryForObject(
                "SELECT accession_no FROM exam_order WHERE id = ?", String.class, byAccession);
        JsonNode byAccHit = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=100&keyword=" + accession,
                null, fullPermToken()));
        assertNotNull(findRecordByOrderId(byAccHit, byAccession),
                "the accession hit matches (检查号/影像号 ride the accession family)");

        JsonNode counts = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "/status-counts?keyword=us3快搜张三" + kwTs,
                null, fullPermToken()));
        assertTrue(counts.path("data").path("REGISTERED").asLong(0) >= 1,
                "the meter narrows with the keyword: " + counts);
    }

    // ------------------- red-registration stub helpers (us-registration-redesign-api)

    /** Stubs the patient seam to a MATCHED archive identity (the per-test default). */
    private void stubMatchedIdentity(int stubUid, String name) {
        when(patientApi.resolveOrRegister(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                PatientResolveOrRegisterResult.builder()
                        .result(PatientResolveOrRegisterResult.RESULT_MATCHED)
                        .identity(PatientIdentityResponse.builder()
                                .patUid(stubUid)
                                .patId("US3-PREREG")
                                .name(name)
                                .gender(2)
                                .state("RESOLVED")
                                .build())
                        .build()));
    }

    /** Stubs the number seam to one run-unique accession and returns it. */
    private String stubNumber() {
        String accession = STUB_ACCESSION_PREFIX + "PREREG-" + stamp();
        when(numberApi.issue(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                NumberIssueResponse.builder().number(accession).build()));
        return accession;
    }

    /** Live-unique UR3- modality token (the slot-config sweep family). */
    private String uniqueModality() {
        return "UR3" + java.util.UUID.randomUUID().toString().replace("-", "")
                .substring(0, 8);
    }

    /** Seeds one live slot config (granularity 30, morning window 08:00-12:00). */
    private int seedSlotConfig(String modality, int capacity) {
        Integer id = jdbcTemplate.queryForObject(
                "INSERT INTO exam_slot_config (modality, granularity_minutes, slot_capacity,"
                + " open_windows) VALUES (?, 30, ?, ?::jsonb) RETURNING id",
                Integer.class, modality, capacity,
                "[{\"start\":\"08:00\",\"end\":\"12:00\"}]");
        UsRegistrationFixtures.registerSlotConfig(id);
        return id;
    }

    /** Seeds one live slot config with an explicit granularity/window pair
     *  (us-slot-options-window-fix: the window-semantics scenarios). */
    private int seedSlotConfigWindow(String modality, int capacity, int granularity,
            String windowsJson) {
        Integer id = jdbcTemplate.queryForObject(
                "INSERT INTO exam_slot_config (modality, granularity_minutes, slot_capacity,"
                + " open_windows) VALUES (?, ?, ?, ?::jsonb) RETURNING id",
                Integer.class, modality, granularity, capacity, windowsJson);
        UsRegistrationFixtures.registerSlotConfig(id);
        return id;
    }

    /** Seeds one raw IN_EXAM order (a non-REGISTERED live state the create path cannot
     *  produce yet - the per-state counting/multi-select proofs; the US3- prefix +
     *  stub band carry the sweep). */
    private int seedInExamOrder(String name) {
        long ts = stamp();
        int uid = STUB_UID_BASE + 701 + (int) (ts % 5000);
        jdbcTemplate.update(
                "INSERT INTO exam_order (accession_no, status, patient_uid, patient_snapshot)"
                + " VALUES (?, 'IN_EXAM', ?, ?::jsonb)",
                "US3-SEED-" + ts, uid,
                "{\"patId\":\"US3-SEED\",\"name\":\"" + name + "\"}");
        return jdbcTemplate.queryForObject(
                "SELECT id FROM exam_order WHERE accession_no = ?",
                Integer.class, "US3-SEED-" + ts);
    }

    /** A fixed-future wall clock tomorrow morning (inside the seeded window). */
    private static String tomorrowAt(int hour, int minute) {
        return java.time.LocalDate.now().plusDays(1).atTime(hour, minute, 0)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    @Test
    void modalityReachesTheIssuerPortAndPersistsInTheExamItemsJsonb() throws Exception {
        // spec us-station "Modality reaches the issuer port": a create body whose first
        // item reference carries modality US issues the 检查号 family WITH that token
        // (the kernel's EIS-alignment ruling 2026-11-30: 申请单号 and 检查号 are two
        // families - the accession family is 检查号; the lumen-us assertion follows the
        // kernel literal)
        // through the number contract AND stores the item refs with the modality intact
        int stubUid = STUB_UID_BASE + 601;
        when(patientApi.resolveOrRegister(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                PatientResolveOrRegisterResult.builder()
                        .result(PatientResolveOrRegisterResult.RESULT_MATCHED)
                        .identity(PatientIdentityResponse.builder()
                                .patUid(stubUid)
                                .patId("US3-MOD")
                                .name("us3模态档案")
                                .gender(2)
                                .state("RESOLVED")
                                .build())
                        .build()));
        java.util.concurrent.atomic.AtomicReference<NumberIssueRequest> issued =
                new java.util.concurrent.atomic.AtomicReference<>();
        when(numberApi.issue(any())).thenAnswer(inv -> {
            issued.set(inv.getArgument(0));
            return org.birdbro.common.core.R.ofSuccess(NumberIssueResponse.builder()
                    .number(STUB_ACCESSION_PREFIX + "ACCUS1").build());
        });

        long ts = stamp();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3MOD-" + ts + "\","
                + "\"name\":\"us3模态档案\",\"gender\":2,"
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"腹部超声\","
                + "\"modality\":\"US\"}]}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the modality-carrying create must succeed through the real chain: "
                        + response);
        int orderId = response.path("data").path("orderId").asInt(-1);
        assertTrue(orderId > 0, "the order persists: " + response);
        UsRegistrationFixtures.registerOrder(orderId);
        assertEquals(STUB_ACCESSION_PREFIX + "ACCUS1",
                response.path("data").path("accessionNo").asText(),
                "the accession rides the number issued INSIDE the creation path");

        // the port received the family + the first item's token TOGETHER
        NumberIssueRequest request = issued.get();
        assertNotNull(request, "the create path called the number-issue contract");
        assertEquals("检查号", request.getRuleType(),
                "the kernel picks the accession family (the adapter never does; the "
                        + "kernel's EIS-alignment ruling 2026-11-30 renames the accession "
                        + "family 登记号 -> 检查号)");
        assertEquals("US", request.getModality(),
                "the first item's modality token reaches the issuer port verbatim");

        // the exam_items jsonb carries the modality intact
        String stored = jdbcTemplate.queryForObject(
                "SELECT exam_items->0->>'modality' FROM exam_order WHERE id = ?",
                String.class, orderId);
        assertEquals("US", stored,
                "the item reference persists in the exam_items jsonb WITH its modality");

        // the read side renders the token back through the page view (the refs pass
        // through the view untouched)
        JsonNode page = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=50", null, fullPermToken()));
        JsonNode record = findRecordByOrderId(page, orderId);
        assertNotNull(record, "the order renders in the page query");
        assertEquals("US", record.path("examItems").get(0).path("modality").asText(),
                "the page view renders the persisted item modality");
    }

    // --------------------------- Incomplete port result refused (adapter scenarios)

    @Test
    void patUidLessPortResultRefusesAndPersistsNothing() throws Exception {
        when(patientApi.resolveOrRegister(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                PatientResolveOrRegisterResult.builder()
                        .result(PatientResolveOrRegisterResult.RESULT_MATCHED)
                        .identity(PatientIdentityResponse.builder()
                                .patId("US3-NOUNID")
                                .build())
                        .build()));
        String name = "us3拒绝无uid" + stamp();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3NOUNID-" + stamp() + "\","
                + "\"name\":\"" + name + "\",\"roomId\":90307}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("A0400", response.path("code").asText(),
                "the incomplete port result refuses with the house A0400: " + response);
        assertTrue(response.path("msg").asText().contains("pat_uid"),
                "the refusal names the missing linkage key: " + response);
        Long rows = countOrdersByName(name);
        assertEquals(Long.valueOf(0), rows,
                "order creation is refused and NOTHING persists (the acceptance scenario)");
    }

    @Test
    void ambiguousCandidatesRefuseCreationAndPersistNothing() throws Exception {
        when(patientApi.resolveOrRegister(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                PatientResolveOrRegisterResult.builder()
                        .result(PatientResolveOrRegisterResult.RESULT_CANDIDATES)
                        .candidates(java.util.Collections.singletonList(
                                PatientIdentityResponse.builder().patUid(1).build()))
                        .build()));
        String name = "us3拒绝候选" + stamp();
        String body = "{\"name\":\"" + name + "\",\"phone\":\"13900000999\",\"roomId\":90307}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("A0400", response.path("code").asText(),
                "an ambiguous candidate list is never an order linkage: " + response);
        assertEquals(Long.valueOf(0), countOrdersByName(name),
                "nothing persists on the refusal path");
    }

    // --------------------------------------- transitions (cancel)

    @Test
    void illegalTransitionRefusalSurfacesKernelMessageVerbatim() throws Exception {
        // cancel a live order (legal), then re-cancel - the state machine's exact
        // refusal shape the spec pins verbatim; the 登记 endpoint is REMOVED
        // (registration-order-status-dict-sev task 2.1: the six-state machine has no
        // BOOKED arrival edge), so the re-cancel is the surviving illegal-jump surface
        int orderId = createOrder("us3非法迁移" + stamp());
        JsonNode cancel = parse(exchangeJson(HttpMethod.POST,
                ORDERS_URL + "/" + orderId + "/cancel",
                "{\"reason\":\"us3先取消\"}", fullPermToken()));
        assertEquals("CANCELLED", cancel.path("data").asText(),
                "the cancel lands CANCELLED (the single landing): " + cancel);

        JsonNode response = parse(exchangeJson(HttpMethod.POST,
                ORDERS_URL + "/" + orderId + "/cancel",
                "{\"reason\":\"us3再取消\"}", fullPermToken()));
        assertEquals("A0400", response.path("code").asText(),
                "the kernel refusal must surface verbatim: " + response);
        // the house BusinessException envelope prefixes the enum text (the B2 A0715
        // discipline): the kernel's own message rides VERBATIM inside it - no masking,
        // no rewriting
        assertTrue(response.path("msg").asText()
                        .contains("非法状态迁移: CANCELLED → CANCELLED"),
                "the refusal message is the KERNEL's own, verbatim inside the house "
                        + "envelope shape: " + response);
        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("CANCELLED", status,
                "the stored status stays UNCHANGED after the refusal");
    }

    @Test
    void cancelLandsTheSingleCancelledStateWithTheReasonStored() throws Exception {
        // REGISTERED -> CANCELLED with the reason stored (the six-state machine has ONE
        // cancel landing - user ruling 2026-11-26; the former BOOKED ->
        // BOOKING_CANCELLED branch is removed with its dead vocabulary)
        int registeredId = createOrder("us3取消在册" + stamp());
        JsonNode registeredCancel = parse(exchangeJson(HttpMethod.POST,
                ORDERS_URL + "/" + registeredId + "/cancel",
                "{\"reason\":\"us3取消原因-在册\"}", fullPermToken()));
        assertEquals("CANCELLED", registeredCancel.path("data").asText(),
                "the cancel lands CANCELLED: " + registeredCancel);
        String registeredReason = jdbcTemplate.queryForObject(
                "SELECT cancel_reason FROM exam_order WHERE id = ?", String.class, registeredId);
        assertEquals("us3取消原因-在册", registeredReason, "the reason is stored on the branch");

        // the PRE-REGISTERED order (PRE_REGISTERED stamp) cancels -> CANCELLED too - the
        // same single landing for every live state (us-prereg-as-registered)
        String preRegModality = uniqueModality();
        seedSlotConfig(preRegModality, 4);
        stubNumber();
        long cancelTs = stamp();
        String preRegBody = "{\"idType\":\"01\",\"idNo\":\"US3PREREGCANCEL-" + cancelTs + "\","
                + "\"name\":\"us3取消预登记" + cancelTs + "\",\"gender\":1,"
                + "\"bookingTime\":\"" + tomorrowAt(10, 30) + "\","
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"预登记取消项目\","
                + "\"modality\":\"" + preRegModality + "\"}]}";
        JsonNode preRegCreate = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, preRegBody,
                fullPermToken()));
        assertEquals("200", preRegCreate.path("code").asText(),
                "the pre-registration create must succeed: " + preRegCreate);
        int preRegId = preRegCreate.path("data").path("orderId").asInt(-1);
        assertTrue(preRegId > 0, "the pre-registration persists");
        assertEquals("REGISTERED", preRegCreate.path("data").path("status").asText(),
                "the pre-registration enters REGISTERED (预登记=已登记)");
        UsRegistrationFixtures.registerOrder(preRegId);
        JsonNode preRegCancel = parse(exchangeJson(HttpMethod.POST,
                ORDERS_URL + "/" + preRegId + "/cancel",
                "{\"reason\":\"us3取消原因-预登记\"}", fullPermToken()));
        assertEquals("CANCELLED", preRegCancel.path("data").asText(),
                "cancelling the pre-registered order lands CANCELLED (the single landing): "
                        + preRegCancel);
        String preRegReason = jdbcTemplate.queryForObject(
                "SELECT cancel_reason FROM exam_order WHERE id = ?", String.class, preRegId);
        assertEquals("us3取消原因-预登记", preRegReason, "the reason is stored on the branch");
    }

    // --------------------------------- ext round-trip through the page query

    @Test
    void extRoundTripsThroughThePageQuery() throws Exception {
        // a FIXED archive identity so the snapshot-name assertion is deterministic (the
        // DELIVERED archive fields are the snapshot's base - the create body's name
        // only fills a gap)
        when(patientApi.resolveOrRegister(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                PatientResolveOrRegisterResult.builder()
                        .result(PatientResolveOrRegisterResult.RESULT_MATCHED)
                        .identity(PatientIdentityResponse.builder()
                                .patUid(STUB_UID_BASE + 401)
                                .patId("US3-EXT")
                                .name("us3ext档案")
                                .gender(2)
                                .state("RESOLVED")
                                .build())
                        .build()));
        int withExtId = createOrderWithExt("us3ext档案",
                "孕14周", 14, "us3 ext 往返");
        int withoutExtId = createOrder("us3无ext" + stamp());

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=50", null, fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the page query must succeed: " + response);
        assertTrue(response.path("data").path("total").asInt(0) >= 2,
                "both created orders are in the page");

        JsonNode withExt = findRecordByOrderId(response, withExtId);
        assertNotNull(withExt, "the ext-carrying order renders in the page");
        assertEquals("孕14周", withExt.path("pregnancyStatus").asText(),
                "the query path returns the persisted pregnancy status");
        assertEquals(14, withExt.path("gestationalWeeks").asInt(-1),
                "the query path returns the persisted gestational weeks");
        assertEquals("us3 ext 往返", withExt.path("note").asText(),
                "the query path returns the persisted note");
        // us-apply-info-sev: the HIS origin trio flattens onto the view like the rest of ext
        assertEquals("门诊内科", withExt.path("applyDept").asText(),
                "the query path returns the persisted apply department");
        assertEquals("李临床", withExt.path("applyDoctor").asText(),
                "the query path returns the persisted apply doctor");
        assertEquals("2026-11-24 08:30:00", withExt.path("applyTime").asText(),
                "the query path returns the raw-text apply-time stamp");
        assertEquals("HIS-DEP-01", withExt.path("applyDeptId").asText(),
                "the query path returns the reserved department id anchor");
        assertEquals("HIS-DOC-07", withExt.path("applyDoctorId").asText(),
                "the query path returns the reserved doctor id anchor");
        assertEquals("us3ext档案", withExt.path("patientSnapshot").path("name").asText(),
                "the page carries the patient identity from the jsonb snapshot (the "
                        + "delivered archive fields win)");
        assertEquals("US3-EXT", withExt.path("patientSnapshot").path("patId").asText(),
                "the snapshot carries the delivered pat_id");
        assertTrue(withExt.path("accessionNo").asText("").startsWith(STUB_ACCESSION_PREFIX),
                "the page carries the accession");
        // us-prereg-as-registered: the page rows carry the operator stamps (登记时间/
        // 登记人 = the create stamps for BOTH kinds) and the server-stamped category
        assertTrue(withExt.path("createBy").asInt(-1) > 0,
                "the page row carries createBy (登记人 = the create operator)");
        assertFalse(withExt.path("createTime").isNull(), "the page row carries createTime");
        assertEquals("WALK_IN", withExt.path("registrationType").asText(),
                "the walk-in page row stamps registrationType WALK_IN");

        JsonNode withoutExt = findRecordByOrderId(response, withoutExtId);
        assertNotNull(withoutExt, "the ext-less order renders in the page");
        assertTrue(withoutExt.path("pregnancyStatus").isNull(),
                "an order without an ext row carries null ext fields (the 1:1 table "
                        + "exists only for orders that carry US fields)");
        assertTrue(withoutExt.path("applyDept").isNull(),
                "the ext-less order also carries null apply-origin fields");
        assertEquals("WALK_IN", withoutExt.path("registrationType").asText(),
                "the category stamp rides the document, ext row or not");
    }

    @Test
    void pageQueryFiltersByStatusAndPatientName() throws Exception {
        // the snapshot name is the DELIVERED archive name, so each create re-stubs the
        // archive identity to the name the order is meant to carry (the jsonb filter
        // then matches what the list renders)
        int orderId = createOrderWithArchivedName("us3过滤目标" + stamp());
        createOrderWithArchivedName("us3过滤无关" + stamp());

        JsonNode byName = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=50&patientName=" + "us3过滤目标",
                null, fullPermToken()));
        assertEquals("200", byName.path("code").asText(), "the name filter must succeed");
        assertEquals(1, byName.path("data").path("records").size(),
                "the jsonb name filter narrows to the target order: " + byName);
        assertEquals(orderId, byName.path("data").path("records").get(0).path("orderId").asInt(-1),
                "the filtered record is the target order");

        JsonNode byStatus = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=50&status=REGISTERED", null, fullPermToken()));
        assertEquals("200", byStatus.path("code").asText(), "the status filter must succeed");
        for (JsonNode record : byStatus.path("data").path("records")) {
            assertEquals("REGISTERED", record.path("status").asText(),
                    "every filtered record is REGISTERED (the derived walk-in entry)");
        }
    }

    @Test
    void extInsertFailureRollsTheWholeRegistrationBack() throws Exception {
        // the hook contract's defining property (kernel task 7.1): ANY hook exception
        // propagates INSIDE the registration transaction - the whole registration rolls
        // back, so no order row can survive a failed extension insert (no partial
        // order). pregnancy_status is varchar(16): 17+ chars dies at the DB level.
        String name = "us3回滚" + stamp();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3ROLL-" + stamp() + "\","
                + "\"name\":\"" + name + "\",\"gender\":2,"
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"超声产检\"}],"
                + "\"ext\":{\"pregnancyStatus\":\"孕17周溢出长度测试ABCDEFJKLMNOPQR\","
                + "\"gestationalWeeks\":17}}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("500", response.path("code").asText(),
                "the DB-level ext failure surfaces as the house 500 envelope: " + response);
        assertEquals(Long.valueOf(0), countOrdersByName(name),
                "NO order row may survive the failed ext insert (the hook runs INSIDE "
                        + "the registration transaction)");
        Integer extRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM us_registration_ext WHERE order_id IN ("
                        + "SELECT id FROM exam_order WHERE patient_snapshot->>'name' = ?)",
                Integer.class, name);
        assertEquals(Integer.valueOf(0), extRows,
                "no ext row survives either (the order never persisted)");
    }

    // --------------------- B3-review Minor-1 rider: ext audit fields are server-owned

    @Test
    void extAuditFieldsAreServerOwnedNeverClientBindable() throws Exception {
        // the ext block binds the client body 1:1 (kept by design) - but the audit
        // columns are SERVER-OWNED: a client-posted deleted=1 must never persist (the
        // row would arrive soft-deleted), and create/update stamps belong to the
        // meta-fill + DB defaults, never the body
        when(patientApi.resolveOrRegister(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                PatientResolveOrRegisterResult.builder()
                        .result(PatientResolveOrRegisterResult.RESULT_MATCHED)
                        .identity(PatientIdentityResponse.builder()
                                .patUid(STUB_UID_BASE + 701)
                                .patId("US3-EXTAUDIT")
                                .name("us3ext审计档案")
                                .gender(2)
                                .state("RESOLVED")
                                .build())
                        .build()));
        String body = "{\"idType\":\"01\",\"idNo\":\"US3EXTAUDIT-" + stamp() + "\","
                + "\"name\":\"us3ext审计档案\",\"gender\":2,"
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"超声产检\"}],"
                + "\"ext\":{\"pregnancyStatus\":\"孕8周\",\"gestationalWeeks\":8,"
                + "\"note\":\"us3 ext 审计\","
                + "\"deleted\":1,\"createBy\":999,\"updateBy\":999,"
                + "\"createTime\":\"2001-01-01 00:00:00\","
                + "\"updateTime\":\"2001-01-01 00:00:00\"}}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the create must succeed through the real chain: " + response);
        int orderId = response.path("data").path("orderId").asInt(-1);
        assertTrue(orderId > 0, "the order persists: " + response);
        UsRegistrationFixtures.registerOrder(orderId);

        Map<String, Object> ext = jdbcTemplate.queryForMap(
                "SELECT deleted, create_by, update_by, create_time FROM us_registration_ext "
                        + "WHERE order_id = ?", orderId);
        assertEquals(0, ((Number) ext.get("deleted")).intValue(),
                "a client-posted deleted=1 must NOT persist - deleted is server-owned");
        assertEquals(runUserId().intValue(), ((Number) ext.get("create_by")).intValue(),
                "create_by is the meta-fill's acting user, never the body's 999");
        assertNull(ext.get("update_by"),
                "update_by stays unset on INSERT (the house insertFill fills only "
                        + "create_by; the body's 999 must never persist)");
        assertNotEquals(Timestamp.valueOf("2001-01-01 00:00:00"), ext.get("create_time"),
                "create_time is the DB default (now), never the client body's stamp");
    }

    // ------------------------------- resolve passthrough (three outcomes)

    @Test
    void resolvePassthroughSurfacesExactCandidatesAndNoneWithoutSideEffect() throws Exception {
        long ts = stamp();
        int stubUid = STUB_UID_BASE + 201;

        // exact: the exact-match identity returns with no side effect
        when(patientApi.lookup(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                PatientLookupResult.builder()
                        .result(PatientLookupResult.RESULT_MATCHED)
                        .identity(PatientIdentityResponse.builder()
                                .patUid(stubUid)
                                .patId("US3-RESOLVE")
                                .name("us3解析精确" + ts)
                                .idType("01")
                                .idNo("US3RES-" + ts)
                                .build())
                        .build()));
        JsonNode exact = parse(exchangeJson(HttpMethod.POST, RESOLVE_URL,
                "{\"idType\":\"01\",\"idNo\":\"US3RES-" + ts + "\"}", fullPermToken()));
        assertEquals("200", exact.path("code").asText(),
                "the passthrough must succeed: " + exact);
        assertEquals("MATCHED", exact.path("data").path("result").asText(),
                "the exact-match identity returns: " + exact);
        assertEquals(stubUid, exact.path("data").path("identity").path("patUid").asInt(-1),
                "the identity carries the archive's pat_uid");

        // candidates: the soft-match candidate list returns, never an error
        when(patientApi.lookup(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                PatientLookupResult.builder()
                        .result(PatientLookupResult.RESULT_CANDIDATES)
                        .candidates(java.util.Arrays.asList(
                                PatientIdentityResponse.builder().patUid(stubUid + 1).build(),
                                PatientIdentityResponse.builder().patUid(stubUid + 2).build()))
                        .build()));
        JsonNode candidates = parse(exchangeJson(HttpMethod.POST, RESOLVE_URL,
                "{\"name\":\"us3解析候选\",\"phone\":\"13900000201\"}", fullPermToken()));
        assertEquals("CANDIDATES", candidates.path("data").path("result").asText(),
                "the soft-match candidate list returns: " + candidates);
        assertEquals(2, candidates.path("data").path("candidates").size(),
                "both candidates ride the list");

        // none: the empty result returns - and NOTHING was created anywhere
        when(patientApi.lookup(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                PatientLookupResult.builder()
                        .result(PatientLookupResult.RESULT_NONE)
                        .build()));
        JsonNode none = parse(exchangeJson(HttpMethod.POST, RESOLVE_URL,
                "{\"idType\":\"01\",\"idNo\":\"US3NOHIT-" + ts + "\"}", fullPermToken()));
        assertEquals("NONE", none.path("data").path("result").asText(),
                "the empty result returns as NONE: " + none);
        assertTrue(none.path("data").path("identity").isNull(),
                "NONE carries no identity");

        // the passthrough NEVER writes: the stub band holds no orders after three calls
        Long bandOrders = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order WHERE patient_uid >= ? AND patient_uid < ?",
                Long.class, STUB_UID_BASE + 201, STUB_UID_BASE + 210);
        assertEquals(Long.valueOf(0), bandOrders,
                "the resolve passthrough must have NO side effect on any outcome");
    }

    // --------------------------------------------- perm gates (us:order:*)

    @Test
    void permGatesRefuseTokenlessAndPermlessCallers() throws Exception {
        String name = "us3权限拒绝" + stamp();
        String body = "{\"name\":\"" + name + "\"}";

        // tokenless -> the entry point's 203 envelope
        JsonNode tokenlessCreate = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body, null));
        assertEquals("203", tokenlessCreate.path("code").asText(),
                "a tokenless create answers the entry point's 203: " + tokenlessCreate);
        JsonNode tokenlessPage = parse(exchangeJson(HttpMethod.GET,
                ORDERS_URL + "?pageNum=1&pageSize=10", null, null));
        assertEquals("203", tokenlessPage.path("code").asText(),
                "a tokenless page query answers the entry point's 203");

        // authenticated but perm-less -> the A0301 deny envelope, nothing written
        JsonNode denied = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body, noPermToken()));
        assertEquals("A0301", denied.path("code").asText(),
                "an authenticated perm-less caller is denied A0301: " + denied);
        assertEquals(Long.valueOf(0), countOrdersByName(name),
                "the denied create must have written nothing");

        // the resolve passthrough rides us:order:create (the spec's gate) - perm-less refused
        JsonNode resolveDenied = parse(exchangeJson(HttpMethod.POST, RESOLVE_URL,
                "{\"name\":\"us3解析拒权\"}", noPermToken()));
        assertEquals("A0301", resolveDenied.path("code").asText(),
                "the resolve passthrough is gated us:order:create: " + resolveDenied);
    }

    // ---------------------------------------------------------------- helpers

    /** Creates one live (REGISTERED) order whose archive identity carries the given name. */
    private int createOrderWithArchivedName(String name) throws Exception {
        when(patientApi.resolveOrRegister(any())).thenReturn(org.birdbro.common.core.R.ofSuccess(
                PatientResolveOrRegisterResult.builder()
                        .result(PatientResolveOrRegisterResult.RESULT_MATCHED)
                        .identity(PatientIdentityResponse.builder()
                                .patUid(STUB_UID_BASE + 501 + Math.abs(name.hashCode()) % 500)
                                .patId("US3-FILTER")
                                .name(name)
                                .gender(1)
                                .state("RESOLVED")
                                .build())
                        .build()));
        return createOrder(name);
    }

    /** Creates one live (REGISTERED) order through the real route (default seam stubs). */
    private int createOrder(String name) throws Exception {
        long ts = stamp();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3ORDER-" + ts + "\","
                + "\"name\":\"" + name + "\",\"gender\":1,\"phone\":\"139" + (ts % 1000000000)
                + "\",\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"腹部超声\"}]}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the create helper must succeed: " + response);
        int orderId = response.path("data").path("orderId").asInt(-1);
        assertTrue(orderId > 0, "the create helper returns the order id: " + response);
        UsRegistrationFixtures.registerOrder(orderId);
        return orderId;
    }

    /** Creates one BOOKED order with a full US ext block through the real route. */
    private int createOrderWithExt(String name, String pregnancyStatus,
            int gestationalWeeks, String note) throws Exception {
        long ts = stamp();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3EXT-" + ts + "\","
                + "\"name\":\"" + name + "\",\"gender\":2,"
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"超声产检\"}],"
                + "\"ext\":{\"pregnancyStatus\":\"" + pregnancyStatus + "\","
                + "\"gestationalWeeks\":" + gestationalWeeks + ",\"note\":\"" + note + "\","
                + "\"applyDept\":\"门诊内科\",\"applyDoctor\":\"李临床\","
                + "\"applyTime\":\"2026-11-24 08:30:00\","
                + "\"applyDeptId\":\"HIS-DEP-01\",\"applyDoctorId\":\"HIS-DOC-07\"}}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the ext create helper must succeed: " + response);
        int orderId = response.path("data").path("orderId").asInt(-1);
        assertTrue(orderId > 0, "the ext create helper returns the order id");
        UsRegistrationFixtures.registerOrder(orderId);
        return orderId;
    }

    /** Creates one REGISTERED order whose DELIVERED archive name is the given marker
     *  and whose ext row carries the given raw HIS-origin fields (apply_time rides as
     *  entered - varchar(19) free text, no parse policy; us-order-query-extend-2
     *  seeding shape). */
    private int createOrderWithArchivedNameAndExt(String name, String applyDept,
            String applyDoctor, String applyTime) throws Exception {
        when(patientApi.resolveOrRegister(any())).thenReturn(
                org.birdbro.common.core.R.ofSuccess(
                        PatientResolveOrRegisterResult.builder()
                                .result(PatientResolveOrRegisterResult.RESULT_MATCHED)
                                .identity(PatientIdentityResponse.builder()
                                        .patUid(STUB_UID_BASE + 601
                                                + Math.abs(name.hashCode()) % 500)
                                        .patId("US3-APPLY")
                                        .name(name)
                                        .gender(1)
                                        .state("RESOLVED")
                                        .build())
                                .build()));
        long ts = stamp();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3APPLY-" + ts + "\","
                + "\"name\":\"" + name + "\",\"gender\":1,"
                + "\"roomId\":90307,\"examItems\":[{\"itemId\":1024,\"itemName\":\"申请单项目\"}],"
                + "\"ext\":{\"applyDept\":\"" + applyDept + "\","
                + "\"applyDoctor\":\"" + applyDoctor + "\","
                + "\"applyTime\":\"" + applyTime + "\"}}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the archived-name ext create must succeed: " + response);
        int orderId = response.path("data").path("orderId").asInt(-1);
        assertTrue(orderId > 0, "the archived-name ext create returns the order id");
        UsRegistrationFixtures.registerOrder(orderId);
        return orderId;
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

    private Long countOrdersByName(String name) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order WHERE patient_snapshot->>'name' = ?",
                Long.class, name);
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
