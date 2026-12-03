package org.birdbro.lumen.system.setting.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import org.birdbro.lumen.system.manage.config.InternalKeyInterceptor;

/**
 * Registers the shared {@link InternalKeyInterceptor} on the INTERNAL exam-item
 * catalog read (us-order-type-body-projection task 1.3; design D1) - a NEW
 * SETTING-DOMAIN configurer, NOT an edit of the manage families' configurers nor of
 * the copied framework WebMvcConfig (the additive-first adaptation rule; every
 * internal family carries its own configurer). The interceptor is REUSED by the
 * same-jar import (org.birdbro.lumen.manage.config - one guard class, three families,
 * no copy). Scoped to exactly the one internal exam-items path: the console
 * exam-item endpoints stay behind user perms, the machine read behind the internal
 * key.
 *
 * @author birdbro
 */
@Configuration
public class InternalExamItemApiWebConfig implements WebMvcConfigurer {

    private final String internalKey;

    public InternalExamItemApiWebConfig(
            @Value("${lumen.internal-api-key:}") String internalKey) {
        this.internalKey = internalKey;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new InternalKeyInterceptor(internalKey))
                .addPathPatterns("/api/v1/setting/internal/exam-items/list");
    }
}
