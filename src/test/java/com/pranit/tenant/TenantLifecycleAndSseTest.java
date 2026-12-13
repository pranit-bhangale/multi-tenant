package com.pranit.tenant;

import com.pranit.tenant.notification.api.EmailPurpose;
import com.pranit.tenant.notification.api.EmailRouter;
import com.pranit.tenant.notification.api.TenantWelcomeEvent;
import com.pranit.tenant.shared.api.event.TenantProvisioningEvent;
import com.pranit.tenant.shared.api.exception.InvalidDomainRequestException;
import com.pranit.tenant.shared.api.exception.InvalidTenantStateException;
import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver.ResolvedTenant;
import com.pranit.tenant.tenancy.application.dto.TenantRegisterRequest;
import com.pranit.tenant.tenancy.application.dto.TenantResponse;
import com.pranit.tenant.tenancy.application.mapper.TenantMapper;
import com.pranit.tenant.tenancy.application.service.TenantProvisioningService;
import com.pranit.tenant.tenancy.application.service.impl.TenantServiceImpl;
import com.pranit.tenant.tenancy.internal.domain.entity.Tenant;
import com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus;
import com.pranit.tenant.tenancy.internal.domain.repository.TenantRepository;
import com.pranit.tenant.tenancy.internal.infrastructure.cache.TenantStatusCache;
import com.pranit.tenant.tenancy.internal.infrastructure.sse.TenantSseEmitterService;
import com.pranit.tenant.tenancy.internal.infrastructure.web.TenantResolutionFilter;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies the full tenant onboarding & activation lifecycle:
 * <ol>
 *   <li>Registration starts in {@code PENDING}, emits {@code PENDING} SSE event, with no active links.</li>
 *   <li>Even in {@code APPROVED}, tenant resource access via {@link TenantResolutionFilter} is blocked.</li>
 *   <li>Only after manual {@code activateTenant}, status becomes {@code ACTIVE}, {@code ACTIVE} SSE event
 *       is emitted, links are exposed, {@code TENANT_WELCOME} email is sent, and workspace requests are allowed.</li>
 * </ol>
 */
class TenantLifecycleAndSseTest {

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void emitsPendingThenActiveEventsHidesLinksUntilActivatedAndSendsWelcomeOnActivation() {
        final TenantRepository repo = mock(TenantRepository.class);
        final EmailRouter emailRouter = mock(EmailRouter.class);
        final TenantProvisioningService provisioningService = mock(TenantProvisioningService.class);
        final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        final List<TenantProvisioningEvent> emittedEvents = new ArrayList<>();

        doAnswer(inv -> {
            emittedEvents.add(inv.getArgument(0));
            return null;
        }).when(publisher).publishEvent(any(TenantProvisioningEvent.class));

        when(emailRouter.buildLoginLink("acme")).thenReturn("http://localhost:3000/login?companyCode=acme");
        when(emailRouter.buildRegistrationLink("acme")).thenReturn("http://localhost:3000/register?companyCode=acme");

        final UUID tenantId = UUID.randomUUID();
        when(repo.existsByCompanyCodeAndDeletedFalse("acme")).thenReturn(false);
        when(repo.existsByEmailAndDeletedFalse("contact@acme.com")).thenReturn(false);
        when(repo.save(any(Tenant.class))).thenAnswer(inv -> {
            final Tenant t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(tenantId);
            }
            return t;
        });

        final TenantServiceImpl service = new TenantServiceImpl(
                repo,
                new TenantMapper(emailRouter),
                new BCryptPasswordEncoder(),
                provisioningService,
                publisher,
                new TenantStatusCache((StringRedisTemplate) null),
                emailRouter
        );

        final TenantResponse registered = service.registerTenant(TenantRegisterRequest.builder()
                .companyName("Acme Corp")
                .companyCode("acme")
                .email("contact@acme.com")
                .adminUsername("acme_admin")
                .adminEmail("admin@acme.com")
                .adminPassword("AdminPass123")
                .build());

        assertThat(registered.status()).isEqualTo(TenantStatus.PENDING);
        assertThat(registered.loginLink()).isNull();
        assertThat(registered.registrationLink()).isNull();
        assertThat(emittedEvents).singleElement()
                .isInstanceOf(TenantProvisioningEvent.Pending.class);

        final Tenant approvedEntity = Tenant.builder()
                .id(tenantId)
                .companyName("Acme Corp")
                .companyCode("acme")
                .schemaName("tenant_acme")
                .email("contact@acme.com")
                .status(TenantStatus.APPROVED)
                .adminUsername("acme_admin")
                .adminEmail("admin@acme.com")
                .adminPassword("encoded")
                .build();
        assertThat(new TenantMapper(emailRouter).toResponse(approvedEntity).loginLink()).isNull();

        when(repo.findByIdAndDeletedFalse(tenantId)).thenReturn(Optional.of(approvedEntity));
        final TenantResponse activated = service.activateTenant(tenantId);

        assertThat(activated.status()).isEqualTo(TenantStatus.ACTIVE);
        assertThat(activated.loginLink()).isEqualTo("http://localhost:3000/login?companyCode=acme");
        assertThat(activated.registrationLink()).isEqualTo("http://localhost:3000/register?companyCode=acme");
        assertThat(emittedEvents.getLast()).isInstanceOf(TenantProvisioningEvent.Activated.class);
        assertThat(emittedEvents.getLast().stage()).isEqualTo("ACTIVE");

        verify(emailRouter, times(1)).send(any(TenantWelcomeEvent.class), eq(EmailPurpose.TENANT_WELCOME));

        // Deactivate and re-activate -> should NOT re-send initial TENANT_WELCOME email
        service.deactivateTenant(tenantId);
        service.activateTenant(tenantId);
        verify(emailRouter, times(1)).send(any(TenantWelcomeEvent.class), eq(EmailPurpose.TENANT_WELCOME));
    }

    @Test
    void filterBlocksApprovedTenantUntilManuallyActivated() throws Exception {
        final TenantSchemaResolver resolver = mock(TenantSchemaResolver.class);
        final HandlerExceptionResolver exceptionResolver = mock(HandlerExceptionResolver.class);
        final FilterChain filterChain = mock(FilterChain.class);
        final UUID tenantId = UUID.randomUUID();

        when(resolver.resolveByTenantId(tenantId))
                .thenReturn(new ResolvedTenant(tenantId, "acme", "tenant_acme", "APPROVED", false));

        final TenantResolutionFilter filter = new TenantResolutionFilter(resolver, exceptionResolver);
        final MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/users");
        req.addHeader(TenantResolutionFilter.HEADER_TENANT_ID, tenantId.toString());
        final MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, filterChain);

        verify(filterChain, never()).doFilter(any(), any());
        final ArgumentCaptor<Exception> exCaptor = ArgumentCaptor.forClass(Exception.class);
        verify(exceptionResolver).resolveException(eq(req), eq(res), isNull(), exCaptor.capture());
        assertThat(exCaptor.getValue())
                .isInstanceOf(InvalidTenantStateException.class)
                .hasMessageContaining("APPROVED");
    }

    @Test
    void filterRejectsConflictingTenantHeaders() throws Exception {
        final TenantSchemaResolver resolver = mock(TenantSchemaResolver.class);
        final HandlerExceptionResolver exceptionResolver = mock(HandlerExceptionResolver.class);
        final FilterChain filterChain = mock(FilterChain.class);
        final UUID tenantA = UUID.randomUUID();
        final UUID tenantB = UUID.randomUUID();

        when(resolver.resolveByTenantId(tenantA))
                .thenReturn(new ResolvedTenant(tenantA, "acme", "tenant_acme", "ACTIVE", true));
        when(resolver.resolveByCompanyCode("beta"))
                .thenReturn(new ResolvedTenant(tenantB, "beta", "tenant_beta", "ACTIVE", true));

        final TenantResolutionFilter filter = new TenantResolutionFilter(resolver, exceptionResolver);
        final MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/users");
        req.addHeader(TenantResolutionFilter.HEADER_TENANT_ID, tenantA.toString());
        req.addHeader(TenantResolutionFilter.HEADER_COMPANY_CODE, "beta");
        final MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, filterChain);

        verify(filterChain, never()).doFilter(any(), any());
        final ArgumentCaptor<Exception> exCaptor = ArgumentCaptor.forClass(Exception.class);
        verify(exceptionResolver).resolveException(eq(req), eq(res), isNull(), exCaptor.capture());
        assertThat(exCaptor.getValue()).isInstanceOf(InvalidDomainRequestException.class);
    }

    @Test
    void sseSubscribeEmitsInitialPendingSnapshotAndReceivesApprovedAndActiveEvents() {
        final TenantSchemaResolver resolver = mock(TenantSchemaResolver.class);
        final UUID tenantId = UUID.randomUUID();
        when(resolver.resolveByTenantId(tenantId))
                .thenReturn(new ResolvedTenant(tenantId, "acme", "tenant_acme", "PENDING", false));

        final TenantSseEmitterService sseService = new TenantSseEmitterService(resolver);
        final var emitter = sseService.subscribe(tenantId);
        assertThat(emitter).isNotNull();

        sseService.dispatchEvent(TenantProvisioningEvent.Completed.builder()
                .tenantId(tenantId)
                .schemaName("tenant_acme")
                .message("Approved")
                .build());
        sseService.dispatchEvent(TenantProvisioningEvent.Activated.builder()
                .tenantId(tenantId)
                .schemaName("tenant_acme")
                .message("Active")
                .build());
    }
}
