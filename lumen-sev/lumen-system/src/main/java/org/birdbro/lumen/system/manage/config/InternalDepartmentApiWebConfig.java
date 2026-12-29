package org.birdbro.lumen.system.manage.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registers the shared {@link InternalKeyInterceptor} on the internal department
 * by-code read (department-code-binding). The console department registry stays behind
 * user permissions and is NOT this surface.
 *
 * @author birdbro
 */
@Configuration
public class InternalDepartmentApiWebConfig implements WebMvcConfigurer {

    private final String internalKey;

    public InternalDepartmentApiWebConfig(
            @Value("${lumen.internal-api-key:}") String internalKey) {
        this.internalKey = internalKey;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new InternalKeyInterceptor(internalKey))
                .addPathPatterns("/api/v1/system/internal/org-deps/by-code/*");
    }
}
