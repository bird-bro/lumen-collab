package org.birdbro.lumen.endo.station.config;

import feign.RequestInterceptor;
import feign.RequestTemplate;

import cn.hutool.core.util.StrUtil;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Every internal Feign call carries the shared counterparty key.
 *
 * @author birdbro
 */
@Configuration
public class FeignInternalKeyConfig {

    @Bean
    public RequestInterceptor internalKeyRequestInterceptor(
            @Value("${lumen.internal-api-key:}") String internalKey) {
        return (RequestTemplate template) -> {
            if (StrUtil.isNotBlank(internalKey)) {
                template.header("X-Internal-Key", internalKey);
            }
        };
    }
}
