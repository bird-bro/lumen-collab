package org.birdbro.lumen.core.exam.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import org.birdbro.lumen.core.KernelIntegrationTestBase;

import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.core.exam.entity.ExamExecution;
import org.birdbro.lumen.core.exam.entity.ExamItemRef;
import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.exam.entity.ExamRegistrationType;
import org.birdbro.lumen.core.exam.entity.ExamReport;
import org.birdbro.lumen.core.exam.entity.PatientSnapshot;
import org.birdbro.lumen.core.exam.mapper.ExamOrderMapper;
import org.birdbro.lumen.core.patient.PatientIdentity;
import org.birdbro.lumen.core.exam.service.ExamOrderAmendmentService;
import org.birdbro.lumen.core.exam.service.ExamOrderRegistrationService;
import org.birdbro.lumen.core.exam.service.ExamOrderStateMachineService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The order amendment service (us-order-edit-sev tasks 1.1/1.2; spec exam-workflow-kernel
 * ADDED "Order Amendment" requirement, design D1/D5). The amendment is the desk's
 * full-replace edit of a REGISTERED order document's four facts - the {@code exam_items}
 * jsonb array (each reference carries its modality token verbatim), the slot anchor
 * {@code booking_time} (NULL allowed = 清约), the exam-room anchor {@code room_id}, and
 * the emergency flag - plus the SERVER-SIDE entry-category re-derivation from the FINAL
 * {@code booking_time} (NULL &rarr; WALK_IN, future &rarr; PRE_REGISTERED). The accession
 * number, the patient reference, and the snapshot never enter the update; non-REGISTERED
 * statuses and an empty item list refuse with nothing persisted (D5 refusal map).
 *
 * <p>The kernel service does NOT validate slots or rooms (design D2 - capacity
 * validation is caller-side in batch 2); the facts arrive ALREADY-VALIDATED. The audit
 * stamp assertions ride the framework's meta-fill: the test binds the OPS-style
 * {@code USER-HEADER} request attribute (the patient/us test-host precedent) so
 * {@code update_by} proves the update flows through the auto-filled entity path.</p>
 *
 * <p>Fixture contract: {@code @Transactional} rollback for every test - the shared
 * server never keeps rows (the sweep ruling); run-unique {@code patient_uid} values
 * scope the fixtures.</p>
 *
 * @author birdbro
 */
class ExamOrderAmendmentServiceTests extends KernelIntegrationTestBase {

    /** The meta-fill operator identity the audit assertions read back. */
    private static final int OPERATOR_UID = 501;

    @Autowired
    private ExamOrderAmendmentService amendmentService;

    @Autowired
    private ExamOrderRegistrationService registrationService;

    @Autowired
    private ExamOrderStateMachineService stateMachineService;

    @Autowired
    private ExamOrderMapper examOrderMapper;

    @AfterEach
    void resetBoundRequest() {
        // the USER-HEADER binding must not leak into other tests on this thread
        RequestContextHolder.resetRequestAttributes();
    }

    // ---------- helpers ----------

    /**
     * A wall-clock-independent future day: TOMORROW, fixed once per JVM (a day-rollover
     * mid-run cannot mix dates - the PreRegistrationFlowTests incident lesson).
     */
    private static final java.time.LocalDate FUTURE_DAY = java.time.LocalDate.now().plusDays(1);

    /** A strictly-future wall clock: tomorrow at the given time (always future). */
    private static Date at(int hour, int minute) {
        return Date.from(java.time.LocalDateTime.of(FUTURE_DAY, java.time.LocalTime.of(hour, minute))
                .atZone(java.time.ZoneId.systemDefault()).toInstant());
    }

    /** Run-unique patient reference - scopes every fixture. */
    private int uniquePatientUid() {
        return 991_000 + (int) (Math.abs(System.nanoTime()) % 100_000);
    }

    /**
     * Binds the OPS-style {@code USER-HEADER} request attribute so the framework's
     * meta-fill stamps {@code update_by} during the amend (the patient/us test-host
     * minting precedent - the fill reads the request-bound header).
     */
    private void bindUserHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        // the OPS bridge header shape: URL-encoded JSON (SecurityUtils decodes + fastjson
        // parses it) - a literal body keeps the test free of a fastjson dependency
        request.addHeader("USER-HEADER",
                URLEncoder.encode("{\"uid\":" + OPERATOR_UID + "}", StandardCharsets.UTF_8));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private PatientIdentity identity(int patientUid) {
        return PatientIdentity.builder()
                .patUid(patientUid)
                .patId("P" + patientUid)
                .snapshot(PatientSnapshot.builder()
                        .patId("P" + patientUid).name("改单受试者").build())
                .build();
    }

    private ExamItemRef item(int itemId, String itemName) {
        return ExamItemRef.builder().itemId(itemId).itemName(itemName).modality("US").build();
    }

    /**
     * Seeds a REGISTERED order through the kernel registration entry (the create-path
     * stamp semantics: status + entry category are the caller's branch choice). The
     * amendment reuses this as the "before" document.
     */
    private ExamOrder seedRegistered(ExamRegistrationType registrationType, Date bookingTime,
            List<ExamItemRef> items, Integer roomId, Integer emgFlag) {
        ExamOrder order = new ExamOrder();
        order.setStatus(ExamOrderStatus.REGISTERED);
        order.setRegistrationType(registrationType);
        order.setBookingTime(bookingTime);
        order.setExamItems(items);
        order.setRoomId(roomId);
        order.setEmgFlag(emgFlag);
        Integer orderId = registrationService.registerOrder(identity(uniquePatientUid()), order,
                ExamExecution.builder().build(), ExamReport.builder().build());
        return examOrderMapper.selectById(orderId);
    }

    /** Walks the state machine along its legal forward edges to the target state. */
    private void advanceTo(Integer orderId, ExamOrderStatus target) {
        switch (target) {
            case IN_EXAM:
                stateMachineService.transition(orderId, ExamOrderStatus.IN_EXAM, null);
                return;
            case IN_DIAGNOSIS:
                advanceTo(orderId, ExamOrderStatus.IN_EXAM);
                stateMachineService.transition(orderId, ExamOrderStatus.IN_DIAGNOSIS, null);
                return;
            case COMPLETED:
                advanceTo(orderId, ExamOrderStatus.IN_DIAGNOSIS);
                stateMachineService.transition(orderId, ExamOrderStatus.COMPLETED, null);
                return;
            case PRINTED:
                advanceTo(orderId, ExamOrderStatus.COMPLETED);
                stateMachineService.transition(orderId, ExamOrderStatus.PRINTED, null);
                return;
            case CANCELLED:
                stateMachineService.transition(orderId, ExamOrderStatus.CANCELLED, "测试取消");
                return;
            default:
                throw new IllegalArgumentException("no seeded advance to " + target);
        }
    }

    /** The refused amend must leave every desk-owned fact exactly as seeded. */
    private void assertAmendableFactsUnchanged(ExamOrder expected, Integer orderId) {
        ExamOrder persisted = examOrderMapper.selectById(orderId);
        assertEquals(expected.getStatus(), persisted.getStatus(), "the status stays untouched");
        assertEquals(expected.getBookingTime(), persisted.getBookingTime(),
                "the slot anchor stays untouched");
        assertEquals(expected.getRoomId(), persisted.getRoomId(), "the room anchor stays untouched");
        assertEquals(expected.getEmgFlag(), persisted.getEmgFlag(), "the emergency flag stays untouched");
        assertEquals(expected.getRegistrationType(), persisted.getRegistrationType(),
                "the entry category stays untouched");
        assertEquals(expected.getExamItems(), persisted.getExamItems(),
                "the item list stays untouched");
        assertEquals(expected.getAccessionNo(), persisted.getAccessionNo(),
                "the accession stays untouched");
        assertEquals(expected.getPatientUid(), persisted.getPatientUid(),
                "the patient reference stays untouched");
    }

    // ---------- task 1.1 - the REGISTERED amendment ----------

    @Test
    @Transactional
    void registeredOrderAmendsAllFourFactsAndReDerivesPreRegistered() {
        ExamOrder seeded = seedRegistered(ExamRegistrationType.WALK_IN, null,
                Collections.singletonList(item(101, "胆囊超声")), 11, 0);
        String originalAccession = seeded.getAccessionNo();

        List<ExamItemRef> newItems = new ArrayList<>(Arrays.asList(
                item(201, "腹部超声"), item(202, "超声造影")));
        bindUserHeader();
        ExamOrder amended = amendmentService.amend(seeded.getId(), newItems, 22, at(9, 17), 1);

        ExamOrder persisted = examOrderMapper.selectById(seeded.getId());
        assertEquals(ExamOrderStatus.REGISTERED, persisted.getStatus(),
                "the amendment never moves the status column");
        assertEquals(at(9, 17), persisted.getBookingTime(),
                "the slot anchor is replaced with the requested booking time");
        assertEquals(22, persisted.getRoomId(), "the room anchor is replaced");
        assertEquals(1, persisted.getEmgFlag(), "the emergency flag is replaced");
        assertEquals(newItems, persisted.getExamItems(),
                "the item array is the FULL replacement, typed, tokens verbatim");
        assertEquals(ExamRegistrationType.PRE_REGISTERED, persisted.getRegistrationType(),
                "a strictly-future final booking_time re-derives the pre-registered category");
        assertEquals(originalAccession, persisted.getAccessionNo(),
                "the accession number is issued once at creation - the amendment never re-issues");
        assertEquals(seeded.getPatientUid(), persisted.getPatientUid(),
                "the patient reference is untouched");
        assertEquals("改单受试者", persisted.getPatientSnapshot().getName(),
                "the snapshot is untouched");
        assertEquals(seeded.getPatientSnapshot().getPatId(), persisted.getPatientSnapshot().getPatId(),
                "the snapshot is untouched");
        assertEquals(OPERATOR_UID, persisted.getUpdateBy(),
                "the audit stamp rides the meta-fill on the amended row");

        // the returned aggregate is the refreshed document for the host's view builder
        assertEquals(ExamRegistrationType.PRE_REGISTERED, amended.getRegistrationType());
        assertEquals(22, amended.getRoomId());
        assertEquals(at(9, 17), amended.getBookingTime());
        assertEquals(originalAccession, amended.getAccessionNo());
    }

    @Test
    @Transactional
    void clearingBookingTimeReDerivesWalkIn() {
        ExamOrder seeded = seedRegistered(ExamRegistrationType.PRE_REGISTERED, at(9, 17),
                Collections.singletonList(item(101, "胆囊超声")), 22, 1);
        String originalAccession = seeded.getAccessionNo();

        List<ExamItemRef> newItems = Collections.singletonList(item(301, "泌尿超声"));
        bindUserHeader();
        amendmentService.amend(seeded.getId(), newItems, 33, null, 0);

        ExamOrder persisted = examOrderMapper.selectById(seeded.getId());
        assertNull(persisted.getBookingTime(),
                "清约: the NULL booking time is WRITTEN (a null-ignoring update would keep the old slot)");
        assertEquals(ExamRegistrationType.WALK_IN, persisted.getRegistrationType(),
                "a NULL final booking_time re-derives the walk-in category");
        assertEquals(33, persisted.getRoomId(), "the room anchor is replaced");
        assertEquals(0, persisted.getEmgFlag(), "the emergency flag is replaced");
        assertEquals(newItems, persisted.getExamItems(), "the item array is the full replacement");
        assertEquals(ExamOrderStatus.REGISTERED, persisted.getStatus(), "the status stays REGISTERED");
        assertEquals(originalAccession, persisted.getAccessionNo(), "the accession is unchanged");
        assertEquals("改单受试者", persisted.getPatientSnapshot().getName(),
                "the snapshot is untouched");
        assertEquals(OPERATOR_UID, persisted.getUpdateBy(),
                "the audit stamp rides the meta-fill on the amended row");
    }

    // ---------- task 1.2 - the refusals ----------

    @Test
    @Transactional
    void nonRegisteredStatusesRefuseWithNothingPersisted() {
        List<ExamItemRef> newItems = Collections.singletonList(item(401, "心脏超声"));
        // IN_DIAGNOSIS is AMENDABLE since 2026-12-08 (the report workbench's 信息修改
        // 写回登记单 rides the diagnosis stage) - only the past stages refuse
        for (ExamOrderStatus locked : Arrays.asList(ExamOrderStatus.IN_EXAM,
                ExamOrderStatus.COMPLETED,
                ExamOrderStatus.PRINTED, ExamOrderStatus.CANCELLED)) {
            ExamOrder seeded = seedRegistered(ExamRegistrationType.PRE_REGISTERED, at(9, 17),
                    Collections.singletonList(item(101, "胆囊超声")), 11, 1);
            advanceTo(seeded.getId(), locked);
            // the transition is the SEEDED state (the amend must leave it standing) -
            // the expected baseline is the post-transition row, not the entry row
            ExamOrder lockedRow = examOrderMapper.selectById(seeded.getId());

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> amendmentService.amend(seeded.getId(), newItems, 99, at(10, 30), 0),
                    () -> "the " + locked + " order must refuse the amendment");
            assertEquals("A0400", ex.getCode(), "the house business-refusal code");
            assertTrue(ex.getMsg().contains("仅已登记/诊断中状态可修改"),
                    "the D5 status-gate token: " + ex.getMsg());
            assertAmendableFactsUnchanged(lockedRow, seeded.getId());
        }
    }

    @Test
    @Transactional
    void inDiagnosisAmendmentSucceedsForTheInfoCorrectionWriteBack() {
        // user ruling 2026-12-08: the report workbench's 信息修改 writes back to the
        // registration order FROM the diagnosis stage (the EIS ModifyInfoDialog shape)
        ExamOrder seeded = seedRegistered(ExamRegistrationType.PRE_REGISTERED, at(9, 17),
                Collections.singletonList(item(101, "胆囊超声")), 11, 1);
        advanceTo(seeded.getId(), ExamOrderStatus.IN_DIAGNOSIS);

        ExamOrder amended = amendmentService.amend(seeded.getId(),
                Collections.singletonList(item(401, "心脏超声")), 99, at(10, 30), 0);
        assertEquals(ExamOrderStatus.IN_DIAGNOSIS, amended.getStatus(),
                "the amendment never moves the IN_DIAGNOSIS token");
    }

    @Test
    @Transactional
    void emptyItemReplacementRefusesWithNothingPersisted() {
        ExamOrder seeded = seedRegistered(ExamRegistrationType.WALK_IN, null,
                Collections.singletonList(item(101, "胆囊超声")), 11, 0);

        BusinessException empty = assertThrows(BusinessException.class,
                () -> amendmentService.amend(seeded.getId(), new ArrayList<>(), 22, at(9, 17), 1),
                "an empty item replacement is refused");
        assertEquals("A0400", empty.getCode(), "the house business-refusal code");
        assertTrue(empty.getMsg().contains("检查项目不能为空"),
                "the D5 items-guard token: " + empty.getMsg());
        assertAmendableFactsUnchanged(seeded, seeded.getId());

        BusinessException nullItems = assertThrows(BusinessException.class,
                () -> amendmentService.amend(seeded.getId(), null, 22, at(9, 17), 1),
                "a null item list rides the same guard");
        assertTrue(nullItems.getMsg().contains("检查项目不能为空"),
                "the D5 items-guard token: " + nullItems.getMsg());
        assertAmendableFactsUnchanged(seeded, seeded.getId());
    }

    /** Batch-1 review minor: a null emgFlag stamps the create-path backstop default 0
     *  (the aggregate service's insert-default twin - the host body may omit the flag). */
    @Test
    @Transactional
    void nullEmgFlagStampsTheCreatePathDefaultZero() {
        ExamOrder seeded = seedRegistered(ExamRegistrationType.WALK_IN, null,
                Collections.singletonList(item(101, "胆囊超声")), 11, null);
        amendmentService.amend(seeded.getId(),
                Collections.singletonList(item(301, "泌尿超声")), 33, null, null);
        assertEquals(Integer.valueOf(0), examOrderMapper.selectById(seeded.getId()).getEmgFlag(),
                "a null emgFlag stamps the create-path default 0");
    }

    /** Batch-1 review minor: an unknown (or soft-deleted) order id refuses the house
     *  检查单不存在 refusal - the loaded-aggregate guard ahead of every stamp. */
    @Test
    @Transactional
    void missingOrderRefuses() {
        BusinessException missing = assertThrows(BusinessException.class,
                () -> amendmentService.amend(Integer.MAX_VALUE,
                        Collections.singletonList(item(101, "胆囊超声")), 11, null, 0),
                "an unknown order id refuses");
        assertTrue(missing.getMsg().contains("检查单不存在"),
                "the missing-order token: " + missing.getMsg());
    }
}
