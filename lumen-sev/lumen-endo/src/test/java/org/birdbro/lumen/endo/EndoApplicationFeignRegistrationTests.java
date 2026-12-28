package org.birdbro.lumen.endo;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.openfeign.EnableFeignClients;

import org.birdbro.lumen.feign.number.NumberApi;
import org.birdbro.lumen.feign.patient.PatientApi;
import org.birdbro.lumen.feign.system.SettingExamItemApi;
import org.birdbro.lumen.feign.system.SystemRoomApi;
import org.birdbro.lumen.feign.system.SystemUserApi;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The explicit clients array is the only Feign registration surface. A missing consumer
 * would be a production startup failure rather than a silent stub.
 *
 * @author birdbro
 */
class EndoApplicationFeignRegistrationTests {

    @Test
    void stationConsumersAreRegisteredInTheClientsArray() {
        EnableFeignClients feign = EndoApplication.class.getAnnotation(EnableFeignClients.class);
        java.util.Set<Class<?>> registered = new java.util.HashSet<>();
        for (Class<?> client : feign.clients()) {
            registered.add(client);
        }
        assertTrue(registered.contains(PatientApi.class),
                "PatientApi is consumed by the kernel registry adapter");
        assertTrue(registered.contains(NumberApi.class),
                "NumberApi is consumed by the kernel accession issuer adapter");
        assertTrue(registered.contains(SystemRoomApi.class),
                "SystemRoomApi is consumed by the kernel room service");
        assertTrue(registered.contains(SystemUserApi.class),
                "SystemUserApi is consumed by order-page registrar-name joins");
        assertTrue(registered.contains(SettingExamItemApi.class),
                "SettingExamItemApi is consumed by order-page catalog joins");
    }
}
