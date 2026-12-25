package org.birdbro.lumen.core;

import java.util.concurrent.atomic.AtomicInteger;

import org.birdbro.lumen.core.number.NumberIssuerPort;
import org.springframework.stereotype.Service;

/**
 * TEST-SOURCES-ONLY deterministic {@link NumberIssuerPort} for the kernel's test host
 * (task 4.1 - the FakePatientRegistryPort precedent): the kernel MAIN sources carry no
 * port implementation (consuming services adapt it to the platform's number-rule
 * service); every kernel test context needs ONE issuer bean for the registration
 * service's constructor injection. Sequential output proves the registration path
 * consumes the port result VERBATIM (stored accession == fake output).
 *
 * @author birdbro
 */
@Service
@org.springframework.context.annotation.Primary
public class FakeNumberIssuerPort implements NumberIssuerPort {

    /** Static fail-switch: tests flip it to simulate a platform-issuer outage. */
    public static boolean FAILING = false;

    /** The most recently issued value (verbatim-consumption assertions read it). */
    public static volatile String LAST_ISSUED;

    /**
     * The modality token of the most recent issue (the port-wire assertions of the
     * modality-scope change read it - number-rule-modality-scope task 2.2). Public
     * since the 2026-12-03 test-tree mirror moved the exam suites into
     * core.exam.** (a different package than this root-resident fake).
     */
    public static volatile String LAST_ISSUED_MODALITY;

    /** Sequential accession source - the stored number must equal this output. */
    private final AtomicInteger sequence = new AtomicInteger(0);

    @Override
    public String issue(String ruleType) {
        // the single-arg contract = null modality (the family GLOBAL pool)
        return issue(ruleType, null);
    }

    @Override
    public String issue(String ruleType, String modality) {
        if (FAILING) {
            throw new IllegalStateException("platform issuer unreachable");
        }
        LAST_ISSUED_MODALITY = modality;
        LAST_ISSUED = "AC-FAKE-" + String.format("%06d", sequence.incrementAndGet());
        return LAST_ISSUED;
    }
}
