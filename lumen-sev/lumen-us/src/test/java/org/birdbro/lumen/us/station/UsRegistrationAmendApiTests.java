package org.birdbro.lumen.us;

import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;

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

import org.birdbro.common.core.R;
import org.birdbro.lumen.feign.system.RoomDetailDto;
import org.birdbro.lumen.feign.system.RoomSummaryDto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * The registration-order amendment surface proof (us-order-edit-sev tasks 2.1/2.2;
 * spec delta us-station ADDED "Registration Order Amendment" - the WHEN/THEN scenarios
 * ARE the acceptance gate), REAL HTTP through the test-server bootstrap under the REAL
 * security chain: the desk's full-replace edit of a REGISTERED order (items with
 * modality tokens, the room anchor validated like creation, the slot anchor with the
 * create's capacity dance and the occupancy count EXCLUDING the amended order itself,
 * the emergency flag, the US ext block updated 1:1 inside the same transaction) and the
 * refreshed view row back. The kernel's own refusals (仅已登记/诊断中状态可修改 /
 * 检查项目不能为空 / the slot family) surface VERBATIM with nothing persisted; the
 * body carries NO identity fields - posted identity keys change nothing; the perm gate
 * is {@code us:order:update} (the retired 登记 F-node, seeded - no menu migration).
 *
 * <p>The counterparties are stubbed at the Feign seam ({@code UsIntegrationTestBase}'s
 * {@code @MockBean} - design D8); the DB, the security chain, and the kernel services
 * are all REAL. Fixtures hard-DELETE on the stub band + the {@code us3}/{@code US3-}
 * markers (user ruling 2026-11-07) - the SAME families the registration fixtures sweep,
 * no new prefix.</p>
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UsRegistrationAmendApiTests extends UsApiTestBase {

    private static final String ORDERS_URL = "/api/v1/us/orders";
    /** The room id the base stub answers as a valid 307 room (the create fixture stamp). */
    private static final int ROOM_ID = 90307;
    /** A second valid room for the amend's room replacement. */
    private static final int OTHER_ROOM_ID = 90308;
    private static final String OTHER_ROOM_NAME = "308 诊室";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Jackson mapper resolved lazily (the sibling suites' pattern). */
    private com.fasterxml.jackson.databind.ObjectMapper mapper;

    @BeforeEach
    void sweepAndPrepare() {
        UsRegistrationFixtures.sweep(jdbcTemplate);
        // the room directory answers BOTH fixture rooms as valid 307 rooms; the page's
        // read-time name join sees the second room's name (the amend response joins it)
        when(systemRoomApi.getInternalRoom(any())).thenAnswer(inv -> R.ofSuccess(
                RoomDetailDto.builder()
                        .id(inv.getArgument(0))
                        .oid(885000).did(307).name("307 诊室").enable(1)
                        .build()));
        when(systemRoomApi.listInternal(any())).thenReturn(R.ofSuccess(java.util.Arrays.asList(
                RoomSummaryDto.builder().id(ROOM_ID).name("307 诊室").build(),
                RoomSummaryDto.builder().id(OTHER_ROOM_ID).name(OTHER_ROOM_NAME).build())));
    }

    @AfterAll
    void sweepAfterClass() {
        UsRegistrationFixtures.sweep(jdbcTemplate);
    }

    // ------------------- Scenario: the desk amends a REGISTERED order

    @Test
    void amendUpdatesFactsExtOneToOneAndReturnsTheRefreshedView() throws Exception {
        // a PRE_REGISTERED order (the create route, real kernel chain) with an ext row
        String modality = uniqueModality();
        seedSlotConfig(modality, 4);
        int orderId = createPreRegisteredOrder("us3改单在册", modality, tomorrowAt(9, 17));

        String body = new AmendBodyBuilder()
                .items(new String[]{"{\"itemId\":2048,\"itemName\":\"超声复查\","
                        + "\"modality\":\"" + modality + "\"}"})
                .roomId(OTHER_ROOM_ID)
                .bookingTime(tomorrowAt(10, 30))
                .emgFlag(1)
                .ext("{\"pregnancyStatus\":\"孕16周\",\"gestationalWeeks\":16,"
                        + "\"note\":\"us3 amend 备注\",\"applyDept\":\"门诊外科\","
                        + "\"applyDoctor\":\"王临床\",\"applyTime\":\"2026-11-27 10:00:00\","
                        + "\"applyDeptId\":\"HIS-DEP-02\",\"applyDoctorId\":\"HIS-DOC-09\"}")
                .build();

        JsonNode response = parse(exchangeJson(HttpMethod.PUT,
                ORDERS_URL + "/" + orderId, body, fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the amend must succeed through the real chain: " + response);

        // the response IS the refreshed view row (existing fields, all current)
        JsonNode view = response.path("data");
        assertEquals(orderId, view.path("orderId").asInt(-1), "the view row carries the id");
        assertEquals("REGISTERED", view.path("status").asText(),
                "the amendment never moves the status column");
        assertEquals("PRE_REGISTERED", view.path("registrationType").asText(),
                "a strictly-future final booking time keeps the pre-registered category");
        assertEquals(tomorrowAt(10, 30), view.path("bookingTime").asText(),
                "the view echoes the new slot anchor");
        assertEquals(OTHER_ROOM_ID, view.path("roomId").asInt(-1),
                "the view echoes the new room anchor");
        assertEquals(OTHER_ROOM_NAME, view.path("roomName").asText(null),
                "the view joins roomName at read time (the create page's builder path)");
        assertEquals(1, view.path("emgFlag").asInt(-1), "the view echoes the emergency flag");
        assertEquals("超声复查", view.path("examItems").get(0).path("itemName").asText(),
                "the view carries the FULL replacement item list");
        assertEquals(modality, view.path("examItems").get(0).path("modality").asText(),
                "the item reference keeps its modality token verbatim");
        assertEquals("孕16周", view.path("pregnancyStatus").asText(),
                "the view reflects the new ext values");
        assertEquals("us3 amend 备注", view.path("note").asText(),
                "the view reflects the new ext note");
        assertEquals("门诊外科", view.path("applyDept").asText(),
                "the view reflects the new HIS apply trio");
        assertTrue(view.path("patientUid").asInt(-1) > 0,
                "the view still carries the untouched patient reference");

        // the order document: the desk-owned facts replaced, identity untouched
        Map<String, Object> order = jdbcTemplate.queryForMap(
                "SELECT status, booking_time::text AS bt, room_id, emg_flag,"
                        + " registration_type::text AS reg_type, patient_uid,"
                        + " patient_snapshot->>'name' AS snap_name"
                        + " FROM exam_order WHERE id = ?", orderId);
        assertEquals("REGISTERED", order.get("status"), "the status stays REGISTERED");
        assertEquals("PRE_REGISTERED", order.get("reg_type"), "the category re-derives");
        assertEquals(tomorrowAt(10, 30), order.get("bt"), "the slot anchor persists");
        assertEquals(OTHER_ROOM_ID, ((Number) order.get("room_id")).intValue(),
                "the room anchor persists");
        assertEquals(1, ((Number) order.get("emg_flag")).intValue(),
                "the emergency flag persists");
        String storedModality = jdbcTemplate.queryForObject(
                "SELECT exam_items->0->>'modality' FROM exam_order WHERE id = ?",
                String.class, orderId);
        assertEquals(modality, storedModality, "the stored item keeps its modality token");
        assertNotEquals("改名未遂", order.get("snap_name"),
                "the snapshot name is unreachable from the amend surface");

        // the ext row updated 1:1 INSIDE the same transaction (audit server-owned)
        Map<String, Object> ext = jdbcTemplate.queryForMap(
                "SELECT pregnancy_status, gestational_weeks, note, apply_dept, apply_doctor,"
                        + " apply_time, apply_dept_id, apply_doctor_id, update_by"
                        + " FROM us_registration_ext WHERE order_id = ?", orderId);
        assertEquals("孕16周", ext.get("pregnancy_status"), "the ext block updates 1:1");
        assertEquals(16, ((Number) ext.get("gestational_weeks")).intValue(),
                "the gestational weeks update");
        assertEquals("us3 amend 备注", ext.get("note"), "the ext note updates");
        assertEquals("门诊外科", ext.get("apply_dept"), "the HIS apply department updates");
        assertEquals("王临床", ext.get("apply_doctor"), "the HIS apply doctor updates");
        assertEquals("2026-11-27 10:00:00", ext.get("apply_time"),
                "the raw-text apply-time stamp updates verbatim");
        assertEquals("HIS-DEP-02", ext.get("apply_dept_id"), "the department id anchor updates");
        assertEquals("HIS-DOC-09", ext.get("apply_doctor_id"), "the doctor id anchor updates");
        assertNotNull(ext.get("update_by"),
                "the audit stamp rides the meta-fill - the amending operator is recorded");
    }

    @Test
    void amendMergesThePatientSnapshotPatchFieldByField() throws Exception {
        // user ruling 2026-12-08: the report workbench's 信息修改 writes back to the
        // registration order - a field-level snapshot patch (NULL fields ignored),
        // inside the amend transaction
        String patientName = "us3快照补丁" + stamp();
        int orderId = createOrder(patientName);

        JsonNode response = parse(exchangeJson(HttpMethod.PUT, ORDERS_URL + "/" + orderId,
                new AmendBodyBuilder().roomId(ROOM_ID)
                        .items(new String[]{"{\"itemId\":1024,\"itemName\":\"改单项目\"}"})
                        .patientSnapshot("{\"name\":\"张建邦\",\"bedNumber\":\"7床\"}")
                        .build(),
                fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the amend with the snapshot patch succeeds: " + response);
        Map<String, Object> patch = jdbcTemplate.queryForMap(
                "SELECT patient_snapshot->>'name' AS name, patient_snapshot->>'bedNumber'"
                        + " AS bed, patient_snapshot->>'gender' AS gender, "
                        + "patient_snapshot->>'admissionNumber' AS adm "
                        + "FROM exam_order WHERE id = ?", orderId);
        assertEquals("张建邦", patch.get("name"), "the patched name lands");
        assertEquals("7床", patch.get("bed"), "the patched bedNumber lands");
        assertEquals("1", patch.get("gender"),
                "the unpatched gender survives the merge");
        assertNull(patch.get("adm"), "the unpatched admissionNumber stays absent (NULL ignored)");
    }

    @Test
    void amendReStampsTheDeviceSnapshotFromTheRoomsCurrentBinding() throws Exception {
        String modality = uniqueModality();
        seedSlotConfig(modality, 4);
        int orderId = createPreRegisteredOrder("us3设备重盖", modality, tomorrowAt(9, 27));

        // the OTHER room's binding carries ITS device (the stub answers per-room)
        when(systemRoomApi.getInternalRoom(OTHER_ROOM_ID)).thenReturn(R.ofSuccess(
                RoomDetailDto.builder().id(OTHER_ROOM_ID).oid(885000).did(307)
                        .name(OTHER_ROOM_NAME).enable(1).devId(880002).devName("US-2 号机")
                        .build()));
        // the anchor-unchanged amend (no slot dance) - the room re-point alone re-stamps
        String body = new AmendBodyBuilder()
                .items(new String[]{"{\"itemId\":2048,\"itemName\":\"超声复查\","
                        + "\"modality\":\"" + modality + "\"}"})
                .roomId(OTHER_ROOM_ID)
                .bookingTime(tomorrowAt(9, 27))
                .build();
        JsonNode response = parse(exchangeJson(HttpMethod.PUT,
                ORDERS_URL + "/" + orderId, body, fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the amend must succeed through the real chain: " + response);
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT device_id, device_name FROM exam_order WHERE id = ?", orderId);
        assertEquals(880002, ((Number) row.get("device_id")).intValue(),
                "the amend re-stamps the device from the room's CURRENT binding");
        assertEquals("US-2 号机", row.get("device_name"), "the device name follows the rebind");
        // the amend rides the full-lifecycle log (user ruling 2026-12-08)
        Integer amendRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order_operation_log WHERE order_id = ? "
                        + "AND action = 'AMEND'", Integer.class, orderId);
        assertEquals(Integer.valueOf(1), amendRows, "the amend logs AMEND");

        // an UNBOUND room CLEARS the snapshot (the explicit-set UPDATE, never updateById)
        when(systemRoomApi.getInternalRoom(OTHER_ROOM_ID)).thenReturn(R.ofSuccess(
                RoomDetailDto.builder().id(OTHER_ROOM_ID).oid(885000).did(307)
                        .name(OTHER_ROOM_NAME).enable(1).build()));
        JsonNode second = parse(exchangeJson(HttpMethod.PUT,
                ORDERS_URL + "/" + orderId, body, fullPermToken()));
        assertEquals("200", second.path("code").asText(), "the second amend must succeed: "
                + second);
        Map<String, Object> cleared = jdbcTemplate.queryForMap(
                "SELECT device_id, device_name FROM exam_order WHERE id = ?", orderId);
        assertNull(cleared.get("device_id"), "an unbound room clears the device snapshot");
        assertNull(cleared.get("device_name"), "an unbound room clears the device name");
    }

    // --------------- Scenario: the AMEND row's detail is the changed-field diff

    @Test
    void amendLogNamesExactlyTheChangedFields() throws Exception {
        // us-operation-log "AMEND records changed fields only": the desk edits 姓名
        // (snapshot patch) + 申请医生 (ext 1:1) and re-sends every other tracked value
        // equal - the row's detail must name EXACTLY those two fields 旧→新
        String modality = uniqueModality();
        seedSlotConfig(modality, 4);
        String name = "us3日志差异" + stamp();
        int orderId = createPreRegisteredOrder(name, modality, tomorrowAt(9, 37));

        String body = new AmendBodyBuilder()
                .items(new String[]{"{\"itemId\":2048,\"itemName\":\"超声复查\","
                        + "\"modality\":\"" + modality + "\"}"})
                .roomId(OTHER_ROOM_ID)
                .bookingTime(tomorrowAt(9, 37))
                .ext("{\"pregnancyStatus\":\"孕12周\",\"gestationalWeeks\":12,"
                        + "\"note\":\"us3 预登记 ext\",\"applyDept\":\"门诊内科\","
                        + "\"applyDoctor\":\"王临床\",\"applyTime\":\"2026-11-24 08:30:00\","
                        + "\"applyDeptId\":\"HIS-DEP-01\",\"applyDoctorId\":\"HIS-DOC-07\"}")
                .patientSnapshot("{\"name\":\"张建邦\"}")
                .build();
        JsonNode response = parse(exchangeJson(HttpMethod.PUT,
                ORDERS_URL + "/" + orderId, body, fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the amend must succeed through the real chain: " + response);

        String detail = jdbcTemplate.queryForObject(
                "SELECT detail FROM exam_order_operation_log WHERE order_id = ? "
                        + "AND action = 'AMEND'", String.class, orderId);
        assertEquals("姓名: " + name + "→张建邦；申请医生: 李临床→王临床", detail,
                "the AMEND row's detail names exactly the two changed fields");
        String changesJson = jdbcTemplate.queryForObject(
                "SELECT changes::text FROM exam_order_operation_log WHERE order_id = ? "
                        + "AND action = 'AMEND'", String.class, orderId);
        assertTrue(changesJson != null && changesJson.contains("张建邦")
                && changesJson.contains("王临床"),
                "the AMEND row's structured changes carry the before/after fields");
    }

    @Test
    void amendWithNoEffectiveChangeLogsNullDetail() throws Exception {
        // us-operation-log "AMEND with no effective change": every tracked value
        // re-sent equal to the stored snapshot/ext - the detail stays null
        String modality = uniqueModality();
        seedSlotConfig(modality, 4);
        String name = "us3日志无变化" + stamp();
        int orderId = createPreRegisteredOrder(name, modality, tomorrowAt(9, 47));

        String body = new AmendBodyBuilder()
                .items(new String[]{"{\"itemId\":2048,\"itemName\":\"超声复查\","
                        + "\"modality\":\"" + modality + "\"}"})
                .roomId(OTHER_ROOM_ID)
                .bookingTime(tomorrowAt(9, 47))
                .ext("{\"pregnancyStatus\":\"孕12周\",\"gestationalWeeks\":12,"
                        + "\"note\":\"us3 预登记 ext\",\"applyDept\":\"门诊内科\","
                        + "\"applyDoctor\":\"李临床\",\"applyTime\":\"2026-11-24 08:30:00\","
                        + "\"applyDeptId\":\"HIS-DEP-01\",\"applyDoctorId\":\"HIS-DOC-07\"}")
                .patientSnapshot("{\"name\":\"" + name + "\",\"gender\":2,"
                        + "\"patId\":\"US3-AMEND\"}")
                .build();
        JsonNode response = parse(exchangeJson(HttpMethod.PUT,
                ORDERS_URL + "/" + orderId, body, fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the no-change amend must succeed through the real chain: " + response);

        String detail = jdbcTemplate.queryForObject(
                "SELECT detail FROM exam_order_operation_log WHERE order_id = ? "
                        + "AND action = 'AMEND'", String.class, orderId);
        assertNull(detail, "no tracked change -> the AMEND row's detail is null");
    }

    @Test
    void amendInsertsTheExtRowWhenTheOrderHasNone() throws Exception {
        // a walk-in order carries NO us_registration_ext row - the desk fills the ext
        // block on the edit drawer and saves: the 1:1 row is CREATED with the path id
        int orderId = createOrder("us3改单补ext");

        String body = new AmendBodyBuilder()
                .items(new String[]{"{\"itemId\":1024,\"itemName\":\"腹部超声\"}"})
                .roomId(ROOM_ID)
                .ext("{\"pregnancyStatus\":\"孕8周\",\"gestationalWeeks\":8,"
                        + "\"note\":\"us3 amend 补行\"}")
                .build();

        JsonNode response = parse(exchangeJson(HttpMethod.PUT,
                ORDERS_URL + "/" + orderId, body, fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the ext-less order's amend must succeed: " + response);
        assertEquals("孕8周", response.path("data").path("pregnancyStatus").asText(),
                "the view reflects the freshly created ext block");

        Map<String, Object> ext = jdbcTemplate.queryForMap(
                "SELECT pregnancy_status, gestational_weeks, note, deleted, create_by"
                        + " FROM us_registration_ext WHERE order_id = ?", orderId);
        assertEquals("孕8周", ext.get("pregnancy_status"), "the 1:1 row is created");
        assertEquals(8, ((Number) ext.get("gestational_weeks")).intValue(),
                "the gestational weeks persist");
        assertEquals("us3 amend 补行", ext.get("note"), "the note persists");
        assertEquals(0, ((Number) ext.get("deleted")).intValue(),
                "the created row is live (a client-posted deleted flag never rides)");
        assertNotNull(ext.get("create_by"), "create_by is the meta-fill's acting user");
    }

    // --------------- Scenario: kernel refusals surface verbatim, nothing persists

    @Test
    void nonRegisteredStatusAndEmptyItemsRefuseVerbatimWithNothingPersisted()
            throws Exception {
        // (a) an IN_EXAM order (a non-REGISTERED live state, seeded raw) - the kernel
        // status gate refuses 仅已登记/诊断中状态可修改
        int examId = seedInExamOrder("us3改单检查中" + stamp());
        Map<String, Object> before = orderRow(examId);

        JsonNode refused = parse(exchangeJson(HttpMethod.PUT, ORDERS_URL + "/" + examId,
                new AmendBodyBuilder().roomId(ROOM_ID)
                        .items(new String[]{"{\"itemId\":1024,\"itemName\":\"改单项目\"}"})
                        .build(),
                fullPermToken()));
        assertEquals("A0400", refused.path("code").asText(),
                "a non-REGISTERED order refuses the amendment: " + refused);
        assertTrue(refused.path("msg").asText().contains("仅已登记/诊断中状态可修改"),
                "the kernel status-gate token surfaces verbatim: " + refused);
        assertEquals(before, orderRow(examId), "nothing persists on the refusal");

        // (b) an empty item replacement - the kernel items guard refuses 检查项目不能为空
        int orderId = createOrder("us3改单空项目" + stamp());
        Map<String, Object> walkInBefore = orderRow(orderId);
        JsonNode emptyRefused = parse(exchangeJson(HttpMethod.PUT, ORDERS_URL + "/" + orderId,
                new AmendBodyBuilder().roomId(ROOM_ID).items(new String[]{}).build(),
                fullPermToken()));
        assertEquals("A0400", emptyRefused.path("code").asText(),
                "an empty item list refuses: " + emptyRefused);
        assertTrue(emptyRefused.path("msg").asText().contains("检查项目不能为空"),
                "the kernel items-guard token surfaces verbatim: " + emptyRefused);
        assertEquals(walkInBefore, orderRow(orderId), "nothing persists on the refusal");
    }

    // --------------- Scenario: the room is validated like creation (fail-CLOSED)

    @Test
    void roomRefusalsMatchCreationAndStayFailClosed() throws Exception {
        int orderId = createOrder("us3改单房间" + stamp());
        Map<String, Object> before = orderRow(orderId);

        // (a) no room at all - 检查室不能为空
        JsonNode roomless = parse(exchangeJson(HttpMethod.PUT, ORDERS_URL + "/" + orderId,
                new AmendBodyBuilder()
                        .items(new String[]{"{\"itemId\":1024,\"itemName\":\"改单项目\"}"})
                        .build(),
                fullPermToken()));
        assertEquals("A0400", roomless.path("code").asText(),
                "a roomless amend is refused (检查室不能为空): " + roomless);
        assertTrue(roomless.path("msg").asText().contains("检查室不能为空"),
                "the roomless token surfaces verbatim: " + roomless);
        assertEquals(before, orderRow(orderId), "nothing persists on the refusal");

        // (b) a room of ANOTHER department - 检查室不存在或未启用
        when(systemRoomApi.getInternalRoom(OTHER_ROOM_ID)).thenReturn(R.ofSuccess(
                RoomDetailDto.builder().id(OTHER_ROOM_ID).oid(885000).did(999)
                        .name("别科诊室").enable(1).build()));
        JsonNode foreign = parse(exchangeJson(HttpMethod.PUT, ORDERS_URL + "/" + orderId,
                new AmendBodyBuilder().roomId(OTHER_ROOM_ID)
                        .items(new String[]{"{\"itemId\":1024,\"itemName\":\"改单项目\"}"})
                        .build(),
                fullPermToken()));
        assertEquals("A0400", foreign.path("code").asText(),
                "a foreign-department room is refused: " + foreign);
        assertTrue(foreign.path("msg").asText().contains("检查室不存在或未启用"),
                "the invalid-room token surfaces verbatim: " + foreign);
        assertEquals(before, orderRow(orderId), "nothing persists on the refusal");

        // (c) the validation read DIES - fail-CLOSED: the amend refuses, never stamps
        // an unverifiable room (the Sentinel fallback throws; the stub mirrors it)
        when(systemRoomApi.getInternalRoom(any())).thenThrow(
                new RuntimeException("room service down"));
        JsonNode dead = parse(exchangeJson(HttpMethod.PUT, ORDERS_URL + "/" + orderId,
                new AmendBodyBuilder().roomId(OTHER_ROOM_ID)
                        .items(new String[]{"{\"itemId\":1024,\"itemName\":\"改单项目\"}"})
                        .build(),
                fullPermToken()));
        assertNotEquals("200", dead.path("code").asText(),
                "an unverifiable room read refuses (fail-CLOSED): " + dead);
        assertEquals(before, orderRow(orderId), "nothing persists on the dead read");
    }

    // --------------- Scenario: slot refusals surface verbatim near their cause

    @Test
    void slotRefusalsSurfaceVerbatimWithNothingPersisted() throws Exception {
        // (a) a past booking time - 预登记时间不能早于当前时间
        int pastId = createOrder("us3改单过去时" + stamp());
        Map<String, Object> pastBefore = orderRow(pastId);
        String past = java.time.LocalDateTime.now().minusSeconds(60)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        JsonNode pastRefused = parse(exchangeJson(HttpMethod.PUT,
                ORDERS_URL + "/" + pastId,
                new AmendBodyBuilder().roomId(ROOM_ID)
                        .items(new String[]{"{\"itemId\":1024,\"itemName\":\"改单项目\","
                                + "\"modality\":\"" + uniqueModality() + "\"}"})
                        .bookingTime(past)
                        .build(),
                fullPermToken()));
        assertEquals("A0400", pastRefused.path("code").asText(),
                "a past amend booking time refuses: " + pastRefused);
        assertTrue(pastRefused.path("msg").asText().contains("预登记时间不能早于当前时间"),
                "the past token surfaces verbatim: " + pastRefused);
        assertEquals(pastBefore, orderRow(pastId), "nothing persists on the refusal");

        // (b) an unconfigured modality - 该检查类型未开通预登记
        int unconfId = createOrder("us3改单未开通" + stamp());
        Map<String, Object> unconfBefore = orderRow(unconfId);
        JsonNode unconfRefused = parse(exchangeJson(HttpMethod.PUT,
                ORDERS_URL + "/" + unconfId,
                new AmendBodyBuilder().roomId(ROOM_ID)
                        .items(new String[]{"{\"itemId\":1024,\"itemName\":\"改单项目\","
                                + "\"modality\":\"" + uniqueModality() + "\"}"})
                        .bookingTime(tomorrowAt(9, 17))
                        .build(),
                fullPermToken()));
        assertEquals("A0400", unconfRefused.path("code").asText(),
                "an unconfigured modality refuses (opt-in per modality): " + unconfRefused);
        assertTrue(unconfRefused.path("msg").asText().contains("该检查类型未开通预登记"),
                "the unconfigured token surfaces verbatim: " + unconfRefused);
        assertEquals(unconfBefore, orderRow(unconfId), "nothing persists on the refusal");

        // (c) outside the open windows - 预登记时间不在开台时间窗内
        String modality = uniqueModality();
        seedSlotConfig(modality, 4);
        int outId = createOrder("us3改单窗外" + stamp());
        Map<String, Object> outBefore = orderRow(outId);
        JsonNode outRefused = parse(exchangeJson(HttpMethod.PUT, ORDERS_URL + "/" + outId,
                new AmendBodyBuilder().roomId(ROOM_ID)
                        .items(new String[]{"{\"itemId\":1024,\"itemName\":\"改单项目\","
                                + "\"modality\":\"" + modality + "\"}"})
                        .bookingTime(tomorrowAt(13, 30))
                        .build(),
                fullPermToken()));
        assertEquals("A0400", outRefused.path("code").asText(),
                "an outside-window amend booking refuses: " + outRefused);
        assertTrue(outRefused.path("msg").asText().contains("不在开台时间窗内"),
                "the window token surfaces verbatim: " + outRefused);
        assertEquals(outBefore, orderRow(outId), "nothing persists on the refusal");
    }

    @Test
    void fullSlotRefusesButTheSameAnchorReSavePasses() throws Exception {
        // capacity 1 + us-walkin-exam-anchor: the request anchor's shapes steer the
        // amend - a SAME-anchor re-save passes WITHOUT the dance (the walk-in's own
        // past anchor, or a pre-reg re-save, never re-validates); a CHANGED anchor
        // runs the full dance and a genuinely full target refuses 该时段已满
        String modality = uniqueModality();
        seedSlotConfig(modality, 1);
        int selfId = createPreRegisteredOrder("us3改单自占", modality, tomorrowAt(9, 17));

        JsonNode resave = parse(exchangeJson(HttpMethod.PUT, ORDERS_URL + "/" + selfId,
                new AmendBodyBuilder().roomId(ROOM_ID)
                        .items(new String[]{"{\"itemId\":1024,\"itemName\":\"改单项目\","
                                + "\"modality\":\"" + modality + "\"}"})
                        .bookingTime(tomorrowAt(9, 17))
                        .emgFlag(0)
                        .build(),
                fullPermToken()));
        assertEquals("200", resave.path("code").asText(),
                "the same-anchor re-save passes with NO dance (anchor-unchanged gate): "
                        + resave);
        assertEquals(tomorrowAt(9, 17), resave.path("data").path("bookingTime").asText(),
                "the slot anchor survives the re-save");

        // a genuinely full slot: the request anchor CHANGES into the cell another live
        // order occupies - the dance counts it and the amend refuses 该时段已满
        int secondId = createPreRegisteredOrder("us3改单占满", modality, tomorrowAt(11, 0));
        Map<String, Object> secondBefore = orderRow(secondId);
        JsonNode full = parse(exchangeJson(HttpMethod.PUT, ORDERS_URL + "/" + secondId,
                new AmendBodyBuilder().roomId(ROOM_ID)
                        .items(new String[]{"{\"itemId\":1024,\"itemName\":\"改单项目\","
                                + "\"modality\":\"" + modality + "\"}"})
                        .bookingTime(tomorrowAt(9, 17))
                        .build(),
                fullPermToken()));
        assertEquals("A0400", full.path("code").asText(),
                "a genuinely full slot refuses the amend: " + full);
        assertTrue(full.path("msg").asText().contains("该时段已满"),
                "the capacity token surfaces verbatim: " + full);
        assertEquals(secondBefore, orderRow(secondId), "nothing persists on the refusal");
    }

    // --------------- Scenario: clearing the booking converts the order in place

    @Test
    void clearingBookingRunsNoSlotValidationAndFreesTheSlot() throws Exception {
        // 清约转现场: a PRE_REGISTERED order (capacity 1 - its own booking fills the
        // slot) amends to a NULL bookingTime. The amend's items carry an UNCONFIGURED
        // modality token - if ANY slot validation ran it would refuse 未开通, so the
        // success itself proves no count/validator call happened.
        String modality = uniqueModality();
        seedSlotConfig(modality, 1);
        int orderId = createPreRegisteredOrder("us3改单清约", modality, tomorrowAt(9, 17));

        JsonNode cleared = parse(exchangeJson(HttpMethod.PUT, ORDERS_URL + "/" + orderId,
                new AmendBodyBuilder().roomId(ROOM_ID)
                        .items(new String[]{"{\"itemId\":1024,\"itemName\":\"改单项目\","
                                + "\"modality\":\"" + uniqueModality() + "\"}"})
                        .bookingTime(null)
                        .build(),
                fullPermToken()));
        assertEquals("200", cleared.path("code").asText(),
                "the 清约 amend must succeed with NO slot validation: " + cleared);
        assertEquals("WALK_IN", cleared.path("data").path("registrationType").asText(),
                "a non-future final anchor re-derives the walk-in category (清约转现场)");
        // us-walkin-exam-anchor (2026-12-01): the 清约 RE-ANCHORS instead of nulling —
        // the fixed 检查时间 anchor never regresses to NULL after create
        assertFalse(cleared.path("data").path("bookingTime").isNull()
                        || cleared.path("data").path("bookingTime").isMissingNode(),
                "the view echoes the RE-ANCHORED slot (never NULL)");

        Map<String, Object> order = jdbcTemplate.queryForMap(
                "SELECT booking_time AS bt,"
                        + " (ABS(EXTRACT(EPOCH FROM (booking_time - create_time))) <= 0.001) AS reanchored,"
                        + " registration_type::text AS reg_type"
                        + " FROM exam_order WHERE id = ?", orderId);
        assertNotNull(order.get("bt"), "the slot anchor is RE-ANCHORED in the row (never NULL)");
        assertEquals(Boolean.TRUE, order.get("reanchored"),
                "the 清约 stamps the registration moment (create_time ± the Java-millis"
                        + " truncation of the entity pass-through)");
        assertEquals("WALK_IN", order.get("reg_type"), "the category re-derives to WALK_IN");

        // the order stops occupying its slot: a fresh create at the same slot succeeds
        // (the freed capacity - the create's own dance now counts zero live orders)
        int freedId = createPreRegisteredOrder("us3改单清约腾位", modality, tomorrowAt(9, 17));
        assertTrue(freedId > 0, "the cleared order no longer occupies its slot");
    }

    @Test
    void futureBookingConvertsTheWalkInToPreRegistered() throws Exception {
        // 补约转预约: a WALK_IN order amends with a strictly-future bookingTime - the
        // FULL slot validation runs (self excluded) and the category re-derives
        String modality = uniqueModality();
        seedSlotConfig(modality, 4);
        int orderId = createOrder("us3改单补约" + stamp());

        JsonNode booked = parse(exchangeJson(HttpMethod.PUT, ORDERS_URL + "/" + orderId,
                new AmendBodyBuilder().roomId(ROOM_ID)
                        .items(new String[]{"{\"itemId\":1024,\"itemName\":\"改单项目\","
                                + "\"modality\":\"" + modality + "\"}"})
                        .bookingTime(tomorrowAt(9, 17))
                        .build(),
                fullPermToken()));
        assertEquals("200", booked.path("code").asText(),
                "the 补约 amend must pass the slot dance: " + booked);
        assertEquals("PRE_REGISTERED", booked.path("data").path("registrationType").asText(),
                "a strictly-future booking re-derives the pre-registered category");

        Map<String, Object> order = jdbcTemplate.queryForMap(
                "SELECT booking_time::text AS bt, registration_type::text AS reg_type"
                        + " FROM exam_order WHERE id = ?", orderId);
        assertEquals(tomorrowAt(9, 17), order.get("bt"), "the slot anchor persists");
        assertEquals("PRE_REGISTERED", order.get("reg_type"), "the category re-derives");
    }

    // ------------- us-walkin-exam-anchor (2026-12-01): the fixed-anchor amend rules

    @Test
    void reSendingTheStoredAnchorAmendsWithNoSlotDance() throws Exception {
        // a walk-in edit re-sends its own (PAST) anchor — the dialog echoes the create
        // stamp; the dance must NOT run (the future-guard would A0400 the past time)
        // and the category re-derivation reads WALK_IN again (the past-anchor norm)
        long ts = stamp();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3AMEND-" + ts + "\","
                + "\"name\":\"us3改单同锚" + ts + "\",\"gender\":1,\"roomId\":" + ROOM_ID
                + ",\"examItems\":[{\"itemId\":1024,\"itemName\":\"腹部超声\"}]}";
        JsonNode created = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", created.path("code").asText(),
                "the walk-in create fixture must succeed: " + created);
        int orderId = created.path("data").path("orderId").asInt(-1);
        assertTrue(orderId > 0, "the create fixture returns the order id");
        UsRegistrationFixtures.registerOrder(orderId);
        // the anchor string rides the row's create_time (second precision, the wire
        // format) — the create echo is NULL pre-ruling, so the DB read keeps the test
        // honest in both states
        String storedAnchor = jdbcTemplate.queryForObject(
                "SELECT create_time::text FROM exam_order WHERE id = ?", String.class, orderId);

        JsonNode amended = parse(exchangeJson(HttpMethod.PUT, ORDERS_URL + "/" + orderId,
                new AmendBodyBuilder().roomId(OTHER_ROOM_ID)
                        .items(new String[]{"{\"itemId\":2048,\"itemName\":\"改单项目\","
                                + "\"modality\":\"" + uniqueModality() + "\"}"})
                        .bookingTime(storedAnchor)
                        .emgFlag(1)
                        .build(),
                fullPermToken()));
        assertEquals("200", amended.path("code").asText(),
                "re-sending the stored anchor amends WITHOUT the slot dance (no A0400): "
                        + amended);
        assertEquals("WALK_IN", amended.path("data").path("registrationType").asText(),
                "the past anchor re-derives the walk-in category (no flip)");

        Map<String, Object> order = jdbcTemplate.queryForMap(
                "SELECT room_id, emg_flag,"
                        + " (ABS(EXTRACT(EPOCH FROM (booking_time - create_time))) <= 1) AS anchor_intact"
                        + " FROM exam_order WHERE id = ?", orderId);
        assertEquals(Boolean.TRUE, order.get("anchor_intact"),
                "the anchor is unchanged by the no-change edit (still the registration moment)");
        assertEquals(OTHER_ROOM_ID, ((Number) order.get("room_id")).intValue(),
                "the room amend persisted");
        assertEquals(1, ((Number) order.get("emg_flag")).intValue(),
                "the emergency-flag amend persisted");
    }

    @Test
    void amendSlotDanceExcludesWalkInOccupancy() throws Exception {
        // the amend dance's occupancy count scopes WALK_IN out the same way: a raw
        // walk-in inside the target cell must not fill the capacity-1 补约 slot
        String modality = uniqueModality();
        seedSlotConfig(modality, 1);
        seedOccupancyOrder(modality, tomorrowAt(9, 10));
        int orderId = createOrder("us3改单补约排除" + stamp());

        JsonNode booked = parse(exchangeJson(HttpMethod.PUT, ORDERS_URL + "/" + orderId,
                new AmendBodyBuilder().roomId(ROOM_ID)
                        .items(new String[]{"{\"itemId\":1024,\"itemName\":\"改单项目\","
                                + "\"modality\":\"" + modality + "\"}"})
                        .bookingTime(tomorrowAt(9, 17))
                        .build(),
                fullPermToken()));
        assertEquals("200", booked.path("code").asText(),
                "the walk-in seed must not occupy the slot the amend targets: " + booked);
        assertEquals("PRE_REGISTERED", booked.path("data").path("registrationType").asText(),
                "the 补约 still re-derives the pre-registered category");
    }

    /** Seeds one raw live WALK_IN order whose anchor sits in the given slot cell (the
     *  occupancy-scope proof — the shape a stamped walk-in carries post-ruling). */
    private void seedOccupancyOrder(String modality, String bookingTime) {
        long ts = stamp();
        jdbcTemplate.update(
                "INSERT INTO exam_order (accession_no, status, patient_uid, booking_time,"
                + " registration_type, exam_items, patient_snapshot)"
                + " VALUES (?, 'REGISTERED', ?, ?::timestamp, 'WALK_IN', ?::jsonb, ?::jsonb)",
                "US3-SEED-" + ts, STUB_UID_BASE + 931 + (int) (ts % 500),
                bookingTime,
                "[{\"itemId\":1024,\"itemName\":\"占位项目\",\"modality\":\"" + modality + "\"}]",
                "{\"patId\":\"US3-SEED\",\"name\":\"us3占位现场种子\"}");
    }

    // --------------- Scenario: patient identity is not writable

    @Test
    void identityKeysStayUnbindableAndTheSnapshotPatchIsSanctioned() throws Exception {
        // the anti-tamper boundary (coordination ruling 4) still drops the TOP-LEVEL
        // identity keys (patientUid / idNo - the stored patient reference stays
        // unreachable), but the TYPED patientSnapshot patch is now the SANCTIONED
        // correction channel (user ruling 2026-12-08: 信息修改写回, the EIS dialog
        // edits 姓名/影像号 - the field-level patch rides the audited AMEND log row)
        int orderId = createOrderWithArchivedName("us3改单身份不变" + stamp());
        Map<String, Object> before = orderRow(orderId);

        String body = "{\"patientUid\":999999,\"idNo\":\"US3FORGEID-" + stamp() + "\","
                + "\"patientSnapshot\":{\"patId\":\"US3-FORGE\",\"name\":\"改名未遂\"},"
                + "\"examItems\":[{\"itemId\":1024,\"itemName\":\"改单项目\"}],"
                + "\"roomId\":" + ROOM_ID + ",\"emgFlag\":1}";
        JsonNode response = parse(exchangeJson(HttpMethod.PUT, ORDERS_URL + "/" + orderId,
                body, fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the amend succeeds - the identity keys are simply unbindable: " + response);
        Map<String, Object> after = orderRow(orderId);
        assertEquals(before.get("patient_uid"), after.get("patient_uid"),
                "the stored patient_uid is untouched");
        assertEquals("改名未遂", after.get("snap_name"),
                "the typed patch IS the sanctioned correction channel");
        assertEquals("US3-FORGE", after.get("snap_pat_id"),
                "the typed patch reaches the snapshot fields");
        assertEquals(before.get("accession_no"), after.get("accession_no"),
                "the accession is untouched");
    }

    // --------------- Scenario: perms gate the amendment

    @Test
    void permGateRefusesTokenlessAndPermlessCallers() throws Exception {
        int orderId = createOrder("us3改单权限" + stamp());
        Map<String, Object> before = orderRow(orderId);
        String body = new AmendBodyBuilder().roomId(ROOM_ID)
                .items(new String[]{"{\"itemId\":1024,\"itemName\":\"改单项目\"}"})
                .build();

        // tokenless -> the entry point's 203 envelope
        JsonNode tokenless = parse(exchangeJson(HttpMethod.PUT, ORDERS_URL + "/" + orderId,
                body, null));
        assertEquals("203", tokenless.path("code").asText(),
                "a tokenless amend answers the entry point's 203: " + tokenless);

        // authenticated but WITHOUT us:order:update -> the A0301 deny envelope
        String listOnlyToken = mintToken("us:order:list");
        JsonNode denied = parse(exchangeJson(HttpMethod.PUT, ORDERS_URL + "/" + orderId,
                body, listOnlyToken));
        assertEquals("A0301", denied.path("code").asText(),
                "a caller without us:order:update is denied A0301: " + denied);
        assertEquals(before, orderRow(orderId), "the denied amend wrote nothing");
    }

    // ===================== fixtures =====================

    /** Fluent JSON body builder for the amend PUT (desk-owned facts only). Parts
     *  comma-join at build() - call order must not shape the JSON. */
    private static final class AmendBodyBuilder {
        private final java.util.List<String> parts = new java.util.ArrayList<>();

        AmendBodyBuilder items(String... itemJsons) {
            StringBuilder array = new StringBuilder("\"examItems\":[");
            for (int i = 0; i < itemJsons.length; i++) {
                if (i > 0) {
                    array.append(',');
                }
                array.append(itemJsons[i]);
            }
            parts.add(array.append(']').toString());
            return this;
        }

        AmendBodyBuilder roomId(int roomId) {
            parts.add("\"roomId\":" + roomId);
            return this;
        }

        AmendBodyBuilder bookingTime(String bookingTime) {
            parts.add(bookingTime == null
                    ? "\"bookingTime\":null"
                    : "\"bookingTime\":\"" + bookingTime + "\"");
            return this;
        }

        AmendBodyBuilder emgFlag(int emgFlag) {
            parts.add("\"emgFlag\":" + emgFlag);
            return this;
        }

        AmendBodyBuilder ext(String extJson) {
            parts.add("\"ext\":" + extJson);
            return this;
        }

        AmendBodyBuilder patientSnapshot(String snapshotJson) {
            parts.add("\"patientSnapshot\":" + snapshotJson);
            return this;
        }

        String build() {
            return "{" + String.join(",", parts) + "}";
        }
    }

    /** Creates one live WALK-IN order through the real route (default seam stubs). */
    private int createOrder(String name) throws Exception {
        long ts = stamp();
        String body = "{\"idType\":\"01\",\"idNo\":\"US3AMEND-" + ts + "\","
                + "\"name\":\"" + name + "\",\"gender\":1,\"phone\":\"139" + (ts % 1000000000)
                + "\",\"roomId\":" + ROOM_ID
                + ",\"examItems\":[{\"itemId\":1024,\"itemName\":\"腹部超声\"}]}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the amend test's create fixture must succeed: " + response);
        int orderId = response.path("data").path("orderId").asInt(-1);
        assertTrue(orderId > 0, "the create fixture returns the order id: " + response);
        UsRegistrationFixtures.registerOrder(orderId);
        return orderId;
    }

    /** Creates one live order whose archive identity carries the given name. */
    private int createOrderWithArchivedName(String name) throws Exception {
        when(patientApi.resolveOrRegister(any())).thenReturn(R.ofSuccess(
                org.birdbro.lumen.feign.patient.PatientResolveOrRegisterResult.builder()
                        .result(org.birdbro.lumen.feign.patient.PatientResolveOrRegisterResult.RESULT_MATCHED)
                        .identity(org.birdbro.lumen.feign.patient.PatientIdentityResponse.builder()
                                .patUid(STUB_UID_BASE + 901 + Math.abs(name.hashCode()) % 500)
                                .patId("US3-AMEND")
                                .name(name)
                                .gender(1)
                                .state("RESOLVED")
                                .build())
                        .build()));
        return createOrder(name);
    }

    /** Creates one live PRE_REGISTERED order (future bookingTime, real slot dance)
     *  WITH an ext row - the amend's 1:1 full-replace then rides the UPDATE branch
     *  (the ext-less insert branch has its own dedicated test). */
    private int createPreRegisteredOrder(String name, String modality, String bookingTime)
            throws Exception {
        long ts = stamp();
        when(patientApi.resolveOrRegister(any())).thenReturn(R.ofSuccess(
                org.birdbro.lumen.feign.patient.PatientResolveOrRegisterResult.builder()
                        .result(org.birdbro.lumen.feign.patient.PatientResolveOrRegisterResult.RESULT_MATCHED)
                        .identity(org.birdbro.lumen.feign.patient.PatientIdentityResponse.builder()
                                .patUid(STUB_UID_BASE + 911 + (int) (ts % 500))
                                .patId("US3-AMEND")
                                .name(name)
                                .gender(2)
                                .state("RESOLVED")
                                .build())
                        .build()));
        String body = "{\"idType\":\"01\",\"idNo\":\"US3AMENDPRE-" + ts + "\","
                + "\"name\":\"" + name + "\",\"gender\":2,"
                + "\"bookingTime\":\"" + bookingTime + "\","
                + "\"roomId\":" + ROOM_ID
                + ",\"examItems\":[{\"itemId\":1024,\"itemName\":\"预登记项目\","
                + "\"modality\":\"" + modality + "\"}],"
                + "\"ext\":{\"pregnancyStatus\":\"孕12周\",\"gestationalWeeks\":12,"
                + "\"note\":\"us3 预登记 ext\",\"applyDept\":\"门诊内科\","
                + "\"applyDoctor\":\"李临床\",\"applyTime\":\"2026-11-24 08:30:00\","
                + "\"applyDeptId\":\"HIS-DEP-01\",\"applyDoctorId\":\"HIS-DOC-07\"}}";
        JsonNode response = parse(exchangeJson(HttpMethod.POST, ORDERS_URL, body,
                fullPermToken()));
        assertEquals("200", response.path("code").asText(),
                "the pre-registration create fixture must succeed: " + response);
        int orderId = response.path("data").path("orderId").asInt(-1);
        assertTrue(orderId > 0, "the pre-registration fixture persists: " + response);
        UsRegistrationFixtures.registerOrder(orderId);
        return orderId;
    }

    /** Seeds one raw IN_EXAM order (a non-REGISTERED live state the create path never
     *  produces - the kernel status-gate proof; the US3- prefix + stub band sweep). */
    private int seedInExamOrder(String name) {
        long ts = stamp();
        int uid = STUB_UID_BASE + 921 + (int) (ts % 500);
        jdbcTemplate.update(
                "INSERT INTO exam_order (accession_no, status, patient_uid, patient_snapshot)"
                + " VALUES (?, 'IN_EXAM', ?, ?::jsonb)",
                "US3-SEED-" + ts, uid, "{\"patId\":\"US3-SEED\",\"name\":\"" + name + "\"}");
        return jdbcTemplate.queryForObject(
                "SELECT id FROM exam_order WHERE accession_no = ?",
                Integer.class, "US3-SEED-" + ts);
    }

    /** Seeds one live slot config (granularity 30, morning window 08:00-12:00). */
    private void seedSlotConfig(String modality, int capacity) {
        Integer id = jdbcTemplate.queryForObject(
                "INSERT INTO exam_slot_config (modality, granularity_minutes, slot_capacity,"
                + " open_windows) VALUES (?, 30, ?, ?::jsonb) RETURNING id",
                Integer.class, modality, capacity,
                "[{\"start\":\"08:00\",\"end\":\"12:00\"}]");
        UsRegistrationFixtures.registerSlotConfig(id);
    }

    /** The desk-owned fact columns of one order row (the nothing-persisted comparator). */
    private Map<String, Object> orderRow(int orderId) {
        return jdbcTemplate.queryForMap(
                "SELECT status, booking_time::text AS bt, room_id, emg_flag,"
                        + " registration_type::text AS reg_type, patient_uid,"
                        + " patient_snapshot->>'name' AS snap_name,"
                        + " patient_snapshot->>'patId' AS snap_pat_id, accession_no,"
                        + " exam_items::text AS items"
                        + " FROM exam_order WHERE id = ?", orderId);
    }

    /** Live-unique UR3- modality token (the slot-config sweep family). */
    private String uniqueModality() {
        return "UR3" + java.util.UUID.randomUUID().toString().replace("-", "")
                .substring(0, 8);
    }

    /** A fixed-future wall clock tomorrow morning (inside the seeded window). */
    private static String tomorrowAt(int hour, int minute) {
        return java.time.LocalDate.now().plusDays(1).atTime(hour, minute, 0)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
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
        if (mapper == null) {
            mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        }
        return mapper.readTree(response.getBody());
    }
}
