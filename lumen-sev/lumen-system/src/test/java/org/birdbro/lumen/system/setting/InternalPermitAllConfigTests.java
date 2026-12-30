package org.birdbro.lumen.system.setting;

import java.util.List;

import org.birdbro.framework.security.SecurityAnonymousProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The machine-read permit-all contract: every US-facing internal read family in
 * {@code security.permit-all} must stay listed - these Feign reads carry no user
 * token, so a dropped entry token-guards the call and the consuming panel answers
 * its honest-empty degrade (the US template panel emptied exactly this way when
 * the batch-4 rep-temps entries went missing while the personal family landed).
 * The X-Internal-Key interceptor stays the only gate: MVC interceptors ride
 * outside {@code web.ignoring()}.
 *
 * @author birdbro
 */
class InternalPermitAllConfigTests extends SettingIntegrationTestBase {

    @Autowired
    private SecurityAnonymousProperties properties;

    @Test
    void usMachineReadFamiliesStayPermitAll() {
        List<String> paths = properties.getPermitAll();
        assertTrue(paths.contains("/api/v1/system/internal/org-deps/by-code/*"));
        assertTrue(paths.contains("/api/v1/setting/internal/exam-items/list"));
        assertTrue(paths.contains("/api/v1/setting/internal/rep-temps/tree"));
        assertTrue(paths.contains("/api/v1/setting/internal/rep-temps/*/content"));
        assertTrue(paths.contains("/api/v1/setting/internal/rep-temps/expand-keys"));
        assertTrue(paths.contains("/api/v1/setting/internal/rep-temps/personal"));
        assertTrue(paths.contains("/api/v1/setting/internal/rep-temps/personal/tree"));
        assertTrue(paths.contains("/api/v1/setting/internal/rep-temps/personal/*/content"));
        // report-partition-sev task 2.3: the department registration transactions
        // resolve the per-modality partition through this map - a dropped entry
        // token-guards the read and registration fails closed (the strategy port's
        // no-fallback ruling)
        assertTrue(paths.contains("/api/v1/setting/internal/partition-strategies"));
    }
}
