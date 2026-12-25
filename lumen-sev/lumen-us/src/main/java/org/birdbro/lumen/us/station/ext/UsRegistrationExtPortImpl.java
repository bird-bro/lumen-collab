package org.birdbro.lumen.us.station.ext;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.core.collection.CollUtil;

import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.entity.OperationFieldChange;
import org.birdbro.lumen.core.station.StationRegistrationExtPort;
import org.birdbro.lumen.core.station.dto.RegistrationAmendRequest;
import org.birdbro.lumen.core.station.dto.RegistrationCreateRequest;
import org.birdbro.lumen.core.station.dto.RegistrationOrderPageQuery;
import org.birdbro.lumen.core.station.dto.RegistrationOrderView;
import org.birdbro.lumen.us.station.dto.UsRegistrationAmendRequest;
import org.birdbro.lumen.us.station.dto.UsRegistrationCreateRequest;
import org.birdbro.lumen.us.station.dto.UsRegistrationOrderPageQuery;
import org.birdbro.lumen.us.station.dto.UsRegistrationOrderView;
import org.birdbro.lumen.us.station.entity.UsRegistrationExt;
import org.birdbro.lumen.us.station.hook.UsRegistrationExtHolder;
import org.birdbro.lumen.us.station.mapper.UsRegistrationExtMapper;
import org.springframework.stereotype.Component;

/**
 * The US implementation of the kernel extension seam (workstation-station-kernel-sev
 * design D3): every touchpoint the pre-move {@code RegistrationOrderServiceImpl}
 * carried as inline US ext code, 1:1 - the create stash/clear twin (audit columns
 * SERVER-OWNED, B3 review Minor-1), the HIS query family (the zero-throw date-level
 * construction, us-order-query-extend-2), the batched view enrichment, the amend
 * 1:1 full-replace (design D4 - EXPLICIT sets so desk-emptied values CLEAR), and the
 * ext diff contribution (临床诊断/申请科室/申请医生, nulls CLEAR). The kernel itself stays
 * department-neutral - {@code us_registration_ext} exists only here.
 *
 * @author birdbro
 */
@Component
public class UsRegistrationExtPortImpl implements StationRegistrationExtPort {

    private final UsRegistrationExtMapper usRegistrationExtMapper;

    public UsRegistrationExtPortImpl(UsRegistrationExtMapper usRegistrationExtMapper) {
        this.usRegistrationExtMapper = usRegistrationExtMapper;
    }

    // ---------------------------------------------------------------- create side

    @Override
    public void stashCreateExt(RegistrationCreateRequest request) {
        // the entity binds the client body 1:1 (kept by design), but the AUDIT columns
        // are SERVER-OWNED (B3 review Minor-1): a client-posted deleted=1 must never
        // persist (the row would arrive soft-deleted), and create/update stamps belong
        // to the meta-fill security header + the DB defaults, never the body - so the
        // stashed ext is stripped of them right here, before the hook persists it.
        UsRegistrationExt ext = ((UsRegistrationCreateRequest) request).getExt();
        if (ext != null) {
            ext.setDeleted(null);
            ext.setCreateBy(null);
            ext.setUpdateBy(null);
            ext.setCreateTime(null);
            ext.setUpdateTime(null);
        }
        UsRegistrationExtHolder.set(ext);
    }

    @Override
    public void clearCreateExt() {
        UsRegistrationExtHolder.clear();
    }

    // ---------------------------------------------------------------- query side

    /**
     * The ext reach for the 申请时间 date-level bound (us-order-query-extend-2; round-trip
     * hardening per design D3, batch-1 review): a 1:1 EXISTS over us_registration_ext
     * (order_id is the PK). The bare shape regex alone would admit calendar-invalid
     * dates ({@code 2026-13-01}, {@code 2026-02-31}, {@code 0000-01-01}) whose date
     * conversion THROWS - and the suite's calendar-invalid proof found {@code to_date}
     * itself throws on THIS server for month 13, day overflow AND year 0000 ({@code
     * date/time field value out of range}), so the parse must never run on unproven
     * input. The zero-throw construction instead: a YEAR/MONTH/DAY-BOUNDED shape regex
     * (years 1000-9999: the server rejects year 0000 outright), then the date built by
     * ALWAYS-VALID arithmetic ({@code (YYYY-MM-01)::date + (day-1)}), bounded, and
     * validated by a {@code to_char} round-trip equality that rejects every day-rolled
     * date. A null, blank, malformed, or calendar-invalid value never matches and the
     * construction never errors. The param family hisApply* - the applyTime* names
     * stay owned by the 检查时间 anchor.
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

    @Override
    public void contributeQueryConditions(QueryWrapper<ExamOrder> wrapper,
            RegistrationOrderPageQuery query) {
        UsRegistrationOrderPageQuery usQuery = (UsRegistrationOrderPageQuery) query;
        // the 申请时间 range bounds the ext apply_time varchar free text at DATE level
        // (the zero-throw construction above); a single-ended range binds only its end
        // (the anchor's independence semantics)
        if (usQuery.getHisApplyTimeStart() != null && usQuery.getHisApplyTimeEnd() != null) {
            wrapper.apply(HIS_APPLY_DATE_REACH + " BETWEEN {0}::date AND {1}::date"
                            + HIS_APPLY_ROUNDTRIP,
                    usQuery.getHisApplyTimeStart(), usQuery.getHisApplyTimeEnd());
        } else if (usQuery.getHisApplyTimeStart() != null) {
            wrapper.apply(HIS_APPLY_DATE_REACH + " >= {0}::date" + HIS_APPLY_ROUNDTRIP,
                    usQuery.getHisApplyTimeStart());
        } else if (usQuery.getHisApplyTimeEnd() != null) {
            wrapper.apply(HIS_APPLY_DATE_REACH + " <= {0}::date" + HIS_APPLY_ROUNDTRIP,
                    usQuery.getHisApplyTimeEnd());
        }
        // the 申请医生/申请科室 conditions contain-match (LIKE) the ext varchar columns -
        // HIS free text, the patient-name/exam-item precedent; an order without an ext
        // row carries no HIS origin and never matches
        wrapper.apply(StrUtil.isNotBlank(usQuery.getHisApplyDoctor()),
                        "EXISTS (SELECT 1 FROM us_registration_ext e"
                        + " WHERE e.order_id = exam_order.id AND e.apply_doctor LIKE {0})",
                        "%" + usQuery.getHisApplyDoctor() + "%")
                .apply(StrUtil.isNotBlank(usQuery.getHisApplyDept()),
                        "EXISTS (SELECT 1 FROM us_registration_ext e"
                        + " WHERE e.order_id = exam_order.id AND e.apply_dept LIKE {0})",
                        "%" + usQuery.getHisApplyDept() + "%");
    }

    // ---------------------------------------------------------------- view side

    @Override
    public void enrichPageViews(IPage<RegistrationOrderView> page) {
        List<RegistrationOrderView> records = page.getRecords();
        if (CollUtil.isEmpty(records)) {
            return;
        }
        // one batched ext load against the page's order ids (never one call per row)
        List<Integer> orderIds = records.stream()
                .map(RegistrationOrderView::getOrderId)
                .collect(Collectors.toList());
        Map<Integer, UsRegistrationExt> extByOrderId = usRegistrationExtMapper.selectList(
                        new LambdaQueryWrapper<UsRegistrationExt>()
                                .in(UsRegistrationExt::getOrderId, orderIds))
                .stream()
                .collect(Collectors.toMap(UsRegistrationExt::getOrderId,
                        Function.identity()));
        page.setRecords(records.stream()
                .map(view -> wrap(view, extByOrderId.get(view.getOrderId())))
                .collect(Collectors.toList()));
    }

    @Override
    public RegistrationOrderView enrichSingleView(RegistrationOrderView view) {
        if (view == null) {
            return null;
        }
        return wrap(view, usRegistrationExtMapper.selectById(view.getOrderId()));
    }

    /** The parent view -&gt; the US view subclass (flattened ext fields, wire-identical). */
    private UsRegistrationOrderView wrap(RegistrationOrderView view, UsRegistrationExt ext) {
        UsRegistrationOrderView us = new UsRegistrationOrderView();
        BeanUtil.copyProperties(view, us, true);
        if (ext != null) {
            us.setPregnancyStatus(ext.getPregnancyStatus());
            us.setGestationalWeeks(ext.getGestationalWeeks());
            us.setNote(ext.getNote());
            us.setApplyDept(ext.getApplyDept());
            us.setApplyDoctor(ext.getApplyDoctor());
            us.setApplyTime(ext.getApplyTime());
            us.setApplyDeptId(ext.getApplyDeptId());
            us.setApplyDoctorId(ext.getApplyDoctorId());
        }
        return us;
    }

    // ---------------------------------------------------------------- amend side

    @Override
    public List<OperationFieldChange> amendExtChanges(Integer orderId,
            RegistrationAmendRequest request) {
        UsRegistrationExt storedExt = usRegistrationExtMapper.selectById(orderId);
        UsRegistrationExt ext = ((UsRegistrationAmendRequest) request).getExt();
        if (ext == null) {
            return null;
        }
        List<OperationFieldChange> changes = new ArrayList<>();
        diffChangeField(changes, "临床诊断", storedExt == null ? null : storedExt.getNote(),
                ext.getNote(), true);
        diffChangeField(changes, "申请科室", storedExt == null ? null : storedExt.getApplyDept(),
                ext.getApplyDept(), true);
        diffChangeField(changes, "申请医生", storedExt == null ? null : storedExt.getApplyDoctor(),
                ext.getApplyDoctor(), true);
        return changes.isEmpty() ? null : changes;
    }

    @Override
    public void upsertAmendExt(Integer orderId, RegistrationAmendRequest request) {
        UsRegistrationExt ext = ((UsRegistrationAmendRequest) request).getExt();
        if (ext == null) {
            return;
        }
        // the ext block's 1:1 full-replace (design D4): ALL business columns ride the
        // wrapper's EXPLICIT sets (a null-ignoring entity update could never CLEAR a
        // value the desk emptied - the kernel bookingTime lesson), the 1:1 anchor is
        // the PATH id (never a body-posted orderId), and the audit columns stay
        // server-owned (the create path's strip twin). A null ext block carries no
        // facts - nothing is written.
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

    /** Each diff side caps at 40 chars; a null new side with nullClears still diffs. */
    private static void diffChangeField(List<OperationFieldChange> out,
            String label, Object oldV, Object newV, boolean nullClears) {
        if ((newV == null && !nullClears) || Objects.equals(oldV, newV)) {
            return;
        }
        out.add(OperationFieldChange.builder()
                .field(label)
                .before(oldV == null ? null : String.valueOf(oldV))
                .after(newV == null ? null : String.valueOf(newV))
                .build());
    }
}
