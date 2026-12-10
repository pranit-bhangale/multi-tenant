package com.pranit.tenant.shared.infrastructure.web;

import org.jspecify.annotations.NullMarked;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.accept.ApiVersionParser;
import org.springframework.web.servlet.config.annotation.ApiVersionConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Configures Spring Boot 4 header-based API versioning via {@code X-API-Version}
 * (defaulting to {@code v1}).
 */
@Configuration
public class ApiVersioning implements WebMvcConfigurer {

    @Override
    public void configureApiVersioning(final ApiVersionConfigurer configurer) {
        configurer
                .useRequestHeader("X-API-Version")
                .setVersionParser(new VersionParser())
                .addSupportedVersions("v1")
                .setDefaultVersion("v1")
                .detectSupportedVersions(false);
    }

    @NullMarked
    private static final class VersionParser implements ApiVersionParser<Integer> {

        @Override
        public Integer parseVersion(final String version) {
            if (!version.matches("v\\d+")) throw new IllegalArgumentException("Invalid API version: " + version);
            return Integer.parseInt(version.substring(1));
        }
    }
}
