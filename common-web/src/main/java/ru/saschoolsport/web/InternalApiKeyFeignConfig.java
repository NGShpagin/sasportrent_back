package ru.saschoolsport.web;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
public class InternalApiKeyFeignConfig {

    private static final String HEADER = "X-Internal-Api-Key";

    @Bean
    @Profile("!test")
    RequestInterceptor internalApiKeyInterceptor(@Value("${app.internal-api-key}") String key) {
        return template -> {
            if (key != null && !key.isBlank()) {
                template.header(HEADER, key);
            }
        };
    }
}
