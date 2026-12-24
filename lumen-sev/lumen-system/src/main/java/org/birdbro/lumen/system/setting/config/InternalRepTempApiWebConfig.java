package org.birdbro.lumen.system.setting.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import org.birdbro.lumen.system.manage.config.InternalKeyInterceptor;

/**
 * Registers the shared {@link InternalKeyInterceptor} on the INTERNAL report-template
 * reads (us-report-workflow-sev batch 4, task 4.1; design decision 4) - a NEW
 * SETTING-DOMAIN configurer, NOT an edit of the manage families' configurers nor of
 * the copied framework WebMvcConfig (the additive-first adaptation rule; every
 * internal family carries its own configurer - the InternalExamItemApiWebConfig
 * precedent). The interceptor is REUSED by the same-jar import
 * (org.birdbro.lumen.manage.config - one guard class, four families, no copy). Scoped
 * to exactly the internal rep-temps family: the console rep-temp endpoints stay
 * behind user perms, the machine reads behind the internal key.
 *
 * @author birdbro
 */
@Configuration
public class InternalRepTempApiWebConfig implements WebMvcConfigurer {

    private final String internalKey;

    public InternalRepTempApiWebConfig(
            @Value("${lumen.internal-api-key:}") String internalKey) {
        this.internalKey = internalKey;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new InternalKeyInterceptor(internalKey))
                .addPathPatterns("/api/v1/setting/internal/rep-temps/**");
    }
}
