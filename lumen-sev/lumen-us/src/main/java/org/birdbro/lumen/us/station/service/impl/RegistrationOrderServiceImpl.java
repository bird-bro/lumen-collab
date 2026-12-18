package org.birdbro.lumen.us.station.service.impl;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;

import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.feign.patient.PatientLookupResult;
import org.birdbro.lumen.feign.patient.PatientResolveOrRegisterRequest;
import org.birdbro.lumen.feign.system.RoomDetailDto;
import org.birdbro.lumen.feign.system.RoomSummaryDto;
import org.birdbro.lumen.feign.system.SystemRoomApi;
import org.birdbro.lumen.us.station.config.UsStationProperties;
import org.birdbro.lumen.core.exam.entity.ExamExecution;
import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.exam.entity.ExamRegistrationType;
import org.birdbro.lumen.core.exam.entity.ExamReport;
import org.birdbro.lumen.core.exam.entity.ExamSlotConfig;
import org.birdbro.lumen.core.exam.entity.PatientSnapshot;
import org.birdbro.lumen.core.exam.entity.SlotWindow;
import org.birdbro.lumen.core.exam.entity.SlotWindowBounds;
import org.birdbro.lumen.core.exam.mapper.ExamOrderMapper;
import org.birdbro.lumen.core.exam.mapper.ExamSlotConfigMapper;
import org.birdbro.lumen.core.patient.PatientIdentity;
import org.birdbro.lumen.core.patient.PatientRegistrationRequest;
import org.birdbro.lumen.core.exam.service.ExamOrderAmendmentService;
import org.birdbro.lumen.core.exam.service.ExamOrderRegistrationService;
import org.birdbro.lumen.core.exam.service.ExamOrderStateMachineService;
import org.birdbro.lumen.core.exam.service.ExamSlotCapacityService;
import org.birdbro.lumen.core.exam.service.support.PreRegistrationPolicy;
import org.birdbro.lumen.us.station.adapter.PatientRegistryPortAdapter;
import org.birdbro.lumen.us.station.dto.RegistrationAmendRequest;
import org.birdbro.lumen.us.station.dto.RegistrationCreateRequest;
import org.birdbro.lumen.us.station.dto.RegistrationCreateResult;
import org.birdbro.lumen.us.station.dto.RegistrationOrderPageQuery;
import org.birdbro.lumen.us.station.dto.RegistrationOrderView;
import org.birdbro.lumen.us.station.dto.SlotOptionsView;
import org.birdbro.lumen.us.station.dto.UsPatientSnapshotPatch;
import org.birdbro.lumen.us.station.dto.SlotOptionsView.SlotOption;
import org.birdbro.lumen.us.station.entity.UsRegistrationExt;
import org.birdbro.lumen.us.station.hook.UsRegistrationExtHolder;
import org.birdbro.lumen.us.station.mapper.UsRegistrationExtMapper;
import org.birdbro.lumen.us.station.service.RegistrationOrderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The US registration business service implementation (us-station-registration-sev task
 * 3.2, design D6/D7). Recorded decisions:
 *
 * <ol>
 *   <li>Create is NOT transactional here on purpose: the patient-registry port resolves
 *       over HTTP BEFORE any transaction opens (a remote call must never hold a local
 *       transaction open - the kernel hook contract's warning, design D8); the kernel
 *       {@code registerOrder} then runs the ONE registration transaction (aggregate +
 *       accession + the ext hook inside it).</li>
 *   <li>The identity comes ONLY from the port adapter (the kernel contract): ambiguous
 *       candidates / missing patUid refuse in the adapter BEFORE any write; the kernel
 *       re-guards downstream (two independent guards on the same invariant).</li>
 *   <li>The snapshot combines the DELIVERED archive fields (the adapter's port payload)
 *       with the body's exam-time demographics (patient decision #4 - the exam-time
 *       snapshot is taken at registration); the kernel keeps a caller-provided snapshot
 *       verbatim.</li>
 *   <li>The ext block rides the kernel {@code RegistrationHook} seam: stashed
 *       thread-locally before {@code registerOrder}, drained by {@code UsRegistrationHook}
 *       INSIDE the registration transaction, cleared in a finally so a refused
 *       registration never leaks the block onto a pooled servlet thread.</li>
 *   <li>State transitions go through the kernel state machine ONLY (the status column's
 *       single writer): 登记 = BOOKED -&gt; REGISTERED; the cancel branch splits by
 *       stage (BOOKED -&gt; BOOKING_CANCELLED, otherwise -&gt; CANCELLED) and every
 *       illegal jump surfaces the kernel refusal VERBATIM with the stored status
 *       unchanged. A missing order reads the kernel's own A0400 message shape.</li>
 *   <li>The page query rides the kernel {@code ExamOrderMapper} (the raw persistence
 *       surface; the status column stays untouched by reads) + one batched ext load -
 *       the extension rides the view without kernel changes.</li>
 * </ol>
 *
 * @author birdbro
 */
@Service
public class RegistrationOrderServiceImpl implements RegistrationOrderService {

    private final PatientRegistryPortAdapter patientRegistryPortAdapter;
    private final ExamOrderRegistrationService examOrderRegistrationService;
    private final ExamOrderStateMachineService examOrderStateMachineService;
    private final ExamOrderMapper examOrderMapper;
    private final UsRegistrationExtMapper usRegistrationExtMapper;
    private final PreRegistrationPolicy preRegistrationPolicy;

    /**
     * The order operation-log writer (user ruling 2026-12-08: 登记/登记单修改/取消
     * all leave rows on the order's full-lifecycle log). Additive DI (the house
     * never-modify rule) - the documented LogController precedent.
     */
    @org.springframework.beans.factory.annotation.Autowired
    private org.birdbro.lumen.core.exam.mapper.OrderOperationLogMapper orderOperationLogMapper;
    private final ExamSlotCapacityService examSlotCapacityService;
    private final ExamSlotConfigMapper examSlotConfigMapper;
    private final TransactionTemplate transactionTemplate;
    private final SystemRoomApi systemRoomApi;
    private final UsStationProperties stationProperties;

    /** The create path's strict window format (us-slot-options-window-fix D3) - the
     *  same HH:mm contract as the kernel capacity service's private formatter. */
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    public RegistrationOrderServiceImpl(
            PatientRegistryPortAdapter patientRegistryPortAdapter,
            ExamOrderRegistrationService examOrderRegistrationService,
            ExamOrderStateMachineService examOrderStateMachineService,
            ExamOrderMapper examOrderMapper,
            UsRegistrationExtMapper usRegistrationExtMapper,
            PreRegistrationPolicy preRegistrationPolicy,
            ExamSlotCapacityService examSlotCapacityService,
            ExamSlotConfigMapper examSlotConfigMapper,
            PlatformTransactionManager transactionManager,
            SystemRoomApi systemRoomApi,
            UsStationProperties stationProperties) {
        this.patientRegistryPortAdapter = patientRegistryPortAdapter;
        this.examOrderRegistrationService = examOrderRegistrationService;
        this.examOrderStateMachineService = examOrderStateMachineService;
        this.examOrderMapper = examOrderMapper;
        this.usRegistrationExtMapper = usRegistrationExtMapper;
        this.preRegistrationPolicy = preRegistrationPolicy;
        this.examSlotCapacityService = examSlotCapacityService;
        this.examSlotConfigMapper = examSlotConfigMapper;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.systemRoomApi = systemRoomApi;
        this.stationProperties = stationProperties;
    }

    /**
     * The kernel amendment entry (us-order-edit-sev batch 1) - the amendment host's
     * ONE write entry. Additive DI (the house never-modify rule): the create-path
     * constructor stays byte-identical, so the batch-2 dependency rides an
     * {@code @Autowired} field (the documented {@code LogController} precedent).
     */
    @Autowired
    private ExamOrderAmendmentService examOrderAmendmentService;

    /**
     * The user-directory internal client (us-order-registrar-column): the 检查医生
     * column's data source. Additive DI (the house never-modify rule): the create-path
     * constructor stays byte-identical, so this dependency rides an
     * {@code @Autowired} field (the documented {@code LogController} precedent).
     */
    @Autowired
    private org.birdbro.lumen.feign.system.SystemUserApi systemUserApi;

    /**
     * The setting exam-item catalog internal client (us-order-type-body-projection): the
     * 检查类型/检查部位 columns' data source. Additive DI (the house never-modify rule): the
     * create-path constructor stays byte-identical, so this dependency rides an
     * {@code @Autowired} field (the documented {@code LogController} precedent).
     */
    @Autowired
    private org.birdbro.lumen.feign.system.SettingExamItemApi settingExamItemApi;

    @Override
    public PatientLookupResult resolveLookup(PatientResolveOrRegisterRequest query) {
        return patientRegistryPortAdapter.lookup(query);
    }

    @Override
    public RegistrationCreateResult create(RegistrationCreateRequest request) {
        // (0) the exam-room gate (us-order-exam-room: 检查室必选, user ruling
        // 2026-11-26) - the FIRST step, before even the patient port resolve, so a bad
        // room persists NOTHING anywhere (not even a patient archive). The validation
        // read is a REMOTE call and stays OUTSIDE any transaction (kernel design D8);
        // its Sentinel fallback fails CLOSED (throws - a roomless/unverifiable create
        // is refused, never stamped unverifiable). The validated detail rides on (the
        // device snapshot source, user ruling 2026-12-08).
        RoomDetailDto room = requireValidRoom(request.getRoomId());

        // (1) the port resolve-or-register - the ONLY identity source; the adapter
        // refuses incomplete results before any order row is written. It stays OUTSIDE
        // any transaction (kernel design D8 - a remote call never holds a local tx).
        PatientIdentity identity = patientRegistryPortAdapter.resolveOrRegister(
                toPortRequest(request));

        // (2) the ext block rides the kernel hook seam (inside the registration
        // transaction - a hook failure rolls the whole registration back). The entity
        // binds the client body 1:1 (kept by design), but the AUDIT columns are
        // SERVER-OWNED (B3 review Minor-1): a client-posted deleted=1 must never
        // persist (the row would arrive soft-deleted), and create/update stamps belong
        // to the meta-fill security header + the DB defaults, never the body - so the
        // stashed ext is stripped of them right here, before the hook persists it.
        UsRegistrationExt ext = request.getExt();
        if (ext != null) {
            ext.setDeleted(null);
            ext.setCreateBy(null);
            ext.setUpdateBy(null);
            ext.setCreateTime(null);
            ext.setUpdateTime(null);
        }
        UsRegistrationExtHolder.set(ext);
        try {
            if (request.getBookingTime() == null) {
                // (3a) the WALK-IN path: 提交即登记 (拍板 02-B) - REGISTERED directly
                // (us-prereg-as-registered: deriveEntryStatus retires from the us flow,
                // its kernel semantics re-anchored to always-REGISTERED); no slot-config machinery
                // is touched (an unconfigured modality never blocks a walk-in). The
                // category stamp is SERVER-OWNED - the request DTO carries no
                // registrationType property, so the body can never set it.
                ExamOrder order = newOrder(request, identity, room);
                order.setStatus(ExamOrderStatus.REGISTERED);
                order.setRegistrationType(ExamRegistrationType.WALK_IN);
                // us-walkin-exam-anchor (user ruling 2026-12-01): booking_time is the
                // FIXED 检查时间 column (the diagnosis worklist queries it directly) -
                // the walk-in stamps the registration moment, never NULL; the slot
                // occupancy counts exclude the WALK_IN category in exchange
                order.setBookingTime(new Date());
                Integer orderId = examOrderRegistrationService.registerOrder(
                        identity, order, new ExamExecution(), new ExamReport());
                logOperation(orderId, null, "REGISTER", "WALK_IN");
                return toResult(order, orderId);
            }
            // (3b) the PRE-REGISTRATION path (us-registration-redesign-api design
            // D1): the capacity dance + the aggregate registration in ONE caller
            // transaction - the kernel validate's FOR UPDATE config-row lock (D7)
            // serializes same-slot creates and any refusal rolls everything back
            return transactionTemplate.execute(tx ->
                    registerPreRegistration(request, identity, room));
        } finally {
            UsRegistrationExtHolder.clear();
        }
    }

    /** The create result from the just-registered document (the derived state echo). */
    private RegistrationCreateResult toResult(ExamOrder order, Integer orderId) {
        return RegistrationCreateResult.builder()
                .orderId(orderId)
                .accessionNo(order.getAccessionNo())
                .status(order.getStatus())
                .registrationType(order.getRegistrationType())
                .bookingTime(order.getBookingTime())
                .build();
    }

    /** Builds the order document from the body (the entry state set by the caller path). */
    private ExamOrder newOrder(RegistrationCreateRequest request, PatientIdentity identity,
            RoomDetailDto room) {
        ExamOrder order = new ExamOrder();
        order.setExamItems(request.getExamItems());
        order.setEmgFlag(request.getEmgFlag());
        order.setPatientSnapshot(buildSnapshot(request, identity));
        order.setBookingTime(request.getBookingTime());
        // the room anchor (us-order-exam-room): ONE stamp point for BOTH entry branches
        // (the validation already ran at the create() head - this trusts the gate)
        order.setRoomId(request.getRoomId());
        // the device snapshot (user ruling 2026-12-08): the room's CURRENT binding
        // frozen onto the order - a later rebind must never rewrite history
        order.setDeviceId(room.getDevId());
        order.setDeviceName(room.getDevName());
        return order;
    }

    /**
     * The composed pre-registration create (design D1 - the kernel flow-test reference
     * composition): guard the past BEFORE the count (D4), lock the config row FOR
     * UPDATE, resolve the slot window, count the live NOT-CANCELLED orders scoped by
     * the first item's modality (未取消即占位, us-prereg-as-registered), validate,
     * then stamp REGISTERED/PRE_REGISTERED and register INSIDE the same transaction.
     */
    private RegistrationCreateResult registerPreRegistration(RegistrationCreateRequest request,
            PatientIdentity identity, RoomDetailDto room) {
        ExamOrder order = newOrder(request, identity, room);
        Date dbNow = examSlotConfigMapper.selectDbNow();
        preRegistrationPolicy.requireFutureBooking(request.getBookingTime(), dbNow);
        String modality = firstExamItemModality(request.getExamItems());
        ExamSlotConfig config = examSlotConfigMapper.selectOne(
                new LambdaQueryWrapper<ExamSlotConfig>()
                        .eq(ExamSlotConfig::getModality, modality)
                        .last("FOR UPDATE"));
        SlotWindowBounds bounds = examSlotCapacityService.resolveSlotWindow(config,
                request.getBookingTime());
        // 未取消即占位 (us-prereg-as-registered): the occupancy counts live
        // not-cancelled orders in the window - the reservation survives every live
        // stage (the retired predicate counted BOOKED rows only)
        int occupancy = examOrderMapper.selectCount(new LambdaQueryWrapper<ExamOrder>()
                .notIn(ExamOrder::getStatus, ExamOrderStatus.CANCELLED)
                // us-walkin-exam-anchor (2026-12-01): the WALK_IN category never occupies
                // a slot - its anchor is the registration moment (non-NULL post-ruling),
                // so the count must scope by category, not anchor null-ness
                .ne(ExamOrder::getRegistrationType, ExamRegistrationType.WALK_IN)
                .ge(ExamOrder::getBookingTime, bounds.getWindowStart())
                .lt(ExamOrder::getBookingTime, bounds.getWindowEnd())
                .apply("exam_items->0->>'modality' = {0}", modality))
                .intValue();
        examSlotCapacityService.validatePreregistration(modality, request.getBookingTime(),
                occupancy);
        // 预登记=已登记 (us-prereg-as-registered, user ruling 2026-11-24): a future slot
        // enters REGISTERED too - the slot anchor records the appointment, not a pending
        // state; the category stamp marks the pre-registration branch.
        order.setStatus(ExamOrderStatus.REGISTERED);
        order.setRegistrationType(ExamRegistrationType.PRE_REGISTERED);
        Integer orderId = examOrderRegistrationService.registerOrder(
                identity, order, new ExamExecution(), new ExamReport());
        logOperation(orderId, null, "REGISTER", "PRE_REGISTERED");
        return toResult(order, orderId);
    }

    @Override
    public SlotOptionsView slotOptions(String date, String modality) {
        // the strict date anchor (A0400 on garbage - the endpoint is a booking aid,
        // not a general calendar)
        LocalDate day;
        try {
            day = LocalDate.parse(StrUtil.trimToEmpty(date));
        } catch (RuntimeException parseFailure) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "预约日期格式无效: " + date + "（应为 yyyy-MM-dd）");
        }
        // the modality's LIVE config, read-only (no FOR UPDATE - the serialization
        // point stays create-side; a stale read only costs a gray/white tint)
        ExamSlotConfig config = examSlotConfigMapper.selectOne(
                new LambdaQueryWrapper<ExamSlotConfig>()
                        .eq(ExamSlotConfig::getModality, modality));
        if (config == null || CollUtil.isEmpty(config.getOpenWindows())
                || config.getGranularityMinutes() == null || config.getGranularityMinutes() <= 0) {
            return SlotOptionsView.builder().configured(false).slots(Collections.emptyList()).build();
        }
        final int granularity = config.getGranularityMinutes();
        // the create's parse contract mirrored (us-slot-options-window-fix design D3,
        // review-revised): strict trimmed HH:mm, and the create validates windows
        // LAZILY in order - a booking is accepted by the first containing VALID
        // window and a malformed window refuses any booking that reaches it. The
        // read dead-ends at the first malformed window: it and every later window
        // are unreachable for acceptance and never advertised; the valid windows
        // before it stay offered (a [bad-first] config answers empty, not a refusal).
        List<int[]> windows = new ArrayList<>();
        for (SlotWindow window : config.getOpenWindows()) {
            LocalTime open = parseHhMmStrict(window == null ? null : window.getStart());
            LocalTime close = parseHhMmStrict(window == null ? null : window.getEnd());
            if (open == null || close == null || !close.isAfter(open)) {
                break;
            }
            windows.add(new int[]{open.getHour() * 60 + open.getMinute(),
                    close.getHour() * 60 + close.getMinute()});
        }
        // (dead-end stops HERE - windows after the first malformed one are dead for
        // the create and never reach the enumeration below)
        // the candidate grid points across the valid windows, in day-minute integers
        // (design D1/D2): the create's bookable set - grid points t with
        // start <= t < end, the occupancy cell [t, t+g) identical to the create's
        // floored window. int arithmetic makes termination structural (no LocalTime
        // wrap-around, the 1440/720 granularities cannot pin the loop)
        // a TreeSet: stored windows may overlap or arrive out of order - the offered
        // grid is the sorted, deduped union (review round 2, 2026-11-26: the web
        // groups by start and keys rows on slot.start)
        java.util.TreeSet<Integer> cellStarts = new java.util.TreeSet<>();
        int maxCellEnd = 0;
        for (int[] span : windows) {
            int first = ((span[0] + granularity - 1) / granularity) * granularity;
            for (int t = first; t < span[1]; t += granularity) {
                cellStarts.add(t);
                maxCellEnd = Math.max(maxCellEnd, t + granularity);
            }
        }
        // nothing bookable behind a dead-ended/misaligned grid - answer empty before
        // any DB round trip (review round 2: the dbNow probe is not free)
        if (cellStarts.isEmpty()) {
            return SlotOptionsView.builder().configured(true)
                    .slots(Collections.emptyList()).build();
        }
        // ONE span load (design D4, review-revised): bookings bucket by ABSOLUTE
        // minutes from dayStart, and the span extends past midnight to the largest
        // cell end - granularities that do not divide 1440 (e.g. 50) put the last
        // cell's tail on the next day, and the tail counts exactly as the create's
        // [t, t+g) range query does
        Map<Integer, Integer> bookedByCell = new HashMap<>();
        if (maxCellEnd > 0) {
            Date dayStartTs = java.sql.Timestamp.valueOf(day.atStartOfDay());
            Date spanEndTs = java.sql.Timestamp.valueOf(day.atStartOfDay().plusMinutes(maxCellEnd));
            for (ExamOrder row : examOrderMapper.selectList(new LambdaQueryWrapper<ExamOrder>()
                    .select(ExamOrder::getBookingTime)
                    .notIn(ExamOrder::getStatus, ExamOrderStatus.CANCELLED)
                    // us-walkin-exam-anchor (2026-12-01): the SAME category scope as the
                    // create/amend dances - a stamped walk-in never grays a slot cell
                    .ne(ExamOrder::getRegistrationType, ExamRegistrationType.WALK_IN)
                    .ge(ExamOrder::getBookingTime, dayStartTs)
                    .lt(ExamOrder::getBookingTime, spanEndTs)
                    .apply("exam_items->0->>'modality' = {0}", modality))) {
                Date bookingTime = row.getBookingTime();
                if (bookingTime == null) {
                    continue;
                }
                LocalDateTime booking = LocalDateTime.ofInstant(bookingTime.toInstant(),
                        ZoneId.systemDefault());
                int absMinutes = (int) Duration.between(day.atStartOfDay(), booking).toMinutes();
                bookedByCell.merge((absMinutes / granularity) * granularity, 1, Integer::sum);
            }
        }
        // the create's future-only guard mirrored (design D2): a slot is offered only
        // when its start is strictly after the DB clock (requireFutureBooking refuses
        // anything else - a past date offers nothing)
        Date dbNow = examSlotConfigMapper.selectDbNow();
        List<SlotOption> slots = new ArrayList<>();
        for (int t : cellStarts) {
            java.sql.Timestamp slotStart = java.sql.Timestamp.valueOf(day.atStartOfDay().plusMinutes(t));
            if (!slotStart.after(dbNow)) {
                continue;
            }
            slots.add(SlotOption.builder()
                    .start(day.atStartOfDay().plusMinutes(t).toLocalTime().toString())
                    .end(day.atStartOfDay().plusMinutes(t + granularity).toLocalTime().toString())
                    .booked(bookedByCell.getOrDefault(t, 0))
                    .capacity(config.getSlotCapacity() == null ? 0 : config.getSlotCapacity())
                    .build());
        }
        return SlotOptionsView.builder().configured(true).slots(slots).build();
    }

    /**
     * The create path's strict window parse (us-slot-options-window-fix design D3):
     * trimmed {@code HH:mm} only, blank/malformed returns null (the caller fails
     * closed). The same contract as the kernel capacity service's {@code parseHhMm} -
     * one dialect, locally defined because the kernel formatter is private.
     */
    private LocalTime parseHhMmStrict(String raw) {
        if (StrUtil.isBlank(raw)) {
            return null;
        }
        try {
            return LocalTime.parse(raw.trim(), HH_MM);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    @Override
    public IPage<RegistrationOrderView> page(RegistrationOrderPageQuery query) {
        IPage<ExamOrder> orders = examOrderMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()),
                wideQueryWrapper(query));

        // one batched ext load against the page's order ids (the 1:1 extension rides
        // the view; orders without a row carry null ext fields)
        List<Integer> orderIds = orders.getRecords().stream()
                .map(ExamOrder::getId)
                .collect(Collectors.toList());
        Map<Integer, UsRegistrationExt> extByOrderId = orderIds.isEmpty()
                ? Collections.emptyMap()
                : usRegistrationExtMapper.selectList(new LambdaQueryWrapper<UsRegistrationExt>()
                                .in(UsRegistrationExt::getOrderId, orderIds))
                        .stream()
                        .collect(Collectors.toMap(UsRegistrationExt::getOrderId,
                                Function.identity()));
        return applyExamCatalogJoin(applyRegistrarNames(applyRoomNames(
                orders.convert(order -> toView(order, extByOrderId.get(order.getId()))))));
    }

    /**
     * The read-time room-name join (us-order-exam-room): the station's room universe
     * is exactly its department directory (create-time validation scopes every stamped
     * roomId into it), so ONE directory read resolves the whole page. The degraded
     * bands (no binding / adapter fallback / null envelope) leave the names null - the
     * UI renders '—' and never guesses.
     */
    private IPage<RegistrationOrderView> applyRoomNames(IPage<RegistrationOrderView> views) {
        boolean anyRoom = views.getRecords().stream()
                .anyMatch((view) -> view.getRoomId() != null);
        if (!anyRoom) {
            return views;
        }
        Long deptId = stationProperties.getStationDeptId();
        if (deptId == null) {
            return views;
        }
        org.birdbro.common.core.R<List<RoomSummaryDto>> answer =
                systemRoomApi.listInternal(deptId.intValue());
        if (answer == null || CollUtil.isEmpty(answer.getData())) {
            return views;
        }
        Map<Integer, String> nameByRoomId = answer.getData().stream()
                .collect(Collectors.toMap(RoomSummaryDto::getId, RoomSummaryDto::getName,
                        (first, second) -> first));
        views.getRecords().forEach((view) -> {
            if (view.getRoomId() != null) {
                view.setRoomName(nameByRoomId.get(view.getRoomId()));
            }
        });
        return views;
    }

    /**
     * The read-time registrar-name join (us-order-registrar-column): the 检查医生
     * column reads the order's {@code create_by} registrar through the system user
     * directory — ONE batched call resolves the whole page's DISTINCT uid set (the
     * room-name join precedent; never one call per row). The degraded bands (a page of
     * legacy rows, the fallback's honest empty list, a null envelope) leave the names
     * null — the UI renders '—' and never guesses; the page NEVER fails on an
     * unresolvable uid.
     */
    private IPage<RegistrationOrderView> applyRegistrarNames(IPage<RegistrationOrderView> views) {
        List<Integer> uids = views.getRecords().stream()
                .map(RegistrationOrderView::getCreateBy)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (CollUtil.isEmpty(uids)) {
            return views;
        }
        org.birdbro.common.core.R<List<org.birdbro.lumen.feign.system.UserInternalSummary>> answer =
                systemUserApi.listInternalByIds(uids);
        if (answer == null || CollUtil.isEmpty(answer.getData())) {
            return views;
        }
        Map<Integer, String> nameByUid = answer.getData().stream()
                .collect(Collectors.toMap(
                        org.birdbro.lumen.feign.system.UserInternalSummary::getId,
                        org.birdbro.lumen.feign.system.UserInternalSummary::getName,
                        (first, second) -> first));
        views.getRecords().forEach((view) -> {
            if (view.getCreateBy() != null) {
                view.setRegistrarName(nameByUid.get(view.getCreateBy()));
            }
        });
        return views;
    }

    /**
     * The read-time exam-catalog join (us-order-type-body-projection tasks 3.1-3.3,
     * design D5): the 检查类型/检查部位 display projections resolve the order rows'
     * {@code examItems} item ids through the setting exam-item catalog — ONE batched
     * call resolves the whole page's DISTINCT itemId set (the registrar-name join
     * precedent; never one call per row). Per row the resolved modality tokens and the
     * non-null body names aggregate DISTINCT in the row's input order joined 「、」
     * (LinkedHashSet); a page with no item refs returns untouched (no call), and every
     * degraded band (a dangling/deleted itemId, the fallback's honest empty list, a
     * null envelope) leaves both fields null — the UI renders '—' and never guesses;
     * the page NEVER fails on an unresolvable item id. A null/blank token or body name
     * never joins (a null inside the join would render the literal 'null').
     */
    private IPage<RegistrationOrderView> applyExamCatalogJoin(IPage<RegistrationOrderView> views) {
        List<Integer> itemIds = views.getRecords().stream()
                .map(RegistrationOrderView::getExamItems)
                .filter(java.util.Objects::nonNull)
                .flatMap(java.util.List::stream)
                .filter(java.util.Objects::nonNull)
                .map(org.birdbro.lumen.core.exam.entity.ExamItemRef::getItemId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (CollUtil.isEmpty(itemIds)) {
            return views;
        }
        org.birdbro.common.core.R<List<org.birdbro.lumen.feign.system.ExamItemInternalSummary>>
                answer = settingExamItemApi.listInternalByIds(itemIds);
        if (answer == null || CollUtil.isEmpty(answer.getData())) {
            return views;
        }
        Map<Integer, org.birdbro.lumen.feign.system.ExamItemInternalSummary> summaryByItemId =
                answer.getData().stream()
                        .filter(java.util.Objects::nonNull)
                        .filter(summary -> summary.getId() != null)
                        .collect(Collectors.toMap(
                                org.birdbro.lumen.feign.system.ExamItemInternalSummary::getId,
                                Function.identity(),
                                (first, second) -> first));
        views.getRecords().forEach((view) -> {
            java.util.LinkedHashSet<String> modalities = new java.util.LinkedHashSet<>();
            java.util.LinkedHashSet<String> bodies = new java.util.LinkedHashSet<>();
            if (CollUtil.isNotEmpty(view.getExamItems())) {
                for (org.birdbro.lumen.core.exam.entity.ExamItemRef ref : view.getExamItems()) {
                    if (ref == null || ref.getItemId() == null) {
                        continue;
                    }
                    org.birdbro.lumen.feign.system.ExamItemInternalSummary summary =
                            summaryByItemId.get(ref.getItemId());
                    if (summary == null) {
                        continue;
                    }
                    if (StrUtil.isNotBlank(summary.getModality())) {
                        modalities.add(summary.getModality());
                    }
                    if (StrUtil.isNotBlank(summary.getBodyName())) {
                        bodies.add(summary.getBodyName());
                    }
                }
            }
            if (CollUtil.isNotEmpty(modalities)) {
                view.setExamType(String.join("、", modalities));
            }
            if (CollUtil.isNotEmpty(bodies)) {
                view.setExamBody(String.join("、", bodies));
            }
        });
        return views;
    }

    @Override
    public Map<String, Long> statusCounts(RegistrationOrderPageQuery query) {
        // the SAME wrapper MINUS the status condition (design D5); one group-by count,
        // zero-filled across all six states so the chips render the full meter
        com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ExamOrder> counts =
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ExamOrder>()
                        .select("status", "COUNT(*) AS cnt");
        appendWideConditions(counts, query, false);
        counts.groupBy("status");
        Map<String, Long> meter = new java.util.LinkedHashMap<>();
        for (ExamOrderStatus status : ExamOrderStatus.values()) {
            meter.put(status.name(), 0L);
        }
        examOrderMapper.selectMaps(counts).forEach(row -> {
            Object status = row.get("status");
            Object cnt = row.get("cnt");
            if (status != null && cnt != null) {
                meter.put(String.valueOf(status),
                        ((Number) cnt).longValue());
            }
        });
        return meter;
    }

    /**
     * The ext reach for the 申请时间 date-level bound (us-order-query-extend-2; round-trip
     * hardening per design D3, batch-1 review): a 1:1 EXISTS over us_registration_ext
     * (order_id is the PK). The bare shape regex alone would admit calendar-invalid
     * dates ({@code 2026-13-01}, {@code 2026-02-31}, {@code 0000-01-01}) whose date
     * conversion THROWS - and the suite's calendar-invalid proof found {@code to_date}
     * itself throws on THIS server for month 13, day overflow AND year 0000 ({@code
     * date/time field value out of range}), so the "lenient to_date" premise does not
     * hold and the parse must never run on unproven input. The zero-throw construction
     * instead: a YEAR/MONTH/DAY-BOUNDED shape regex ({@code [1-9]\d{3}-(0[1-9]|1[0-2])-(0[1-9]|[12]\d|3[01])}
     * - years 1000-9999 (the server rejects year 0000 outright, and year 000x strings
     * then exclude by regex mismatch like any malformed value), month 01-12, day
     * 01-31), then the date built by ALWAYS-VALID arithmetic ({@code (YYYY-MM-01)::date
     * + (day-1)} - day 01 of any guarded month casts fine and +30 days never
     * overflows), bounded, and validated by a {@code to_char} round-trip equality that
     * rejects every day-rolled date ({@code 2026-02-31} constructs {@code 2026-03-03},
     * the round-trip mismatches, the row silently excludes). A null, blank, malformed,
     * or calendar-invalid value never matches and the construction never errors (the
     * "cast never errors" clause). {@link #HIS_APPLY_DATE_REACH} carries the EXISTS
     * opening + guard + the constructed date up to the comparison operator; the caller
     * appends the bound ({@code BETWEEN}/{@code >=}/{@code <=} against the valid Date
     * param) and {@link #HIS_APPLY_ROUNDTRIP} closes the EXISTS with the round-trip
     * equality.
     */
    private static final String HIS_APPLY_CONSTRUCTED =
            "(SUBSTRING(e.apply_time FROM 1 FOR 7) || '-01')::date"
            + " + (SUBSTRING(e.apply_time FROM 9 FOR 2)::int - 1)";

    private static final String HIS_APPLY_DATE_REACH =
            "EXISTS (SELECT 1 FROM us_registration_ext e WHERE e.order_id = exam_order.id"
            + " AND e.apply_time ~ '^[1-9]\\d{3}-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])'"
            + " AND " + HIS_APPLY_CONSTRUCTED;

    private static final String HIS_APPLY_ROUNDTRIP =
            " AND to_char(" + HIS_APPLY_CONSTRUCTED + ", 'YYYY-MM-DD')"
            + " = SUBSTRING(e.apply_time FROM 1 FOR 10))";

    /**
     * The wide-table predicate builder (design D4 - the 拍板 03-B RCP∪EIS union; widened by
     * us-order-query-extend 拍板 04/05 and us-order-query-extend-2): status multi-select
     * IN, accession/name LIKE, the patient-id EXACT / patient-source IN / card-no EXACT
     * jsonb snapshot conditions, the per-element exam-item name fuzzy, the 检查室
     * multi-select IN-set (room_id), the 检查时间 range bound on the exam-time anchor
     * COALESCE(booking_time, create_time) — 现场单 anchor the registration moment,
     * 预登记单 anchor their booked slot (到日出现在当日列表), the 登记时间 range bounding
     * create_time, the 报告医生/报告时间 truthful-empty placeholders (an honest 1 = 0
     * until the report-workflow proposal lands the report source), the 申请时间
     * date-level cast range over the ext apply_time free text, and the 申请医生/申请科室
     * contains filters over the ext columns. The params keep their names; every new key
     * rides THIS builder so the page and the status meter always match.
     */
    private com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ExamOrder> appendWideConditions(
            com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ExamOrder> wrapper,
            RegistrationOrderPageQuery query, boolean withStatus) {
        if (withStatus && CollUtil.isNotEmpty(query.getStatus())) {
            wrapper.in("status", query.getStatus());
        }
        // the rail quick-search (user ruling 2026-11-26): ONE text box OR-matching the
        // identity handles - name / accession (检查号; the v1 影像号 rides the accession
        // family) / snapshot patId / cardNo - AND-composed with the other wide
        // conditions as usual (the counts ride the same builder, the meter narrows too)
        wrapper.and(StrUtil.isNotBlank(query.getKeyword()), w -> w
                .apply("patient_snapshot->>'name' LIKE {0}", "%" + query.getKeyword() + "%")
                .or().like("accession_no", query.getKeyword())
                .or().apply("patient_snapshot->>'patId' LIKE {0}", "%" + query.getKeyword() + "%")
                .or().apply("patient_snapshot->>'cardNo' LIKE {0}", "%" + query.getKeyword() + "%"));
        wrapper.like(StrUtil.isNotBlank(query.getAccessionNo()), "accession_no",
                        query.getAccessionNo())
                .apply(StrUtil.isNotBlank(query.getPatientName()),
                        "patient_snapshot->>'name' LIKE {0}",
                        "%" + query.getPatientName() + "%")
                .apply(StrUtil.isNotBlank(query.getPatientId()),
                        "patient_snapshot->>'patId' = {0}", query.getPatientId())
                // us-order-query-extend-2: the patient-source condition widens to the
                // multi-select IN-set over the snapshot key (any listed source matches;
                // the one-element scalar survives as the wire-compat case)
                .in(CollUtil.isNotEmpty(query.getPatientSource()),
                        "patient_snapshot->>'patientSource'", query.getPatientSource())
                .apply(StrUtil.isNotBlank(query.getCardNo()),
                        "patient_snapshot->>'cardNo' = {0}", query.getCardNo())
                .apply(StrUtil.isNotBlank(query.getExamItemName()),
                        "EXISTS (SELECT 1 FROM jsonb_array_elements(exam_items) e"
                        + " WHERE e->>'itemName' LIKE {0})",
                        "%" + query.getExamItemName() + "%")
                // us-order-query-extend 拍板 04-A widened in place by us-order-query-extend-2:
                // the 检查室 MULTI-select IN-set (comma-joined binding; the one-element
                // scalar is the wire-compat case; an absent/EMPTY set applies no filter,
                // and legacy null-room rows never match a non-empty set) - rides the same
                // builder so the meter narrows with the list
                .in(CollUtil.isNotEmpty(query.getRoomId()), "room_id", query.getRoomId());
        // us-order-query-extend 拍板 05-A: the time range bounds the exam-time anchor
        // COALESCE(booking_time, create_time) - a 预登记单 anchors its booked slot (the
        // 到日出现在当日列表 promise), a 现场单 its registration moment; the param names
        // stay applyTimeStart/End (zero contract change). Positional binds through
        // apply() keep the range user input parameterized (the jsonb-condition idiom);
        // COALESCE is total over the nullable booking_time, so no NULL-trap.
        wrapper.apply(query.getApplyTimeStart() != null,
                        "COALESCE(booking_time, create_time) >= {0}", query.getApplyTimeStart())
                .apply(query.getApplyTimeEnd() != null,
                        "COALESCE(booking_time, create_time) <= {0}", query.getApplyTimeEnd());
        // us-order-query-extend-2: the 登记时间 range bounds create_time - the audit
        // registration moment, independent of the 检查时间 anchor (the anchor keeps the
        // applyTime* names; this family rides its own)
        wrapper.apply(query.getCreateTimeStart() != null, "create_time >= {0}",
                        query.getCreateTimeStart())
                .apply(query.getCreateTimeEnd() != null, "create_time <= {0}",
                        query.getCreateTimeEnd());
        // us-order-query-extend-2 (占位定契约): the report params BIND but NO order
        // carries a report source yet - a report-doctor or report-time condition
        // truthfully matches ZERO rows (the honest empty match, never a silent no-op);
        // the report-workflow proposal swaps THIS predicate onto the real columns with
        // the same param names
        wrapper.apply(StrUtil.isNotBlank(query.getReportDoc())
                        || query.getReportTimeStart() != null
                        || query.getReportTimeEnd() != null,
                "1 = 0");
        // us-order-query-extend-2: the 申请时间 range bounds the ext apply_time varchar
        // free text at DATE level - the first 10 characters, guarded by the year/month/
        // day-bounded shape regex (years 1000-9999: the server rejects year 0000), the
        // date parsed by ALWAYS-VALID arithmetic ((YYYY-MM-01)::date + day-1 - to_date/
        // ::date THROW on this server for month 13, day overflow AND year 0000, the
        // suite's calendar-invalid proof), bounded, and validated by the to_char
        // round-trip equality that rejects every day-rolled date; malformed/blank/
        // calendar-invalid rows silently exclude and the construction never errors.
        // The param family hisApply* - the applyTime* names stay owned by the 检查时间
        // anchor. A single-ended range binds only its end (the anchor's independence
        // semantics).
        if (query.getHisApplyTimeStart() != null && query.getHisApplyTimeEnd() != null) {
            wrapper.apply(HIS_APPLY_DATE_REACH + " BETWEEN {0}::date AND {1}::date"
                            + HIS_APPLY_ROUNDTRIP,
                    query.getHisApplyTimeStart(), query.getHisApplyTimeEnd());
        } else if (query.getHisApplyTimeStart() != null) {
            wrapper.apply(HIS_APPLY_DATE_REACH + " >= {0}::date" + HIS_APPLY_ROUNDTRIP,
                    query.getHisApplyTimeStart());
        } else if (query.getHisApplyTimeEnd() != null) {
            wrapper.apply(HIS_APPLY_DATE_REACH + " <= {0}::date" + HIS_APPLY_ROUNDTRIP,
                    query.getHisApplyTimeEnd());
        }
        // us-order-query-extend-2: the 申请医生/申请科室 conditions contain-match (LIKE)
        // the ext varchar columns - HIS free text, the patient-name/exam-item precedent;
        // an order without an ext row carries no HIS origin and never matches
        wrapper.apply(StrUtil.isNotBlank(query.getHisApplyDoctor()),
                        "EXISTS (SELECT 1 FROM us_registration_ext e"
                        + " WHERE e.order_id = exam_order.id AND e.apply_doctor LIKE {0})",
                        "%" + query.getHisApplyDoctor() + "%")
                .apply(StrUtil.isNotBlank(query.getHisApplyDept()),
                        "EXISTS (SELECT 1 FROM us_registration_ext e"
                        + " WHERE e.order_id = exam_order.id AND e.apply_dept LIKE {0})",
                        "%" + query.getHisApplyDept() + "%");
        return wrapper;
    }

    /** The page's wrapper: the wide conditions + the status multi-select, id desc.
     *  String-column route throughout (the enum values bind through the house
     *  enum-name handler exactly like the typed lambda route). */
    private com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ExamOrder> wideQueryWrapper(
            RegistrationOrderPageQuery query) {
        com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ExamOrder> wrapper =
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ExamOrder>()
                        .orderByDesc("id");
        appendWideConditions(wrapper, query, true);
        return wrapper;
    }

    @Override
    public ExamOrderStatus cancel(Integer orderId, String reason) {
        // the six-state machine has ONE cancel landing (user ruling 2026-11-26) - the
        // kernel refuses the illegal shapes verbatim, the stored status stays unchanged
        ExamOrderStatus cancelled = examOrderStateMachineService.transition(orderId,
                ExamOrderStatus.CANCELLED, reason);
        logOperation(orderId, null, "CANCEL", reason);
        return cancelled;
    }

    @Override
    public RegistrationOrderView amendOrder(Integer orderId, RegistrationAmendRequest request) {
        // (0) the exam-room gate - the create path's SAME shared private step, reused
        // verbatim (us-order-edit-sev design D3): exists + enabled + the station's
        // department, refusals 检查室不能为空 / 检查室不存在或未启用 with NOTHING
        // persisted. The validation read is a REMOTE call and stays OUTSIDE any
        // transaction (kernel design D8); its Sentinel fallback fails CLOSED (throws -
        // an unverifiable room refuses, never stamps unverifiable). The validated
        // detail rides on (the device snapshot's re-stamp source).
        RoomDetailDto room = requireValidRoom(request.getRoomId());

        // (1) ONE host transaction: the fixed-anchor shapes (us-walkin-exam-anchor,
        // 2026-12-01) - a NULL request is the 清约 (re-anchor to create_time, NO dance -
        // the anchor never regresses to NULL); an anchor-equal request is the no-change
        // edit (NO dance - the walk-in's own past anchor must not hit the future-guard);
        // a CHANGED anchor runs the full slot dance (design D2) - then the kernel
        // amendment (REQUIRED propagation - it joins THIS transaction and re-checks the
        // REGISTERED gate inside it, the D6 concurrency posture) and the ext 1:1
        // full-replace (design D4). A refusal anywhere rolls everything back.
        ExamOrder amended = transactionTemplate.execute(tx -> {
            ExamOrder current = examOrderMapper.selectById(orderId);
            // the AMEND row's diff (us-operation-log D1): read against the STORED row
            // BEFORE the patch merge / ext upsert below mutate anything
            UsRegistrationExt storedExt = usRegistrationExtMapper.selectById(orderId);
            List<org.birdbro.lumen.core.exam.entity.OperationFieldChange> amendChanges =
                    amendDiffChanges(current, request, storedExt);
            String amendDetail = formatAmendDetail(amendChanges);
            Date finalAnchor;
            if (request.getBookingTime() == null) {
                // 清约: the fixed anchor re-stamps the registration moment (the
                // kernel's derivation reads the past shape -> WALK_IN, the spec's flip)
                finalAnchor = current.getCreateTime();
            } else if (anchorUnchanged(request.getBookingTime(), current.getBookingTime())) {
                finalAnchor = request.getBookingTime();
            } else {
                runAmendSlotDance(orderId, request);
                finalAnchor = request.getBookingTime();
            }
            ExamOrder amendedOrder = examOrderAmendmentService.amend(orderId,
                    request.getExamItems(), request.getRoomId(), finalAnchor,
                    request.getEmgFlag());
            // the device snapshot re-stamp (user ruling 2026-12-08): the amend re-points
            // the room, the device follows the room's CURRENT binding - an explicit-set
            // UPDATE (updateById drops nulls) so an unbound room CLEARS the snapshot
            examOrderMapper.update(null, new LambdaUpdateWrapper<ExamOrder>()
                    .eq(ExamOrder::getId, orderId)
                    .set(ExamOrder::getDeviceId, room.getDevId())
                    .set(ExamOrder::getDeviceName, room.getDevName()));
            // the patient-snapshot patch (user ruling 2026-12-08: the report page's
            // 信息修改写回 - the EIS ModifyInfoDialog shape): a field-level merge INTO
            // the stored jsonb (NULL fields ignored), the same transaction as the amend
            UsPatientSnapshotPatch snapshotPatch = request.getPatientSnapshot();
            if (snapshotPatch != null) {
                PatientSnapshot snapshot = examOrderMapper.selectById(orderId).getPatientSnapshot();
                if (snapshot == null) {
                    snapshot = new PatientSnapshot();
                }
                if (snapshotPatch.getName() != null) {
                    snapshot.setName(snapshotPatch.getName());
                }
                if (snapshotPatch.getGender() != null) {
                    snapshot.setGender(snapshotPatch.getGender());
                }
                if (snapshotPatch.getAge() != null) {
                    snapshot.setAge(snapshotPatch.getAge());
                }
                if (snapshotPatch.getPatId() != null) {
                    snapshot.setPatId(snapshotPatch.getPatId());
                }
                if (snapshotPatch.getCardNo() != null) {
                    snapshot.setCardNo(snapshotPatch.getCardNo());
                }
                if (snapshotPatch.getAdmissionNumber() != null) {
                    snapshot.setAdmissionNumber(snapshotPatch.getAdmissionNumber());
                }
                if (snapshotPatch.getBedNumber() != null) {
                    snapshot.setBedNumber(snapshotPatch.getBedNumber());
                }
                if (snapshotPatch.getPhone() != null) {
                    snapshot.setPhone(snapshotPatch.getPhone());
                }
                ExamOrder snapshotWrite = new ExamOrder();
                snapshotWrite.setId(orderId);
                snapshotWrite.setPatientSnapshot(snapshot);
                examOrderMapper.updateById(snapshotWrite);
            }
            upsertExt(orderId, request.getExt());
            logOperation(orderId, null, "AMEND", amendDetail, amendChanges);
            return amendedOrder;
        });

        // (2) the refreshed view row (design D4/D7) - the create page's view builder
        // path, built AFTER the transaction closes so the room-name directory read (a
        // remote call) never holds a transaction open (the create path's discipline)
        RegistrationOrderView view = toView(amended,
                usRegistrationExtMapper.selectById(orderId));
        applyRoomName(view);
        return view;
    }

    /**
     * The fixed-anchor change gate (us-walkin-exam-anchor design D3): the amend's slot
     * dance runs only when the request anchor DIFFERS from the stored one. MINUTE-
     * precision compare - the slot grid makes real anchors ≥30 minutes apart, while the
     * walk-in's stamped registration moment coexists within its create_time's minute (a
     * second-level compare would flake at the timestamp(0) truncation boundary).
     */
    private boolean anchorUnchanged(Date requested, Date stored) {
        if (requested == null || stored == null) {
            return false;
        }
        return DateUtil.format(requested, "yyyy-MM-dd HH:mm")
                .equals(DateUtil.format(stored, "yyyy-MM-dd HH:mm"));
    }

    /**
     * The amendment's slot dance (design D2) - the create path's
     * {@code registerPreRegistration} validation half mirrored: guard the past BEFORE
     * the count, lock the config row FOR UPDATE, resolve the slot window, count the
     * live NOT-CANCELLED orders scoped by the FIRST item's modality EXCLUDING the
     * amended order itself (the {@code .ne(id)} self-exclusion - a same-window re-save
     * never refuses against its own occupancy), then validate. The kernel validator
     * signature is UNTOUCHED - the caller-owned count is its contract.
     */
    private void runAmendSlotDance(Integer orderId, RegistrationAmendRequest request) {
        Date dbNow = examSlotConfigMapper.selectDbNow();
        preRegistrationPolicy.requireFutureBooking(request.getBookingTime(), dbNow);
        String modality = firstExamItemModality(request.getExamItems());
        ExamSlotConfig config = examSlotConfigMapper.selectOne(
                new LambdaQueryWrapper<ExamSlotConfig>()
                        .eq(ExamSlotConfig::getModality, modality)
                        .last("FOR UPDATE"));
        SlotWindowBounds bounds = examSlotCapacityService.resolveSlotWindow(config,
                request.getBookingTime());
        // 未取消即占位 (us-prereg-as-registered) + the D2 self-exclusion: the amended
        // order never counts itself, so its own current occupancy cannot refuse its
        // own re-save; a genuinely full slot still refuses 该时段已满
        int occupancy = examOrderMapper.selectCount(new LambdaQueryWrapper<ExamOrder>()
                .notIn(ExamOrder::getStatus, ExamOrderStatus.CANCELLED)
                // us-walkin-exam-anchor (2026-12-01): the create dance's category scope
                // mirrored - a stamped walk-in never inflates the amend's target slot
                .ne(ExamOrder::getRegistrationType, ExamRegistrationType.WALK_IN)
                .ge(ExamOrder::getBookingTime, bounds.getWindowStart())
                .lt(ExamOrder::getBookingTime, bounds.getWindowEnd())
                .apply("exam_items->0->>'modality' = {0}", modality)
                .ne(ExamOrder::getId, orderId))
                .intValue();
        examSlotCapacityService.validatePreregistration(modality, request.getBookingTime(),
                occupancy);
    }

    /**
     * The ext block's 1:1 full-replace (design D4): ALL business columns ride the
     * wrapper's EXPLICIT sets (a null-ignoring entity update could never CLEAR a value
     * the desk emptied - the kernel bookingTime lesson), the 1:1 anchor is the PATH id
     * (never a body-posted orderId), and the audit columns stay server-owned (the
     * create path's strip twin) - the meta-fill stamps the update through the patch
     * entity, the DB defaults own the insert. A null ext block carries no facts -
     * nothing is written.
     */
    private void upsertExt(Integer orderId, UsRegistrationExt ext) {
        if (ext == null) {
            return;
        }
        ext.setOrderId(orderId);
        ext.setDeleted(null);
        ext.setCreateBy(null);
        ext.setUpdateBy(null);
        ext.setCreateTime(null);
        ext.setUpdateTime(null);
        int updated = usRegistrationExtMapper.update(new UsRegistrationExt(),
                new LambdaUpdateWrapper<UsRegistrationExt>()
                        .eq(UsRegistrationExt::getOrderId, orderId)
                        .set(UsRegistrationExt::getPregnancyStatus, ext.getPregnancyStatus())
                        .set(UsRegistrationExt::getGestationalWeeks, ext.getGestationalWeeks())
                        .set(UsRegistrationExt::getNote, ext.getNote())
                        .set(UsRegistrationExt::getApplyDept, ext.getApplyDept())
                        .set(UsRegistrationExt::getApplyDoctor, ext.getApplyDoctor())
                        .set(UsRegistrationExt::getApplyTime, ext.getApplyTime())
                        .set(UsRegistrationExt::getApplyDeptId, ext.getApplyDeptId())
                        .set(UsRegistrationExt::getApplyDoctorId, ext.getApplyDoctorId()));
        if (updated == 0) {
            // the 1:1 row exists only for orders that carry US ext facts - the desk
            // filling the block on an ext-less order CREATES it (order_id = the path id)
            usRegistrationExtMapper.insert(ext);
        }
    }

    /**
     * The amend response's read-time room-name join (us-order-exam-room): the SAME
     * directory-read bands as the page's {@code applyRoomNames} - the station's room
     * universe is its department directory; the degraded bands (no anchor / no binding /
     * adapter fallback / null envelope / room gone from the directory) leave the name
     * null, the UI renders '—' and never guesses.
     */
    private void applyRoomName(RegistrationOrderView view) {
        if (view.getRoomId() == null) {
            return;
        }
        Long deptId = stationProperties.getStationDeptId();
        if (deptId == null) {
            return;
        }
        org.birdbro.common.core.R<List<RoomSummaryDto>> answer =
                systemRoomApi.listInternal(deptId.intValue());
        if (answer == null || CollUtil.isEmpty(answer.getData())) {
            return;
        }
        answer.getData().stream()
                .filter(room -> view.getRoomId().equals(room.getId()))
                .findFirst()
                .ifPresent(room -> view.setRoomName(room.getName()));
    }

    // ---------------------------------------------------------------- helpers

    /**
     * The create body -&gt; the kernel port request: the resolution chain's keys copy
     * 1:1 (idType/idNo/cardNo/name/gender/birthDate/phone) - birthDate joins as a
     * soft-match key (us-registration-birthdate-sev, specs/us-station "Birth Date
     * Capture"). The exam-time extras (age/patientSource/...) do NOT ride the port -
     * they join the snapshot instead.
     */
    private PatientRegistrationRequest toPortRequest(RegistrationCreateRequest request) {
        return PatientRegistrationRequest.builder()
                .idType(request.getIdType())
                .idNo(request.getIdNo())
                .cardNo(request.getCardNo())
                .name(request.getName())
                .gender(request.getGender())
                .birthDate(request.getBirthDate())
                .phone(request.getPhone())
                .build();
    }

    /**
     * The exam-time snapshot (patient decision #4): the delivered archive fields are the
     * base (the adapter's port payload), the body's exam-time demographics overlay, and
     * the body's demographics fill any gap the archive payload leaves.
     */
    private PatientSnapshot buildSnapshot(RegistrationCreateRequest request,
            PatientIdentity identity) {
        PatientSnapshot snapshot = identity.getSnapshot() != null
                ? identity.getSnapshot() : new PatientSnapshot();
        snapshot.setAge(request.getAge());
        snapshot.setPatientSource(request.getPatientSource());
        // the soft key stored into the snapshot so the card-no workbench query reads
        // exam_order directly (us-registration-redesign-api design D7 - the additive
        // jsonb key; pre-widening rows read null)
        snapshot.setCardNo(request.getCardNo());
        snapshot.setAdmissionNumber(request.getAdmissionNumber());
        snapshot.setBedNumber(request.getBedNumber());
        snapshot.setHeight(request.getHeight());
        snapshot.setWeight(request.getWeight());
        if (snapshot.getName() == null) {
            snapshot.setName(request.getName());
        }
        if (snapshot.getGender() == null) {
            snapshot.setGender(request.getGender());
        }
        if (snapshot.getPhone() == null) {
            snapshot.setPhone(request.getPhone());
        }
        return snapshot;
    }

    /** The order document + its ext row -&gt; the flattened view row. */
    private RegistrationOrderView toView(ExamOrder order, UsRegistrationExt ext) {
        RegistrationOrderView view = RegistrationOrderView.builder()
                .orderId(order.getId())
                .accessionNo(order.getAccessionNo())
                .applyNo(order.getApplyNo())
                .status(order.getStatus())
                .patientUid(order.getPatientUid())
                .patientSnapshot(order.getPatientSnapshot())
                .examItems(order.getExamItems())
                .emgFlag(order.getEmgFlag())
                .cancelReason(order.getCancelReason())
                .createTime(order.getCreateTime())
                .createBy(order.getCreateBy())
                .registrationType(order.getRegistrationType())
                .bookingTime(order.getBookingTime())
                .roomId(order.getRoomId())
                .deviceId(order.getDeviceId())
                .deviceName(order.getDeviceName())
                .build();
        if (ext != null) {
            view.setPregnancyStatus(ext.getPregnancyStatus());
            view.setGestationalWeeks(ext.getGestationalWeeks());
            view.setNote(ext.getNote());
            view.setApplyDept(ext.getApplyDept());
            view.setApplyDoctor(ext.getApplyDoctor());
            view.setApplyTime(ext.getApplyTime());
            view.setApplyDeptId(ext.getApplyDeptId());
            view.setApplyDoctorId(ext.getApplyDoctorId());
        }
        return view;
    }

    /**
     * The exam-room gate (us-order-exam-room-sev task 4.2; design D2): the room must
     * exist, be enabled, and belong to the station's department (the {@code did} match
     * against {@code lumen.us.station-dept-id}) - the refusals surface verbatim with
     * NOTHING persisted. The read rides the Feign detail endpoint whose Sentinel
     * fallback THROWS (fail closed) - an unreachable room service refuses the create.
     * Returns the validated detail (the device snapshot's source, 2026-12-08 ruling).
     */
    /** The operation-log writer (the full-lifecycle ruling, 2026-12-08): append-only,
     * the insert joins the caller transaction - a refusal never leaves a row. */
    private void logOperation(Integer orderId, Integer reportId, String action, String detail) {
        logOperation(orderId, reportId, action, detail, null);
    }

    private void logOperation(Integer orderId, Integer reportId, String action, String detail,
            List<org.birdbro.lumen.core.exam.entity.OperationFieldChange> changes) {
        orderOperationLogMapper.insert(org.birdbro.lumen.core.exam.entity.OrderOperationLog.builder()
                .orderId(orderId)
                .reportId(reportId)
                .action(action)
                .detail(detail)
                .changes(changes == null || changes.isEmpty() ? null : changes)
                .operateTime(new java.util.Date())
                .build());
    }

    /** Formats {@link #amendDiffChanges} as compact `字段: 旧→新` text within 255 chars. */
    private String formatAmendDetail(
            List<org.birdbro.lumen.core.exam.entity.OperationFieldChange> changes) {
        if (changes == null || changes.isEmpty()) {
            return null;
        }
        List<String> formatted = new ArrayList<>(changes.size());
        for (org.birdbro.lumen.core.exam.entity.OperationFieldChange c : changes) {
            formatted.add(c.getField() + ": " + cap(c.getBefore()) + "→" + cap(c.getAfter()));
        }
        return joinDiff(formatted);
    }

    /** The AMEND row's changed-field diff (us-operation-log D1/D2): the ten dialog
     *  fields, STORED vs INCOMING - the snapshot patch's nulls IGNORE, the ext block's
     *  nulls CLEAR (1:1 replace); gender keeps the raw dict code (no label helper here). */
    private List<org.birdbro.lumen.core.exam.entity.OperationFieldChange> amendDiffChanges(
            ExamOrder stored, RegistrationAmendRequest request, UsRegistrationExt storedExt) {
        List<org.birdbro.lumen.core.exam.entity.OperationFieldChange> changes = new ArrayList<>();
        PatientSnapshot snap = stored.getPatientSnapshot() == null
                ? new PatientSnapshot() : stored.getPatientSnapshot();
        UsPatientSnapshotPatch patch = request.getPatientSnapshot();
        if (patch != null) {
            diffChangeField(changes, "姓名", snap.getName(), patch.getName(), false);
            diffChangeField(changes, "性别", snap.getGender(), patch.getGender(), false);
            diffChangeField(changes, "年龄", snap.getAge(), patch.getAge(), false);
            diffChangeField(changes, "影像号", snap.getPatId(), patch.getPatId(), false);
            diffChangeField(changes, "门诊号", snap.getCardNo(), patch.getCardNo(), false);
            diffChangeField(changes, "住院号", snap.getAdmissionNumber(),
                    patch.getAdmissionNumber(), false);
            diffChangeField(changes, "床位号", snap.getBedNumber(), patch.getBedNumber(), false);
        }
        UsRegistrationExt ext = request.getExt();
        if (ext != null) {
            diffChangeField(changes, "临床诊断", storedExt == null ? null : storedExt.getNote(),
                    ext.getNote(), true);
            diffChangeField(changes, "申请科室", storedExt == null ? null : storedExt.getApplyDept(),
                    ext.getApplyDept(), true);
            diffChangeField(changes, "申请医生", storedExt == null ? null : storedExt.getApplyDoctor(),
                    ext.getApplyDoctor(), true);
        }
        return changes.isEmpty() ? null : changes;
    }

    private void diffChangeField(List<org.birdbro.lumen.core.exam.entity.OperationFieldChange> out,
            String label, Object oldV, Object newV, boolean nullClears) {
        if ((newV == null && !nullClears) || Objects.equals(oldV, newV)) {
            return;
        }
        out.add(org.birdbro.lumen.core.exam.entity.OperationFieldChange.builder()
                .field(label)
                .before(oldV == null ? null : String.valueOf(oldV))
                .after(newV == null ? null : String.valueOf(newV))
                .build());
    }

    /** Each diff side caps at 40 chars (… marks the cut); a null side renders blank. */
    private static String cap(Object value) {
        String v = value == null ? "" : String.valueOf(value);
        return v.length() > 40 ? v.substring(0, 40) + "…" : v;
    }

    /** Entries joined ；, truncated FIELD-BY-FIELD to the 255-char detail column
     *  (254 + the trailing … keeps the capacity invariant under any input). */
    private static String joinDiff(List<String> fields) {
        StringBuilder text = new StringBuilder();
        int kept = 0;
        for (; kept < fields.size(); kept++) {
            String part = (kept == 0 ? "" : "；") + fields.get(kept);
            if (text.length() + part.length() > 254) {
                break;
            }
            text.append(part);
        }
        if (kept < fields.size()) {
            text.append('…');
        }
        return text.length() == 0 ? null : text.toString();
    }

    private RoomDetailDto requireValidRoom(Integer roomId) {
        if (roomId == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "检查室不能为空");
        }
        org.birdbro.common.core.R<RoomDetailDto> answer = systemRoomApi.getInternalRoom(roomId);
        RoomDetailDto room = answer == null ? null : answer.getData();
        Long deptId = stationProperties.getStationDeptId();
        if (room == null || room.getEnable() == null || room.getEnable() != 1
                || deptId == null || room.getDid() == null
                || deptId.intValue() != room.getDid()) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "检查室不存在或未启用");
        }
        return room;
    }

    /**
     * The validation modality for the pre-registration dance (design D1): the FIRST
     * exam item's token (the issuer-scope derivation precedent, kernel D5) -
     * blank/absent yields {@code null} and the kernel config lookup refuses
     * fail-closed (该检查类型未开通预登记).
     */
    private String firstExamItemModality(List<org.birdbro.lumen.core.exam.entity.ExamItemRef> examItems) {
        org.birdbro.lumen.core.exam.entity.ExamItemRef first = CollUtil.getFirst(examItems);
        return first == null ? null : StrUtil.trimToNull(first.getModality());
    }
}
