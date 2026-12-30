package org.birdbro.lumen.endo;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * ENDO station host shell. The clients array is the only Feign registration surface.
 *
 * @author birdbro
 */
@SpringBootApplication(scanBasePackages = "org.birdbro")
@MapperScan(basePackages = "org.birdbro.**.mapper")
@EnableScheduling
@EnableFeignClients(clients = {
        org.birdbro.lumen.feign.patient.PatientApi.class,
        org.birdbro.lumen.feign.number.NumberApi.class,
        org.birdbro.lumen.feign.system.SystemRoomApi.class,
        org.birdbro.lumen.feign.system.SystemDepartmentApi.class,
        org.birdbro.lumen.feign.system.SystemDeviceApi.class,
        org.birdbro.lumen.feign.system.SystemUserApi.class,
        org.birdbro.lumen.feign.system.SettingExamItemApi.class,
        org.birdbro.lumen.feign.system.SettingRepTempApi.class,
        org.birdbro.lumen.feign.system.SettingPrintTemplateApi.class,
        org.birdbro.lumen.feign.render.RenderClient.class})
public class EndoApplication {

    public static void main(String[] args) {
        SpringApplication.run(EndoApplication.class, args);
    }
}
