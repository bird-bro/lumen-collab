package org.birdbro.lumen.us;

import java.util.List;

import org.birdbro.lumen.feign.system.SystemUserApi;
import org.birdbro.lumen.feign.system.SystemUserApiFallback;
import org.birdbro.lumen.feign.system.UserInternalSummary;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The {@link SystemUserApi} fallback contract proof (us-order-registrar-column task 1.1;
 * the {@link SystemRoomApiFallbackContractTest} family): the registrar-name read degrades
 * to the HONEST EMPTY list — a display name is a REQUIRED-FOR-DISPLAY but OPTIONAL-FOR-
 * CORRECTNESS field (the row's createBy audit uid stays the truth; the frontend renders
 * the em dash), so the degraded page shows "—" instead of failing. Plain unit test — the
 * fallback is a pure {@code @Component}, no Spring context needed.
 *
 * @author birdbro
 */
class SystemUserApiFallbackContractTest {

    @Test
    void enabledDirectoryFallbackAnswersTheHonestEmptyList() {
        SystemUserApi fallback = new SystemUserApiFallback();
        List<UserInternalSummary> users = fallback.listInternalEnabled().getData();
        assertNotNull(users, "the fallback data must be a list, never null");
        assertTrue(users.isEmpty(),
                "the picker directory read degrades to the empty list - the picker stays "
                + "empty instead of fabricating options");
    }

    @Test
    void fallbackAnswersTheHonestEmptyList() {
        SystemUserApi fallback = new SystemUserApiFallback();
        List<UserInternalSummary> users = fallback.listInternalByIds(List.of(1, 2)).getData();
        assertNotNull(users, "the fallback data must be a list, never null");
        assertTrue(users.isEmpty(),
                "the registrar-name read degrades to the empty list - the page renders "
                + "the em dash instead of failing");
    }
}
