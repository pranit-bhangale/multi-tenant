package com.pranit.tenant;

import com.pranit.tenant.security.internal.jwt.RsaKeyProvider;
import com.pranit.tenant.security.internal.properties.JwtProperties;
import com.pranit.tenant.shared.api.event.TenantProvisioningEvent;
import com.pranit.tenant.shared.api.exception.InvalidTenantStateException;
import com.pranit.tenant.tenancy.api.SchemaNameValidator;
import com.pranit.tenant.tenancy.application.service.impl.TenantProvisioningTemplate;
import com.pranit.tenant.tenancy.internal.domain.entity.Tenant;
import com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus;
import com.pranit.tenant.tenancy.internal.infrastructure.datasource.TenantAwareDataSource;
import com.pranit.tenant.tenancy.internal.infrastructure.hibernate.CurrentTenantIdentifierResolverImpl;
import com.pranit.tenant.tenancy.internal.infrastructure.hibernate.SchemaMultiTenantConnectionProvider;
import com.pranit.tenant.tenancy.internal.infrastructure.isolation.SchemaIsolationFactory;
import com.pranit.tenant.tenancy.internal.infrastructure.isolation.TenantIsolationFactory;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.env.MockEnvironment;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

/**
 * Verifies GoF Design Patterns and production-safety guards:
 * Singleton ({@link SchemaNameValidator}), Abstract Factory ({@link TenantIsolationFactory}),
 * Template Method + Rollback + ReentrantLock ({@link TenantProvisioningTemplate}),
 * Domain State Machine ({@link TenantStatus}), and {@code prod} profile fail-fast RSA key enforcement.
 */
class ProductionPatternsTest {

    @Test
    void singletonSchemaValidatorEnforcesStrictAllowlist() {
        assertThat(SchemaNameValidator.INSTANCE.isValidTenantSchema("tenant_acme_01")).isTrue();
        assertThat(SchemaNameValidator.INSTANCE.isValidSchemaOrPlatform("platform")).isTrue();
        assertThat(SchemaNameValidator.INSTANCE.isValidTenantSchema("public")).isFalse();
        assertThat(SchemaNameValidator.INSTANCE.isValidTenantSchema("tenant_acme; DROP TABLE users")).isFalse();
    }

    @Test
    void abstractFactoryProducesCoordinatedIsolationFamily() {
        final TenantIsolationFactory factory = new SchemaIsolationFactory();
        final DataSource dataSource = mock(DataSource.class);

        assertThat(factory.createTenantAwareDataSource(dataSource))
                .isInstanceOf(TenantAwareDataSource.class);
        assertThat(factory.createIdentifierResolver())
                .isInstanceOf(CurrentTenantIdentifierResolverImpl.class);
        assertThat(factory.createConnectionProvider(dataSource))
                .isInstanceOf(SchemaMultiTenantConnectionProvider.class);
        assertThat(factory.createJooqCustomizer(dataSource)).isNotNull();
    }

    @Test
    void tenantStateMachineEnforcesValidLifecycleTransitions() {
        final Tenant tenant = Tenant.builder()
                .id(UUID.randomUUID())
                .companyName("Acme")
                .companyCode("acme")
                .schemaName("tenant_acme")
                .status(TenantStatus.PENDING)
                .build();

        assertThatThrownBy(() -> tenant.transitionTo(TenantStatus.ACTIVE))
                .isInstanceOf(InvalidTenantStateException.class);

        tenant.transitionTo(TenantStatus.PROVISIONING);
        tenant.transitionTo(TenantStatus.APPROVED);
        tenant.transitionTo(TenantStatus.ACTIVE);
        assertThat(tenant.getStatus().isOperational()).isTrue();

        tenant.transitionTo(TenantStatus.INACTIVE);
        assertThat(tenant.getStatus().isOperational()).isFalse();
        tenant.transitionTo(TenantStatus.ACTIVE);
        tenant.transitionTo(TenantStatus.SUSPENDED);
        tenant.transitionTo(TenantStatus.ACTIVE);
        assertThat(tenant.getStatus()).isEqualTo(TenantStatus.ACTIVE);
    }

    @Test
    void templateMethodRollsBackSchemaAndStatusOnFailure() {
        final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        final List<TenantProvisioningEvent> events = new ArrayList<>();
        doAnswer(inv -> {
            events.add(inv.getArgument(0));
            return null;
        }).when(publisher).publishEvent(any(TenantProvisioningEvent.class));

        final UUID tenantId = UUID.randomUUID();
        final List<String> actions = new ArrayList<>();

        final var template = new TenantProvisioningTemplate(publisher) {
            @Override
            protected Tenant loadTenant(final UUID id) {
                return Tenant.builder()
                        .id(id)
                        .companyName("Acme")
                        .companyCode("acme")
                        .schemaName("tenant_acme")
                        .adminUsername("admin")
                        .build();
            }

            @Override
            protected void createSchema(final String schemaName) {
                actions.add("create:" + schemaName);
            }

            @Override
            protected void runMigrations(final String schemaName) {
                throw new IllegalStateException("Simulated migration failure");
            }

            @Override
            protected void afterMigrationsHook(final Tenant tenant, final String schemaName) {
                actions.add("hook");
            }

            @Override
            protected void markApproved(final UUID id, final String schemaName) {
                actions.add("approve");
            }

            @Override
            protected void onProvisioningSucceeded(final Tenant tenant) {
                actions.add("notify");
            }

            @Override
            protected void dropSchemaCascade(final String schemaName) {
                actions.add("drop:" + schemaName);
            }

            @Override
            protected void resetStatusToPending(final UUID id) {
                actions.add("reset:" + id);
            }
        };

        new TestInvoker(template).run(tenantId);

        assertThat(actions).containsExactly(
                "create:tenant_acme",
                "drop:tenant_acme",
                "reset:" + tenantId
        );
        assertThat(events.getLast()).isInstanceOf(TenantProvisioningEvent.Failed.class);
    }

    @Test
    void rsaKeyProviderFailsFastInProdWithoutPemPaths() {
        final MockEnvironment prodEnv = new MockEnvironment();
        prodEnv.setActiveProfiles("prod");
        final JwtProperties props = new JwtProperties("issuer", 900, 86400, "", "");

        assertThatThrownBy(() -> new RsaKeyProvider(props, prodEnv))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("prod");
    }

    static class TestInvoker extends TenantProvisioningTemplate {
        private final TenantProvisioningTemplate delegate;

        TestInvoker(final TenantProvisioningTemplate delegate) {
            super(event -> {
            });
            this.delegate = delegate;
        }

        void run(final UUID tenantId) {
            delegateRun(tenantId);
        }

        private void delegateRun(final UUID tenantId) {
            try {
                final var method = TenantProvisioningTemplate.class
                        .getDeclaredMethod("executeProvisioning", UUID.class);
                method.setAccessible(true);
                method.invoke(delegate, tenantId);
            } catch (final Exception ex) {
                throw new RuntimeException(ex);
            }
        }

        @Override
        protected Tenant loadTenant(final UUID tenantId) {
            return null;
        }

        @Override
        protected void createSchema(final String schemaName) {
        }

        @Override
        protected void runMigrations(final String schemaName) {
        }

        @Override
        protected void afterMigrationsHook(final Tenant tenant, final String schemaName) {
        }

        @Override
        protected void markApproved(final UUID tenantId, final String schemaName) {
        }

        @Override
        protected void onProvisioningSucceeded(final Tenant tenant) {
        }

        @Override
        protected void dropSchemaCascade(final String schemaName) {
        }

        @Override
        protected void resetStatusToPending(final UUID tenantId) {
        }
    }
}
