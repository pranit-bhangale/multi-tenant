package com.pranit.tenant;

import com.pranit.tenant.shared.api.exception.InvalidTenantStateException;
import com.pranit.tenant.shared.api.exception.TenantNotFoundException;
import com.pranit.tenant.shared.infrastructure.exception.GlobalExceptionHandler;
import com.pranit.tenant.shared.infrastructure.exception.ProblemDetailFactory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies RFC 9457 {@link org.springframework.http.ProblemDetail} formatting across
 * the sealed {@code DomainException} hierarchy and Bean Validation errors.
 */
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new DummyController())
                .setControllerAdvice(new GlobalExceptionHandler(new ProblemDetailFactory()))
                .build();
    }

    @Test
    void mapsTenantNotFoundToProblemDetail() throws Exception {
        mockMvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Tenant Not Found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.errorCode").value("TENANT_NOT_FOUND"))
                .andExpect(jsonPath("$.detail").value("Missing tenant acme"));
    }

    @Test
    void mapsInvalidTenantStateToProblemDetail() throws Exception {
        mockMvc.perform(get("/test/invalid-state"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Invalid Tenant State"))
                .andExpect(jsonPath("$.errorCode").value("INVALID_TENANT_STATE"));
    }

    @Test
    void mapsValidationErrorsToProblemDetailWithViolations() throws Exception {
        mockMvc.perform(post("/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.violations.name").value("must not be blank"));
    }

    @RestController
    @RequestMapping("/test")
    static class DummyController {

        @GetMapping("/not-found")
        void notFound() {
            throw new TenantNotFoundException("Missing tenant acme");
        }

        @GetMapping("/invalid-state")
        void invalidState() {
            throw new InvalidTenantStateException("Already active");
        }

        @PostMapping("/validate")
        void validate(@Valid @RequestBody final DummyRequest request) {
        }
    }

    record DummyRequest(@NotBlank(message = "must not be blank") String name) {
    }
}
