package org.birdbro.lumen.feign.system;

import java.util.Collections;
import java.util.List;

import org.birdbro.common.core.R;

import org.springframework.stereotype.Component;

/**
 * The fallback of the system user-directory internal contract
 * (us-order-registrar-column task 1.2): the registrar-name read degrades to the HONEST
 * EMPTY list — a display name is required-for-display but optional-for-correctness (the
 * row's {@code createBy} audit uid stays the truth; the frontend renders the em dash),
 * so the degraded page shows "—" instead of failing (the room LIST fallback's honest
 * empty semantics; the fail-closed shape is reserved for VALIDATION reads like the room
 * detail, which this is not).
 *
 * @author birdbro
 */
@Component
public class SystemUserApiFallback implements SystemUserApi {

    @Override
    public R<List<UserInternalSummary>> listInternalByIds(List<Integer> ids) {
        return R.ofSuccess(Collections.emptyList());
    }

    @Override
    public R<List<UserInternalSummary>> listInternalEnabled() {
        return R.ofSuccess(Collections.emptyList());
    }
}
