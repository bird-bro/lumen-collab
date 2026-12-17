package org.birdbro.lumen.feign.system;

import java.util.List;

import org.birdbro.common.core.R;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The system user-directory INTERNAL Feign contract (us-order-registrar-column task
 * 1.2): the machine-facing users read the US station consumes for the 检查医生 column
 * (the EIS 登记医生 position — the order's {@code create_by} uid resolved to the
 * display name). The provider is lumen-system's internal family
 * {@code /api/v1/system/internal/users/**} — X-Internal-Key guarded (the room-list
 * family precedent; the console user endpoints stay JWT + perm gated and are NOT this
 * contract). The client REUSES the existing {@code lumen.feign.system.url} target key
 * (the room/number family — no new config family) and the consumer's context-wide
 * {@code X-Internal-Key} request interceptor.
 *
 * <p>Degradation semantics: the read degrades to the HONEST EMPTY list (a display name
 * is optional-for-correctness — the row's {@code createBy} audit uid stays the truth and
 * the frontend renders the em dash), never a fabricated identity.</p>
 *
 * @author birdbro
 */
@FeignClient(name = "lumen-system-users", url = "${lumen.feign.system.url:}",
        fallback = SystemUserApiFallback.class)
public interface SystemUserApi {

    /**
     * Resolves the given uids to their display names as the slim {@code {id, name}}
     * projection (missing/deleted uids are OMITTED — the unresolvable uid degrades
     * downstream to a null name, never a failed page).
     *
     * @param ids the registrar uids to resolve (the page's distinct create_by set)
     * @return the envelope carrying {@code data} = the slim user rows
     */
    @GetMapping("/api/v1/system/internal/users/list")
    R<List<UserInternalSummary>> listInternalByIds(@RequestParam("ids") List<Integer> ids);

    /**
     * Lists enabled live users as the slim report-picker projection
     * (us-report-record-doctor-sev task 2.1). The fallback's honest empty answer keeps
     * the picker empty during a directory outage; it never fabricates options.
     *
     * @return the envelope carrying {@code data} = the enabled user rows
     */
    @GetMapping("/api/v1/system/internal/users/enabled")
    R<List<UserInternalSummary>> listInternalEnabled();
}
