import React, { useCallback, useEffect, useState } from "react";
import {
  BarChart3,
  Download,
  FileSpreadsheet,
  FileJson,
  FileText,
  RefreshCw,
  Search,
  ShieldAlert,
  Lock,
} from "lucide-react";
import {
  BarChart,
  Bar,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip as RechartsTooltip,
  ResponsiveContainer,
} from "recharts";
import {
  Card,
  CardHeader,
  CardTitle,
  CardDescription,
  CardContent,
} from "@/components/ui/Card";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/Badge";
import { Input } from "@/components/ui/Input";
import { useAuth } from "@/context/AuthContext";
import { tenantService } from "@/services/tenantService";
import { reportService } from "@/services/reportService";
import { formatPermissionLabel, formatRoleLabel } from "@/utils/rbac";
import type { ExportFormat } from "@/types/api";
import type { TenantReportResponse } from "@/types/tenant";
import type { TenantRbacReportResponse } from "@/types/identity";

export const ReportsView: React.FC = () => {
  const { isSuperAdmin, canViewReports, canExportReports } = useAuth();
  const [includeDeleted, setIncludeDeleted] = useState(false);
  const [matrixFilter, setMatrixFilter] = useState("");
  const [loading, setLoading] = useState(true);
  const [exporting, setExporting] = useState<ExportFormat | null>(null);
  const [error, setError] = useState<string | null>(null);

  const [platformReport, setPlatformReport] =
    useState<TenantReportResponse | null>(null);
  const [rbacReport, setRbacReport] = useState<TenantRbacReportResponse | null>(
    null,
  );

  const fetchReport = useCallback(async () => {
    if (!canViewReports) return;
    setLoading(true);
    setError(null);
    try {
      if (isSuperAdmin) {
        const res = await tenantService.getPlatformReport(includeDeleted);
        setPlatformReport(res);
      } else {
        const res = await reportService.getRbacReport(includeDeleted);
        setRbacReport(res);
      }
    } catch (err: unknown) {
      setError(
        err instanceof Error ? err.message : "Failed to generate jOOQ report",
      );
    } finally {
      setLoading(false);
    }
  }, [canViewReports, isSuperAdmin, includeDeleted]);

  useEffect(() => {
    fetchReport();
  }, [fetchReport]);

  if (!canViewReports) {
    return (
      <Card className="p-8 text-center space-y-3">
        <div className="inline-flex size-12 items-center justify-center rounded-2xl bg-amber-500/10 text-amber-500 mx-auto">
          <Lock className="size-6" />
        </div>
        <h2 className="text-base font-bold text-foreground">
          Access Restricted
        </h2>
        <p className="text-xs text-muted-foreground">
          Requires <code className="font-mono">PERM_REPORT_VIEW</code> or
          Platform Admin role.
        </p>
      </Card>
    );
  }

  const handleExport = async (format: ExportFormat) => {
    setExporting(format);
    setError(null);
    try {
      if (isSuperAdmin) {
        await tenantService.exportPlatformReport(format, includeDeleted);
      } else {
        await reportService.exportRbacReport(format, includeDeleted);
      }
    } catch (err: unknown) {
      setError(
        err instanceof Error
          ? err.message
          : `Failed to export ${format.toUpperCase()}`,
      );
    } finally {
      setExporting(null);
    }
  };

  const filteredAccessRows = (rbacReport?.userAccessMatrix ?? []).filter(
    (row) => {
      const q = matrixFilter.trim().toLowerCase();
      if (!q) return true;
      return (
        row.username.toLowerCase().includes(q) ||
        row.email.toLowerCase().includes(q) ||
        row.roles.some((r) => r.toLowerCase().includes(q))
      );
    },
  );

  const filteredTenantRows = (platformReport?.tenants ?? []).filter((row) => {
    const q = matrixFilter.trim().toLowerCase();
    if (!q) return true;
    return (
      row.companyName.toLowerCase().includes(q) ||
      row.companyCode.toLowerCase().includes(q) ||
      row.status.toLowerCase().includes(q)
    );
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-col md:flex-row md:items-center justify-between border-b border-border pb-4 gap-4">
        <div>
          <h1 className="text-xl font-bold tracking-tight text-foreground flex items-center gap-2">
            <BarChart3 className="size-5 text-primary" />
            {isSuperAdmin
              ? "Platform Tenant Governance Report"
              : "Tenant RBAC Analytical Report"}
          </h1>
          <p className="text-xs text-muted-foreground mt-0.5">
            {isSuperAdmin
              ? "Single-pass aggregation over platform.tenants with CSV, JSON, and PDF export"
              : `Multi-table aggregation across users, roles, and permissions in ${rbacReport?.tenantSchema || "active schema"}`}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button
            variant="outline"
            size="sm"
            onClick={fetchReport}
            disabled={loading}
            className="gap-1.5"
          >
            <RefreshCw
              className={`size-3.5 ${loading ? "animate-spin" : ""}`}
            />
            Refresh
          </Button>
          {canExportReports && (
            <>
              <Button
                variant="outline"
                size="sm"
                disabled={exporting !== null}
                onClick={() => handleExport("csv")}
                className="gap-1.5 text-xs"
              >
                <FileSpreadsheet className="size-3.5 text-emerald-500" />
                {exporting === "csv" ? "Exporting..." : "Export CSV"}
              </Button>
              <Button
                variant="outline"
                size="sm"
                disabled={exporting !== null}
                onClick={() => handleExport("json")}
                className="gap-1.5 text-xs"
              >
                <FileJson className="size-3.5 text-blue-500" />
                {exporting === "json" ? "Exporting..." : "Export JSON"}
              </Button>
              <Button
                size="sm"
                disabled={exporting !== null}
                onClick={() => handleExport("pdf")}
                className="gap-1.5 text-xs"
              >
                <FileText className="size-3.5" />
                {exporting === "pdf" ? "Exporting..." : "Export PDF"}
              </Button>
            </>
          )}
        </div>
      </div>

      {error && (
        <div className="p-3 rounded-lg border border-red-500/20 bg-red-500/10 text-red-600 dark:text-red-400 text-xs flex items-center gap-2">
          <ShieldAlert className="size-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {/* Filter & Toggle Row */}
      <Card>
        <CardContent className="p-4 flex flex-col sm:flex-row items-center justify-between gap-3">
          <div className="relative w-full max-w-sm">
            <Input
              placeholder={
                isSuperAdmin
                  ? "Filter report rows by company or status..."
                  : "Filter matrix by username, email, or role..."
              }
              value={matrixFilter}
              onChange={(e) => setMatrixFilter(e.target.value)}
              icon={<Search className="size-3.5" />}
            />
          </div>
          <label className="flex items-center gap-2 text-xs text-muted-foreground cursor-pointer select-none">
            <input
              type="checkbox"
              checked={includeDeleted}
              onChange={(e) => setIncludeDeleted(e.target.checked)}
              className="rounded border-border accent-primary"
            />
            <span>Include soft-deleted records</span>
          </label>
        </CardContent>
      </Card>

      {isSuperAdmin && platformReport ? (
        <>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-4">
            <Card className="p-4">
              <div className="text-[11px] text-muted-foreground">
                Total Tenants
              </div>
              <div className="text-2xl font-bold text-foreground mt-1">
                {platformReport.totalTenants}
              </div>
            </Card>
            <Card className="p-4">
              <div className="text-[11px] text-muted-foreground">Active</div>
              <div className="text-2xl font-bold text-emerald-500 mt-1">
                {platformReport.activeTenants}
              </div>
            </Card>
            <Card className="p-4">
              <div className="text-[11px] text-muted-foreground">
                Pending / Approved
              </div>
              <div className="text-2xl font-bold text-amber-500 mt-1">
                {platformReport.pendingTenants + platformReport.approvedTenants}
              </div>
            </Card>
            <Card className="p-4">
              <div className="text-[11px] text-muted-foreground">
                Suspended / Inactive
              </div>
              <div className="text-2xl font-bold text-red-500 mt-1">
                {platformReport.suspendedTenants +
                  platformReport.inactiveTenants}
              </div>
            </Card>
          </div>

          <Card>
            <CardHeader className="pb-2">
              <CardTitle className="text-sm font-semibold">
                Tenants Lifecycle Status
              </CardTitle>
              <CardDescription className="text-xs">
                Generated at{" "}
                {new Date(platformReport.generatedAt).toLocaleString()}
              </CardDescription>
            </CardHeader>
            <CardContent className="h-64">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={platformReport.statusBreakdown}>
                  <CartesianGrid strokeDasharray="3 3" opacity={0.15} />
                  <XAxis dataKey="status" tick={{ fontSize: 11 }} />
                  <YAxis allowDecimals={false} tick={{ fontSize: 11 }} />
                  <RechartsTooltip />
                  <Bar dataKey="count" fill="#3b82f6" radius={[6, 6, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </CardContent>
          </Card>

          <Card>
            <CardHeader className="pb-3 border-b border-border flex flex-row items-center justify-between">
              <div>
                <CardTitle className="text-sm font-semibold">
                  Tenant Governance Ledger
                </CardTitle>
                <CardDescription className="text-xs">
                  {filteredTenantRows.length} tenant(s)
                </CardDescription>
              </div>
              {canExportReports && (
                <span className="text-[11px] text-muted-foreground flex items-center gap-1">
                  <Download className="size-3" /> Exportable as CSV, JSON, PDF
                </span>
              )}
            </CardHeader>
            <CardContent className="p-0 overflow-x-auto">
              <table className="w-full text-left text-xs border-collapse">
                <thead>
                  <tr className="border-b border-border bg-muted/30 text-muted-foreground font-semibold uppercase tracking-wider text-[10px]">
                    <th className="py-3 px-4">Company</th>
                    <th className="py-3 px-4">Code</th>
                    <th className="py-3 px-4">Schema</th>
                    <th className="py-3 px-4">Admin</th>
                    <th className="py-3 px-4">Status</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-border">
                  {filteredTenantRows.map((row) => (
                    <tr key={row.tenantId} className="hover:bg-muted/20">
                      <td className="py-3 px-4 font-semibold text-foreground">
                        {row.companyName}
                      </td>
                      <td className="py-3 px-4">{row.companyCode}</td>
                      <td className="py-3 px-4 font-mono text-[11px] text-muted-foreground">
                        {row.schemaName}
                      </td>
                      <td className="py-3 px-4 text-muted-foreground">
                        @{row.adminUsername} ({row.adminEmail})
                      </td>
                      <td className="py-3 px-4">
                        <Badge status={row.status} />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </CardContent>
          </Card>
        </>
      ) : rbacReport ? (
        <>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-4">
            <Card className="p-4">
              <div className="text-[11px] text-muted-foreground">
                Total Users
              </div>
              <div className="text-2xl font-bold text-foreground mt-1">
                {rbacReport.totalUsers}
              </div>
            </Card>
            <Card className="p-4">
              <div className="text-[11px] text-muted-foreground">
                Active Users
              </div>
              <div className="text-2xl font-bold text-emerald-500 mt-1">
                {rbacReport.activeUsers}
              </div>
            </Card>
            <Card className="p-4">
              <div className="text-[11px] text-muted-foreground">
                Disabled Users
              </div>
              <div className="text-2xl font-bold text-amber-500 mt-1">
                {rbacReport.disabledUsers}
              </div>
            </Card>
            <Card className="p-4">
              <div className="text-[11px] text-muted-foreground">
                Soft-Deleted
              </div>
              <div className="text-2xl font-bold text-red-500 mt-1">
                {rbacReport.softDeletedUsers}
              </div>
            </Card>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <Card>
              <CardHeader className="pb-2">
                <CardTitle className="text-sm font-semibold">
                  Role Distribution
                </CardTitle>
                <CardDescription className="text-xs">
                  Assigned users vs permissions per role
                </CardDescription>
              </CardHeader>
              <CardContent className="h-64">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={rbacReport.roleBreakdown}>
                    <CartesianGrid strokeDasharray="3 3" opacity={0.15} />
                    <XAxis dataKey="roleName" tick={{ fontSize: 10 }} />
                    <YAxis allowDecimals={false} tick={{ fontSize: 11 }} />
                    <RechartsTooltip />
                    <Bar
                      dataKey="assignedUserCount"
                      name="Users"
                      fill="#10b981"
                      radius={[4, 4, 0, 0]}
                    />
                    <Bar
                      dataKey="assignedPermissionCount"
                      name="Permissions"
                      fill="#3b82f6"
                      radius={[4, 4, 0, 0]}
                    />
                  </BarChart>
                </ResponsiveContainer>
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="pb-3 border-b border-border">
                <CardTitle className="text-sm font-semibold">
                  Role Breakdown Summary
                </CardTitle>
                <CardDescription className="text-xs">
                  Generated {new Date(rbacReport.generatedAt).toLocaleString()}
                </CardDescription>
              </CardHeader>
              <CardContent className="p-0">
                <table className="w-full text-left text-xs border-collapse">
                  <thead>
                    <tr className="border-b border-border bg-muted/30 text-muted-foreground font-semibold uppercase tracking-wider text-[10px]">
                      <th className="py-3 px-4">Role</th>
                      <th className="py-3 px-4 text-right">Users</th>
                      <th className="py-3 px-4 text-right">Permissions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border">
                    {rbacReport.roleBreakdown.map((rb) => (
                      <tr key={rb.roleName} className="hover:bg-muted/20">
                        <td className="py-3 px-4">
                          <div className="font-semibold text-foreground">
                            {formatRoleLabel(rb.roleName)}
                          </div>
                          <div className="text-[10px] text-muted-foreground">
                            {rb.description}
                          </div>
                        </td>
                        <td className="py-3 px-4 text-right font-bold">
                          {rb.assignedUserCount}
                        </td>
                        <td className="py-3 px-4 text-right font-bold">
                          {rb.assignedPermissionCount}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </CardContent>
            </Card>
          </div>

          <Card>
            <CardHeader className="pb-3 border-b border-border flex flex-row items-center justify-between">
              <div>
                <CardTitle className="text-sm font-semibold">
                  Effective User Access Matrix
                </CardTitle>
              </div>
            </CardHeader>
            <CardContent className="p-0 overflow-x-auto">
              <table className="w-full text-left text-xs border-collapse">
                <thead>
                  <tr className="border-b border-border bg-muted/30 text-muted-foreground font-semibold uppercase tracking-wider text-[10px]">
                    <th className="py-3 px-4">User</th>
                    <th className="py-3 px-4">Status</th>
                    <th className="py-3 px-4">Roles</th>
                    <th className="py-3 px-4">Effective Permissions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-border">
                  {filteredAccessRows.map((row) => (
                    <tr key={row.userId} className="hover:bg-muted/20">
                      <td className="py-3 px-4">
                        <div className="font-semibold text-foreground">
                          @{row.username}
                        </div>
                        <div className="text-[10px] text-muted-foreground">
                          {row.email}
                        </div>
                      </td>
                      <td className="py-3 px-4">
                        {row.deleted ? (
                          <Badge variant="destructive">Deleted</Badge>
                        ) : row.enabled ? (
                          <Badge variant="success">Active</Badge>
                        ) : (
                          <Badge variant="warning">Disabled</Badge>
                        )}
                      </td>
                      <td className="py-3 px-4">
                        <div className="flex flex-wrap gap-1">
                          {row.roles.map((r) => (
                            <Badge
                              key={r}
                              variant="default"
                              className="text-[9px] px-1.5 py-0"
                            >
                              {formatRoleLabel(r)}
                            </Badge>
                          ))}
                        </div>
                      </td>
                      <td className="py-3 px-4">
                        <div className="flex flex-wrap gap-1">
                          {row.effectivePermissions.map((p) => (
                            <Badge
                              key={p}
                              variant="outline"
                              className="text-[9px] px-1.5 py-0"
                            >
                              {formatPermissionLabel(p)}
                            </Badge>
                          ))}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </CardContent>
          </Card>
        </>
      ) : null}
    </div>
  );
};
