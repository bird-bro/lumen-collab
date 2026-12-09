package org.birdbro.lumen.us;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.openfeign.EnableFeignClients;

import org.birdbro.lumen.feign.system.SettingExamItemApi;
import org.birdbro.lumen.feign.system.SettingRepTempApi;
import org.birdbro.lumen.feign.system.SystemUserApi;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Feign registration guard (us-order-type-body-projection rider): the
 * {@code @EnableFeignClients} clients array is the ONLY registration path in this
 * service (no scanning, no spring.factories) — every {@code @Autowired} Feign
 * consumer MUST appear in it or production boot dies with an
 * {@code UnsatisfiedDependencyException}. The latent {@code SystemUserApi} omission
 * (us-order-registrar-column) sat masked behind the suites' {@code @MockBean} seams
 * until the catalog join (us-order-type-body-projection Batch C) surfaced it.
 *
 * @author birdbro
 */
class UsApplicationFeignRegistrationTests {

    @Test
    void everyAutowiredFeignConsumerIsRegisteredInTheClientsArray() {
        EnableFeignClients feign = UsApplication.class.getAnnotation(EnableFeignClients.class);
        java.util.Set<Class<?>> registered = new java.util.HashSet<>();
        for (Class<?> client : feign.clients()) {
            registered.add(client);
        }
        // the registrar-name join (us-order-registrar-column) — latent boot-breaker
        // until this rider
        assertTrue(registered.contains(SystemUserApi.class),
                "SystemUserApi is @Autowired by RegistrationOrderServiceImpl but not registered"
                        + " in @EnableFeignClients — production boot would fail");
        // the exam-catalog join (us-order-type-body-projection)
        assertTrue(registered.contains(SettingExamItemApi.class),
                "SettingExamItemApi is @Autowired by RegistrationOrderServiceImpl but not registered"
                        + " in @EnableFeignClients — production boot would fail");
        // the template aggregation (us-report-workflow-sev batch 4)
        assertTrue(registered.contains(SettingRepTempApi.class),
                "SettingRepTempApi is @Autowired by UsReportTemplateServiceImpl but not registered"
                        + " in @EnableFeignClients — production boot would fail");
        // the print pipeline (report-print-template batch 3): the internal print-template
        // reads + the renderer sidecar — BOTH new Feign consumers, the missed
        // registration is a startup bomb per project memory
        assertTrue(registered.contains(org.birdbro.lumen.feign.system.SettingPrintTemplateApi.class),
                "SettingPrintTemplateApi is @Autowired by UsReportPrintServiceImpl but not"
                        + " registered in @EnableFeignClients — production boot would fail");
        assertTrue(registered.contains(org.birdbro.lumen.feign.render.RenderClient.class),
                "RenderClient is @Autowired by UsReportPrintArchiveServiceImpl but not"
                        + " registered in @EnableFeignClients — production boot would fail");
    }
}
