package org.birdbro.lumen.system.manage.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registers the shared internal-key guard on the ENDO 镜号 device read.
 *
 * @author birdbro
 */
@Configuration
public class InternalDeviceApiWebConfig implements WebMvcConfigurer {

    private final String internalKey;

    public InternalDeviceApiWebConfig(@Value("${lumen.internal-api-key:}") String internalKey) {
        this.internalKey = internalKey;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new InternalKeyInterceptor(internalKey))
                .addPathPatterns("/api/v1/system/internal/org-devices/list",
                        "/api/v1/system/internal/org-devices/*");
    }
}
