package org.birdbro.lumen.core.exam.service;

import java.util.Arrays;
import java.util.Collections;
import org.birdbro.lumen.core.KernelIntegrationTestBase;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.core.exam.entity.ExamChannel;
import org.birdbro.lumen.core.exam.entity.ExamExecution;
import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.entity.ExamReport;
import org.birdbro.lumen.core.exam.entity.ExamReportStatus;
import org.birdbro.lumen.core.exam.entity.ExamItemRef;
import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.exam.entity.PatientSnapshot;
import org.birdbro.lumen.core.exam.mapper.ExamOrderMapper;
import org.birdbro.lumen.core.exam.service.ExamOrderAggregateService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Aggregate persistence proof (lumen-core-registration-kernel task 2.2; spec
 * exam-workflow-kernel "Exam-Order Aggregate" - Aggregate persists as four linked
 * members / Channel reserves the remote value). Runs against the canonical kernel DDL
 * on the test-only core schema. The modality round-trips (number-rule-modality-scope
 * task 2.2, design D5) pin the exam_items jsonb widening: the token rides the stored
 * array and pre-widening rows (no key) read back without fabricating a scope.
 *
 * @author birdbro
 */
class ExamOrderAggregateTests extends KernelIntegrationTestBase {

    @Autowired
    private ExamOrderAggregateService aggregateService;

    @Autowired
    private ExamOrderMapper examOrderMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** A fully-formed member triple (order without patient identity). */
    private ExamOrder order(Integer patientUid) {
        ExamOrder order = new ExamOrder();
        order.setPatientUid(patientUid);
        order.setAccessionNo("AC" + System.nanoTime());
        // the entry state belongs to the creation entry; the tests stand in for booking
        order.setStatus(ExamOrderStatus.REGISTERED);
        order.setExamItems(Collections.singletonList(
                ExamItemRef.builder().itemId(101).itemName("腹部超声").build()));
        return order;
    }

    @Test
    void aggregatePersistsAsFourLinkedMembers() {
        PatientSnapshot snapshot = PatientSnapshot.builder()
                .patId("P2611180001").name("张三").gender(1).age("34")
                .patientSource("门诊").build();

        ExamOrder order = order(990001);
        order.setPatientSnapshot(snapshot);
        ExamExecution execution = ExamExecution.builder().remark("首检").build();
        ExamReport report = ExamReport.builder().build();

        Integer orderId = aggregateService.insertWithMembers(order, execution, report);
        assertNotNull(orderId, "the aggregate save returns the order id");

        // the order row: patient reference NOT NULL + snapshot jsonb round-trips
        Integer patientUid = jdbcTemplate.queryForObject(
                "SELECT patient_uid FROM exam_order WHERE id = ?", Integer.class, orderId);
        assertEquals(990001, patientUid, "the patient reference persists NOT NULL");
        String snapshotJson = jdbcTemplate.queryForObject(
                "SELECT patient_snapshot::text FROM exam_order WHERE id = ?", String.class, orderId);
        assertNotNull(snapshotJson, "the jsonb snapshot persists as REAL jsonb");
        assertTrue(snapshotJson.contains("张三"),
                "the snapshot jsonb carries the demographics: " + snapshotJson);

        // the execution and report rows link to the order id (1:1)
        Integer executionLink = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_execution WHERE order_id = ?", Integer.class, orderId);
        assertEquals(1, executionLink, "the execution member links to the order");
        Integer reportLink = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report WHERE order_id = ?", Integer.class, orderId);
        assertEquals(1, reportLink, "the report member links to the order");
    }

    @Test
    void channelReservesTheRemoteValue() {
        ExamOrder order = order(990002);
        ExamReport report = ExamReport.builder().build();
        Integer orderId = aggregateService.insertWithMembers(
                order, ExamExecution.builder().build(), report);

        String channel = jdbcTemplate.queryForObject(
                "SELECT channel FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("LOCAL", channel, "channel defaults to the local value (enum-name storage)");

        // the value set carries the reserved, not-yet-enabled remote value
        assertEquals(2, ExamChannel.values().length, "local + the reserved remote value");
        assertNotNull(ExamChannel.valueOf("REMOTE"),
                "远程申请 stays defined in the value set (patient decision, remote readiness)");
    }

    @Test
    void orderWithoutPatientIdentityRefuses() {
        ExamOrder order = order(null);
        ExamExecution execution = ExamExecution.builder().build();
        ExamReport report = ExamReport.builder().build();
        assertThrows(BusinessException.class,
                () -> aggregateService.insertWithMembers(order, execution, report),
                "order creation without a patient reference is refused");
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order WHERE accession_no = ?",
                Integer.class, order.getAccessionNo());
        assertEquals(0, rows, "a refused aggregate leaves NO order row behind");
    }

    // ------------- exam_items modality widening (number-rule-modality-scope task 2.2)

    @Test
    @Transactional
    void itemModalityWideningPersistsInTheExamItemsJsonb() {
        ExamOrder order = order(990003);
        order.setExamItems(Arrays.asList(
                ExamItemRef.builder().itemId(101).itemName("腹部超声").modality("US").build(),
                ExamItemRef.builder().itemId(102).itemName("超声造影").build()));
        Integer orderId = aggregateService.insertWithMembers(
                order, ExamExecution.builder().build(), ExamReport.builder().build());

        String first = jdbcTemplate.queryForObject(
                "SELECT exam_items->0->>'modality' FROM exam_order WHERE id = ?",
                String.class, orderId);
        assertEquals("US", first,
                "the carried token persists as the jsonb element's modality key");
        String second = jdbcTemplate.queryForObject(
                "SELECT exam_items->1->>'modality' FROM exam_order WHERE id = ?",
                String.class, orderId);
        assertNull(second,
                "a ref built without a token reads back NULL modality - absent key and "
                + "explicit \"modality\":null are indistinguishable through the ->> "
                + "projection (jsonb widening, never a fabricated default)");
    }

    @Test
    @Transactional
    void legacyExamItemsRowWithoutModalityKeyReadsAsNullModality() throws Exception {
        // a PRE-WIDENING row shape: the jsonb array simply lacks the key
        String accession = "ACLEGACY" + System.nanoTime();
        jdbcTemplate.update(
                "INSERT INTO exam_order (accession_no, status, patient_uid, exam_items) "
                        + "VALUES (?, 'REGISTERED', 990004, ?::jsonb)",
                accession, "[{\"itemId\":101,\"itemName\":\"腹部超声\"}]");
        Integer orderId = jdbcTemplate.queryForObject(
                "SELECT id FROM exam_order WHERE accession_no = ?", Integer.class, accession);

        // the mapper read path decodes TYPED refs (the ExamItemRefListJsonbTypeHandler
        // pins the element type - the raw List.class parse handed back maps) and the
        // key-less legacy element reads as a NULL token
        ExamOrder read = examOrderMapper.selectById(orderId);
        assertNotNull(read.getExamItems(), "the legacy array reads back");
        ExamItemRef first = read.getExamItems().get(0);
        assertEquals("腹部超声", first.getItemName(),
                "the pre-widening fields decode unchanged through the mapper read");
        assertNull(first.getModality(),
                "a pre-widening row reads as null modality (the global-scope fallback), "
                + "never a fabricated default token");
        String roundTripped = new ObjectMapper().writeValueAsString(read.getExamItems());
        assertFalse(roundTripped.contains("\"modality\":\""),
                "the decoded token is NULL, never a default string: " + roundTripped);

        // and the raw ExamItemRef shape (the controller-deserialization shape) reads
        // the absent key as a null token too
        ExamItemRef[] refs = new ObjectMapper().readValue(
                "[{\"itemId\":101,\"itemName\":\"腹部超声\"}]", ExamItemRef[].class);
        assertNull(refs[0].getModality(),
                "the typed shape reads the absent key as a null token");
    }

    // ------------- exam room anchor (us-order-exam-room-sev task 1.1)

    @Test
    void examRoomAnchorsTheExamDestination() {
        PatientSnapshot snapshot = PatientSnapshot.builder()
                .patId("P2611260001").name("李四").gender(2).age("28")
                .patientSource("门诊").build();

        // both entry branches stamp the supplied room anchor
        ExamOrder withRoom = order(990042);
        withRoom.setRoomId(307);
        withRoom.setPatientSnapshot(snapshot);
        Integer withRoomId = aggregateService.insertWithMembers(
                withRoom, ExamExecution.builder().build(), ExamReport.builder().build());
        Integer roomId = jdbcTemplate.queryForObject(
                "SELECT room_id FROM exam_order WHERE id = ?", Integer.class, withRoomId);
        assertEquals(307, roomId, "the room anchor persists on the order row");

        // the entity round-trips through the mapper (autoResultMap column mapping)
        ExamOrder loaded = examOrderMapper.selectById(withRoomId);
        assertEquals(307, loaded.getRoomId(), "the loaded aggregate carries the room anchor");

        // legacy shape: no room supplied -> the column reads NULL and the row loads
        ExamOrder legacy = order(990043);
        legacy.setPatientSnapshot(PatientSnapshot.builder()
                .patId("P2611260002").name("王五").gender(1).age("40")
                .patientSource("门诊").build());
        Integer legacyId = aggregateService.insertWithMembers(
                legacy, ExamExecution.builder().build(), ExamReport.builder().build());
        Integer legacyRoom = jdbcTemplate.queryForObject(
                "SELECT room_id FROM exam_order WHERE id = ?", Integer.class, legacyId);
        assertNull(legacyRoom, "a roomless (legacy-shape) order carries a NULL room anchor");
    }

    /** A two-item order (the multi-row partition fixtures' source). */
    private ExamOrder twoItemOrder(Integer patientUid) {
        ExamOrder order = order(patientUid);
        order.setExamItems(Arrays.asList(
                ExamItemRef.builder().itemId(101).itemName("肝胆胰脾").modality("US").build(),
                ExamItemRef.builder().itemId(102).itemName("泌尿系").modality("US").build()));
        return order;
    }

    @Test
    void splitAllCreatesOneRowPerItem() {
        org.mockito.Mockito.when(settingPartitionStrategyApi.strategyMap())
                .thenReturn(org.birdbro.common.core.R.ofSuccess(Collections.singletonMap("US", "SPLIT_ALL")));
        ExamOrder order = twoItemOrder(990101);

        Integer orderId = aggregateService.insertWithMembers(
                order, ExamExecution.builder().build(), ExamReport.builder().build());

        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report WHERE order_id = ?", Integer.class, orderId);
        assertEquals(2, rows, "SPLIT_ALL partitions one report row per item");
        Integer singleItemRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report WHERE order_id = ? "
                + "AND jsonb_array_length(item_ids) = 1", Integer.class, orderId);
        assertEquals(2, singleItemRows, "each row covers exactly one item id");
    }

    @Test
    void mergeAllCollapsesToOneRowCoveringAllItems() {
        org.mockito.Mockito.when(settingPartitionStrategyApi.strategyMap())
                .thenReturn(org.birdbro.common.core.R.ofSuccess(Collections.singletonMap("US", "MERGE_ALL")));
        ExamOrder order = twoItemOrder(990102);

        Integer orderId = aggregateService.insertWithMembers(
                order, ExamExecution.builder().build(), ExamReport.builder().build());

        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report WHERE order_id = ?", Integer.class, orderId);
        assertEquals(1, rows, "MERGE_ALL collapses the order to ONE report row");
        Integer itemIds = jdbcTemplate.queryForObject(
                "SELECT jsonb_array_length(r.item_ids) FROM exam_report r "
                + "WHERE r.order_id = ?", Integer.class, orderId);
        assertEquals(2, itemIds, "the merged row covers the full item set");
    }

    @Test
    void absentConfigurationResolvesToSplit() {
        // the class-default empty map IS this test's subject: a modality with no row
        // resolves to SPLIT_ALL (the no-configuration default)
        ExamOrder order = twoItemOrder(990103);

        Integer orderId = aggregateService.insertWithMembers(
                order, ExamExecution.builder().build(), ExamReport.builder().build());

        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report WHERE order_id = ?", Integer.class, orderId);
        assertEquals(2, rows, "the absent-config default partitions per item");
    }

    @Test
    void strategyReadFailureRefusesAndPersistsNothing() {
        org.mockito.Mockito.when(settingPartitionStrategyApi.strategyMap())
                .thenThrow(new BusinessException(org.birdbro.common.enums.ExceptionEnum.ERROR_C0001,
                        "报告划分策略服务不可达"));
        ExamOrder order = twoItemOrder(990104);

        assertThrows(BusinessException.class, () -> aggregateService.insertWithMembers(
                order, ExamExecution.builder().build(), ExamReport.builder().build()));

        // the transactional refusal persists NOTHING - the order never lands
        Integer orders = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order WHERE accession_no = ?", Integer.class,
                order.getAccessionNo());
        assertEquals(0, orders, "a strategy failure rolls the whole registration back");
    }

    @Test
    @Transactional
    void snapshotRefreshRefusedWithAnyIssuedRow() {
        ExamOrder order = twoItemOrder(990105);
        Integer orderId = aggregateService.insertWithMembers(
                order, ExamExecution.builder().build(), ExamReport.builder().build());

        // one of the two split rows signs - the OTHER row alone must refuse the refresh
        jdbcTemplate.update(
                "UPDATE exam_report SET status = 'ISSUED' WHERE order_id = ? "
                + "AND item_ids @> '[101]'::jsonb", orderId);

        assertThrows(BusinessException.class, () -> aggregateService.refreshPatientSnapshot(
                orderId, PatientSnapshot.builder().patId("P2611300001").build()));
    }
}
