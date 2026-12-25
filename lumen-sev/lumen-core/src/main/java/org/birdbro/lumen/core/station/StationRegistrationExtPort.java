package org.birdbro.lumen.core.station;

import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;

import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.entity.OperationFieldChange;
import org.birdbro.lumen.core.station.dto.RegistrationAmendRequest;
import org.birdbro.lumen.core.station.dto.RegistrationCreateRequest;
import org.birdbro.lumen.core.station.dto.RegistrationOrderPageQuery;
import org.birdbro.lumen.core.station.dto.RegistrationOrderView;

/**
 * The department extension seam of the shared registration kernel
 * (workstation-station-kernel-sev design D3; specs station-kernel "Department
 * Extension Boundary"): the ONE contract through which a department's registration
 * extension reaches the shared flow. The kernel MUST NOT import a department
 * extension table, entity, mapper, or UI field - everything department-specific
 * lives behind this port, implemented by the department module.
 *
 * <p>A host WITHOUT an extension registers no implementation; the kernel consumes
 * the port through {@code ObjectProvider} and every touchpoint degrades to the
 * department-neutral flow (no ext row, no view enrichment, no extra query
 * conditions). Each method mirrors an existing consumer touchpoint 1:1 - new
 * capabilities wait until a second department actually requires them (design risk
 * note: start from the exact seam, never over-abstract).</p>
 *
 * @author birdbro
 */
public interface StationRegistrationExtPort {

    /**
     * CREATE path, before any write: the host reads its extension block off the
     * (host-typed) request, strips server-owned audit stamps, and stashes the block
     * for its own {@code RegistrationHook} to persist inside the registration
     * transaction.
     */
    void stashCreateExt(RegistrationCreateRequest request);

    /**
     * CREATE path, in the {@code finally} guard: clears the stash so a refused
     * registration never leaks the block onto a pooled servlet thread.
     */
    void clearCreateExt();

    /**
     * PAGE + STATUS-METER path: the host appends its department query conditions to
     * the wide-table wrapper (the kernel's own conditions stay department-neutral).
     * Called inside the shared condition builder, so the page and the meter always
     * match.
     */
    void contributeQueryConditions(QueryWrapper<ExamOrder> wrapper,
            RegistrationOrderPageQuery query);

    /**
     * PAGE path, after the shared view assembly: the host replaces the page records
     * with its own view type and fills the department extension fields (one batched
     * extension load for the whole page - never one call per row).
     */
    void enrichPageViews(IPage<RegistrationOrderView> page);

    /**
     * AMEND response path: the host wraps the refreshed single view with its own
     * view type and extension fields (after the transaction closed - the response's
     * remote reads never hold a transaction open).
     */
    RegistrationOrderView enrichSingleView(RegistrationOrderView view);

    /**
     * AMEND path: the host loads its STORED extension row itself (keyed by the path
     * {@code orderId}) and returns the extension field-changes contribution for the
     * order operation-log diff (the generic snapshot-patch diff stays kernel-owned).
     * NULL list = no ext changes.
     */
    List<OperationFieldChange> amendExtChanges(Integer orderId, RegistrationAmendRequest request);

    /**
     * AMEND path, INSIDE the host transaction: the host performs its extension
     * persistence (the 1:1 full-replace) so a refusal anywhere rolls everything back.
     */
    void upsertAmendExt(Integer orderId, RegistrationAmendRequest request);
}
