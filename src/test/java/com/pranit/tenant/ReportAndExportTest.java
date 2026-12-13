package com.pranit.tenant;

import com.pranit.tenant.identity.api.PermissionName;
import com.pranit.tenant.identity.api.RoleName;
import com.pranit.tenant.identity.api.UserCredentialView;
import com.pranit.tenant.identity.application.dto.TenantRbacReportResponse.RoleBreakdownRow;
import com.pranit.tenant.identity.application.dto.TenantRbacReportResponse.UserAccessRow;
import com.pranit.tenant.identity.application.service.impl.IdentityReportServiceImpl;
import com.pranit.tenant.identity.internal.repository.jooq.IdentityReportJooqRepository;
import com.pranit.tenant.identity.internal.repository.jooq.IdentityReportJooqRepository.UserCountMetrics;
import com.pranit.tenant.security.api.ParsedToken;
import com.pranit.tenant.security.api.UserDetail;
import com.pranit.tenant.security.internal.jwt.JwtTokenServiceImpl;
import com.pranit.tenant.security.internal.jwt.RsaKeyProvider;
import com.pranit.tenant.security.internal.properties.JwtProperties;
import com.pranit.tenant.shared.api.exception.InvalidDomainRequestException;
import com.pranit.tenant.shared.infrastructure.export.*;
import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.application.dto.TenantReportResponse.StatusBreakdownRow;
import com.pranit.tenant.tenancy.application.dto.TenantReportResponse.TenantSummaryRow;
import com.pranit.tenant.tenancy.application.service.impl.TenantReportServiceImpl;
import com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus;
import com.pranit.tenant.tenancy.internal.repository.jooq.TenantReportJooqRepository;
import com.pranit.tenant.tenancy.internal.repository.jooq.TenantReportJooqRepository.TenantMetrics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Verifies jOOQ-backed Platform & Tenant RBAC report aggregation, CSV/JSON/PDF Strategy exports,
 * CSV formula-injection neutralization, and JWT {@code email} claim propagation.
 */
class ReportAndExportTest {

    private final ReportExportService exportService = new ReportExportService(List.of(
            new CsvReportExportStrategy(),
            new JsonReportExportStrategy(),
            new PdfReportExportStrategy()
    ));

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void exportFormatsSupportCsvFormulaSanitizationJsonAndValidPdf() {
        final ExportReportData data = ExportReportData.builder()
                .title("RBAC Report")
                .subtitle("Schema: tenant_acme")
                .summaryMetrics(Map.of("Total", "2", "Active", "2"))
                .headers(List.of("User", "Note"))
                .rows(List.of(
                        List.of("alice", "=CMD('calc')"),
                        List.of("bob", "hello, world")
                ))
                .rawPayload(Map.of("total", 2))
                .baseFilename("rbac-report")
                .build();

        final ExportedDocument csv = exportService.export(ExportFormat.CSV, data);
        assertThat(csv.filename()).isEqualTo("rbac-report.csv");
        final String csvText = new String(csv.content(), StandardCharsets.UTF_8);
        assertThat(csvText).contains("'=CMD('calc')");
        assertThat(csvText).contains("\"hello, world\"");

        final ExportedDocument json = exportService.export(ExportFormat.JSON, data);
        assertThat(json.mediaType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThat(new String(json.content(), StandardCharsets.UTF_8)).contains("\"total\" : 2");

        final ExportedDocument pdf = exportService.export(ExportFormat.PDF, data);
        assertThat(pdf.mediaType()).isEqualTo(MediaType.APPLICATION_PDF);
        final String pdfText = new String(pdf.content(), StandardCharsets.US_ASCII);
        assertThat(pdfText).startsWith("%PDF-1.4");
        assertThat(pdfText).contains("RBAC Report");
        assertThat(pdfText).endsWith("%%EOF\n");

        assertThatThrownBy(() -> ExportFormat.from("xlsx"))
                .isInstanceOf(InvalidDomainRequestException.class);
    }

    @Test
    void tenantRbacReportExportsCsvJsonAndPdf() {
        final UUID tenantId = UUID.randomUUID();
        TenantContext.setCurrentTenant(tenantId);
        TenantContext.setCurrentSchema("tenant_acme");

        final IdentityReportJooqRepository repo = mock(IdentityReportJooqRepository.class);
        when(repo.fetchUserCountMetrics()).thenReturn(new UserCountMetrics(3, 2, 1, 0));
        when(repo.fetchRoleBreakdown()).thenReturn(List.of(
                RoleBreakdownRow.builder().roleName("TENANT_ADMIN").description("Admin").assignedUserCount(1).assignedPermissionCount(9).build()
        ));
        when(repo.fetchUsersAccessMatrix(false)).thenReturn(List.of(
                UserAccessRow.builder()
                        .userId(UUID.randomUUID())
                        .username("acme_admin")
                        .email("admin@acme.com")
                        .enabled(true)
                        .deleted(false)
                        .roles(Set.of("TENANT_ADMIN"))
                        .effectivePermissions(Set.of("USER_READ", "REPORT_EXPORT"))
                        .build()
        ));

        final IdentityReportServiceImpl service = new IdentityReportServiceImpl(repo, exportService, Runnable::run);
        final ExportedDocument pdf = service.exportRbacReport(ExportFormat.PDF, false);

        assertThat(pdf.filename()).isEqualTo("rbac-report-tenant_acme.pdf");
        assertThat(new String(pdf.content(), StandardCharsets.US_ASCII)).startsWith("%PDF-1.4");
    }

    @Test
    void platformTenantReportAggregatesMetricsAndExportsPdf() {
        final TenantReportJooqRepository repo = mock(TenantReportJooqRepository.class);
        when(repo.fetchTenantMetrics()).thenReturn(new TenantMetrics(4, 2, 1, 0, 1, 0, 0, 0));
        when(repo.fetchStatusBreakdown()).thenReturn(List.of(
                StatusBreakdownRow.builder().status(TenantStatus.ACTIVE).count(2).build(),
                StatusBreakdownRow.builder().status(TenantStatus.PENDING).count(1).build()
        ));
        when(repo.fetchTenantSummaries(false)).thenReturn(List.of(
                TenantSummaryRow.builder()
                        .tenantId(UUID.randomUUID())
                        .companyName("Acme Corp")
                        .companyCode("acme")
                        .schemaName("tenant_acme")
                        .email("contact@acme.com")
                        .status(TenantStatus.ACTIVE)
                        .deleted(false)
                        .adminUsername("acme_admin")
                        .adminEmail("admin@acme.com")
                        .createdAt(Instant.now())
                        .build()
        ));

        final TenantReportServiceImpl service = new TenantReportServiceImpl(repo, exportService, Runnable::run);
        final var report = service.getPlatformTenantReport(false);
        assertThat(report.totalTenants()).isEqualTo(4);
        assertThat(report.activeTenants()).isEqualTo(2);
        assertThat(report.tenants()).hasSize(1);

        final ExportedDocument csv = service.exportPlatformTenantReport(ExportFormat.CSV, false);
        assertThat(new String(csv.content(), StandardCharsets.UTF_8)).contains("Acme Corp,acme,tenant_acme,ACTIVE");
    }

    @Test
    void jwtAccessTokenPropagatesUserEmailToParsedPrincipal() {
        final JwtProperties props = new JwtProperties("issuer", 900, 86400, "", "");
        final JwtTokenServiceImpl jwtService = new JwtTokenServiceImpl(props, new RsaKeyProvider(props));
        final UserDetail user = UserDetail.from(
                UserCredentialView.builder()
                        .id(UUID.randomUUID())
                        .username("alice")
                        .email("alice@acme.com")
                        .passwordHash("hash")
                        .enabled(true)
                        .deleted(false)
                        .roles(Set.of(RoleName.ANALYST))
                        .permissions(Set.of(PermissionName.REPORT_VIEW, PermissionName.REPORT_EXPORT))
                        .build(),
                UUID.randomUUID(),
                "tenant_acme"
        );

        final ParsedToken parsed = jwtService.parseAndValidate(jwtService.issueAccessToken(user));
        final UserDetail fromToken = UserDetail.fromToken(parsed, parsed.schemaName());

        assertThat(parsed.email()).isEqualTo("alice@acme.com");
        assertThat(fromToken.email()).isEqualTo("alice@acme.com");
    }
}
