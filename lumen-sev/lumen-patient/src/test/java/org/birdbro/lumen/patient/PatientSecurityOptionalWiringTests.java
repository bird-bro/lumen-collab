package org.birdbro.lumen.patient;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.userdetails.UserDetailsService;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/**
 * security-config-optional-userdetails task 1.2 (mirrors the us-side test): the
 * framework SecurityConfig treats the username/password provider as optional - the
 * token-only patient shell boots with ZERO {@link UserDetailsService} beans (the dead
 * placeholder is deleted; JWT auth builds Authentication from token claims only,
 * delta spec "Token-only service boots without a credentials provider").
 *
 * @author birdbro
 */
class PatientSecurityOptionalWiringTests extends PatientIntegrationTestBase {

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void bootsWithoutAnyUserDetailsServiceBean() {
        assertArrayEquals(new String[0],
                applicationContext.getBeanNamesForType(UserDetailsService.class),
                "token-only service must register no UserDetailsService - the "
                + "username/password provider wiring is optional and no placeholder "
                + "may exist");
    }
}
