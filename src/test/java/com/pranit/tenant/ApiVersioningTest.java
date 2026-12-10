package com.pranit.tenant;

import com.pranit.tenant.shared.infrastructure.web.ApiVersioning;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.config.annotation.ApiVersionConfigurer;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies {@link ApiVersioning} configuration and {@code X-API-Version} parsing semantics.
 */
class ApiVersioningTest {

    @Test
    void configuresHeaderVersioningAndParsesV1() {
        final ApiVersioning versioning = new ApiVersioning();
        final TestConfigurer configurer = new TestConfigurer();
        versioning.configureApiVersioning(configurer);

        assertThatCode(() -> configurer.parse("v1")).doesNotThrowAnyException();
        assertThatThrownBy(() -> configurer.parse("1.0"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid API version");
    }

    static class TestConfigurer extends ApiVersionConfigurer {
        private org.springframework.web.accept.ApiVersionParser<?> capturedParser;

        @Override
        public ApiVersionConfigurer setVersionParser(final org.springframework.web.accept.ApiVersionParser<?> parser) {
            this.capturedParser = parser;
            return super.setVersionParser(parser);
        }

        Object parse(final String v) {
            return capturedParser.parseVersion(v);
        }
    }
}
