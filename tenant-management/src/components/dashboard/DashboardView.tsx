import React, { useCallback, useEffect, useState } from "react";
import {
  Building2,
  Users,
  Shield,
  ArrowUpRight,
  Plus,
  Clock,
  RefreshCw,
  ShieldCheck,
  BarChart3,
  Radio,
} from "lucide-react";
import {
  PieChart,
  Pie,
  Cell,
  Tooltip as RechartsTooltip,
  ResponsiveContainer,
} from "recharts";
import {
  Card,
  CardHeader,
  CardTitle,
  CardContent,
  CardDescription,
} from "@/components/ui/Card";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/Badge";
import { useTenant } from "@/context/TenantContext";
import { useAuth } from "@/context/AuthContext";
import { tenantService } from "@/services/tenantService";
import { userService } from "@/services/userService";
import { roleService } from "@/services/roleService";
import { reportService } from "@/services/reportService";
import { formatRoleLabel } from "@/utils/rbac";
import type { TenantReportResponse, TenantResponse } from "@/types/tenant";
import type { TenantRbacReportResponse, UserResponse } from "@/types/identity";

interface DashboardViewProps {
  onNavigate: (path: string) => void;
  onOpenRegisterTenant: () => void;
  onOpenAddUser: () => void;
}

export const DashboardView: React.FC<DashboardViewProps> = ({
  onNavigate,
  onOpenRegisterTenant,
  onOpenAddUser,
}) => {
  const {
    isAuthenticated,
    canAccessTenants,
    canAccessUsers,
    canCreateUsers,
    canAccessRoles,
    canViewReports,
    isSuperAdmin,
    user,
  } = useAuth();
  const {
    tenants,
    activeTenant,
    liveEvents,
    refreshTenants,
    isLoadingTenants,
  } = useTenant();

  const [platformReport, setPlatformReport] =
    useState<TenantReportResponse | null>(null);
  const [rbacReport, setRbacReport] = useState<TenantRbacReportResponse | null>(
    null,
  );
  const [totalUsersCount, setTotalUsersCount] = useState<number>(0);
  const [recentUsers, setRecentUsers] = useState<UserResponse[]>([]);
  const [rolesCount, setRolesCount] = useState<number>(0);
  const [loadingMetrics, setLoadingMetrics] = useState<boolean>(true);

  const fetchMetrics = useCallback(async () => {
    if (!isAuthenticated) return;
    setLoadingMetrics(true);
    try {
      if (canAccessTenants) {
        const report = await tenantService.getPlatformReport(false);
        setPlatformReport(report);
      } else {
        const tasks: Promise<void>[] = [];
        if (canViewReports) {
          tasks.push(
            reportService.getRbacReport(false).then((rep) => {
              setRbacReport(rep);
              setTotalUsersCount(rep.totalUsers);
            }),
          );
        }
        if (canAccessUsers) {
          tasks.push(
            userService.getUsers({ page: 0, size: 5 }).then((res) => {
              setTotalUsersCount((prev) => prev || res.totalElements);
              setRecentUsers(res.contents ?? []);
            }),
          );
        }
        if (canAccessRoles) {
          tasks.push(
            roleService
              .listRoles()
              .then((roles) => setRolesCount(roles.length)),
          );
        }
        await Promise.allSettled(tasks);
      }
    } finally {
      setLoadingMetrics(false);
    }
  }, [
    isAuthenticated,
    canAccessTenants,
    canViewReports,
    canAccessUsers,
    canAccessRoles,
  ]);

  useEffect(() => {
    fetchMetrics();
  }, [fetchMetrics]);

  const handleRefresh = async () => {
    await Promise.all([refreshTenants(), fetchMetrics()]);
  };

  const activeCount =
    platformReport?.activeTenants ??
    tenants.filter((t) => t.status === "ACTIVE").length;
  const pendingCount =
    platformReport?.pendingTenants ??
    tenants.filter((t) => t.status === "PENDING").length;
  const approvedCount =
    platformReport?.approvedTenants ??
    tenants.filter((t) => t.status === "APPROVED").length;
  const suspendedCount =
    platformReport?.suspendedTenants ??
    tenants.filter((t) => t.status === "SUSPENDED").length;
  const inactiveCount =
    platformReport?.inactiveTenants ??
    tenants.filter((t) => t.status === "INACTIVE").length;
  const totalTenantsCount = platformReport?.totalTenants ?? tenants.length;

  const tenantStatusChartData = [
    { name: "Active", value: activeCount, color: "#10b981" },
    { name: "Pending", value: pendingCount, color: "#f59e0b" },
    { name: "Approved", value: approvedCount, color: "#3b82f6" },
    { name: "Suspended", value: suspendedCount, color: "#ef4444" },
    { name: "Inactive", value: inactiveCount, color: "#71717a" },
  ].filter((item) => item.value > 0);

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-border pb-5">
        <div>
          <h1 className="text-xl font-bold tracking-tight text-foreground">
            System Overview & Operations
          </h1>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button
            variant="outline"
            size="sm"
            onClick={handleRefresh}
            disabled={isLoadingTenants || loadingMetrics}
            className="gap-1.5 text-xs"
          >
            <RefreshCw
              className={`size-3.5 ${isLoadingTenants || loadingMetrics ? "animate-spin" : ""}`}
            />
            Refresh Telemetry
          </Button>
          {canViewReports && (
            <Button
              variant="outline"
              size="sm"
              onClick={() => onNavigate("/reports")}
              className="gap-1.5 text-xs"
            >
              <BarChart3 className="size-3.5" />
              Open Reports
            </Button>
          )}
          {canCreateUsers && (
            <Button
              variant="outline"
              size="sm"
              onClick={onOpenAddUser}
              className="gap-1.5 text-xs"
            >
              <Users className="size-3.5" />
              Add User
            </Button>
          )}
          {canAccessTenants && (
            <Button
              size="sm"
              onClick={onOpenRegisterTenant}
              className="gap-1.5 text-xs"
            >
              <Plus className="size-3.5" />
              Register Tenant
            </Button>
          )}
        </div>
      </div>

      {/* KPI GRID */}
      {canAccessTenants ? (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          <Card className="hover:border-border/80 transition-all">
            <CardContent className="p-5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-medium text-muted-foreground">
                  Total Registered Tenants
                </span>
                <div className="flex size-8 items-center justify-center rounded-lg bg-primary/10 text-primary">
                  <Building2 className="size-4" />
                </div>
              </div>
              <div className="mt-3 flex items-baseline justify-between">
                <span className="text-2xl font-bold text-foreground">
                  {totalTenantsCount}
                </span>
                <Badge variant="success" className="text-[9px]">
                  {activeCount} Active
                </Badge>
              </div>
              <p className="mt-1 text-[11px] text-muted-foreground">
                {pendingCount} pending review
              </p>
            </CardContent>
          </Card>

          <Card className="hover:border-border/80 transition-all">
            <CardContent className="p-5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-medium text-muted-foreground">
                  Pending Approvals
                </span>
                <div className="flex size-8 items-center justify-center rounded-lg bg-amber-500/10 text-amber-500">
                  <Clock className="size-4" />
                </div>
              </div>
              <div className="mt-3 flex items-baseline justify-between">
                <span className="text-2xl font-bold text-foreground">
                  {pendingCount}
                </span>
                <Badge
                  variant={pendingCount > 0 ? "warning" : "secondary"}
                  className="text-[9px]"
                >
                  {pendingCount > 0 ? "Action Needed" : "Queue Clear"}
                </Badge>
              </div>
              <p className="mt-1 text-[11px] text-muted-foreground">
                Tenants awaiting platform admin approval
              </p>
            </CardContent>
          </Card>

          <Card className="hover:border-border/80 transition-all">
            <CardContent className="p-5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-medium text-muted-foreground">
                  Approved / Provisioned
                </span>
                <div className="flex size-8 items-center justify-center rounded-lg bg-blue-500/10 text-blue-500">
                  <ShieldCheck className="size-4" />
                </div>
              </div>
              <div className="mt-3 flex items-baseline justify-between">
                <span className="text-2xl font-bold text-foreground">
                  {approvedCount}
                </span>
                <Badge variant="info" className="text-[9px]">
                  Ready to Activate
                </Badge>
              </div>
              <p className="mt-1 text-[11px] text-muted-foreground">
                Schemas migrated; awaiting manual activation
              </p>
            </CardContent>
          </Card>

          <Card className="hover:border-border/80 transition-all">
            <CardContent className="p-5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-medium text-muted-foreground">
                  Suspended / Inactive
                </span>
                <div className="flex size-8 items-center justify-center rounded-lg bg-red-500/10 text-red-500">
                  <Shield className="size-4" />
                </div>
              </div>
              <div className="mt-3 flex items-baseline justify-between">
                <span className="text-2xl font-bold text-foreground">
                  {suspendedCount + inactiveCount}
                </span>
                <Badge variant="secondary" className="text-[9px]">
                  Governance
                </Badge>
              </div>
              <p className="mt-1 text-[11px] text-muted-foreground">
                {suspendedCount} suspended • {inactiveCount} inactive
              </p>
            </CardContent>
          </Card>
        </div>
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <Card className="hover:border-border/80 transition-all">
            <CardContent className="p-5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-medium text-muted-foreground">
                  Organization Users
                </span>
                <div className="flex size-8 items-center justify-center rounded-lg bg-emerald-500/10 text-emerald-500">
                  <Users className="size-4" />
                </div>
              </div>
              <div className="mt-3 flex items-baseline justify-between">
                <span className="text-2xl font-bold text-foreground">
                  {totalUsersCount}
                </span>
                <Badge variant="success" className="text-[9px]">
                  {rbacReport
                    ? `${rbacReport.activeUsers} Active`
                    : "Directory Active"}
                </Badge>
              </div>
              <p className="mt-1 text-[11px] text-muted-foreground">
                {rbacReport
                  ? `${rbacReport.disabledUsers} disabled • ${rbacReport.softDeletedUsers} deleted`
                  : "User accounts in isolated schema"}
              </p>
            </CardContent>
          </Card>

          <Card className="hover:border-border/80 transition-all">
            <CardContent className="p-5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-medium text-muted-foreground">
                  Defined Tenant Roles
                </span>
                <div className="flex size-8 items-center justify-center rounded-lg bg-purple-500/10 text-purple-500">
                  <Shield className="size-4" />
                </div>
              </div>
              <div className="mt-3 flex items-baseline justify-between">
                <span className="text-2xl font-bold text-foreground">
                  {rolesCount || rbacReport?.roleBreakdown.length || 4}
                </span>
                <Badge variant="secondary" className="text-[9px]">
                  RBAC Active
                </Badge>
              </div>
              <p className="mt-1 text-[11px] text-muted-foreground">
                Schema-scoped role definitions
              </p>
            </CardContent>
          </Card>

          <Card className="hover:border-border/80 transition-all">
            <CardContent className="p-5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-medium text-muted-foreground">
                  RBAC Analytics
                </span>
                <div className="flex size-8 items-center justify-center rounded-lg bg-primary/10 text-primary">
                  <BarChart3 className="size-4" />
                </div>
              </div>
              <div className="mt-3 flex items-baseline justify-between">
                <span className="text-2xl font-bold text-foreground">
                  {rbacReport
                    ? "Ready"
                    : canViewReports
                      ? "Available"
                      : "Restricted"}
                </span>
                <Badge variant="outline" className="text-[9px]">
                  CSV / JSON / PDF
                </Badge>
              </div>
              <p className="mt-1 text-[11px] text-muted-foreground">
                Permission audit
              </p>
            </CardContent>
          </Card>
        </div>
      )}

      {/* MAIN CONTENT */}
      {canAccessTenants ? (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <Card className="lg:col-span-2">
            <CardHeader className="flex flex-row items-center justify-between pb-3">
              <div>
                <CardTitle className="text-sm font-semibold">
                  Registered Tenants Directory
                </CardTitle>
                <CardDescription className="text-xs">
                  Latest organization partitions from platform registry
                </CardDescription>
              </div>
              <Button
                variant="ghost"
                size="xs"
                onClick={() => onNavigate("/tenants")}
                className="gap-1 text-xs text-primary"
              >
                Manage Tenants <ArrowUpRight className="size-3" />
              </Button>
            </CardHeader>
            <CardContent className="p-0">
              {tenants.length === 0 ? (
                <div className="p-8 text-center text-xs text-muted-foreground">
                  {isLoadingTenants
                    ? "Loading tenants..."
                    : "No tenants registered yet."}
                </div>
              ) : (
                <div className="divide-y divide-border">
                  {tenants.slice(0, 5).map((t: TenantResponse) => (
                    <div
                      key={t.tenantId}
                      className="flex items-center justify-between p-4 hover:bg-muted/20 transition-colors"
                    >
                      <div className="flex items-center gap-3">
                        <div className="flex size-9 items-center justify-center rounded-lg bg-primary/10 font-bold text-primary text-xs">
                          {t.companyName
                            ? t.companyName.charAt(0).toUpperCase()
                            : "T"}
                        </div>
                        <div>
                          <div className="font-semibold text-xs text-foreground">
                            {t.companyName}
                          </div>
                          <div className="text-[10px] text-muted-foreground">
                            Code: {t.companyCode} • Schema: {t.schemaName} •
                            Admin: {t.adminUsername}
                          </div>
                        </div>
                      </div>
                      <div className="flex items-center gap-3">
                        <span className="text-[10px] text-muted-foreground hidden sm:inline">
                          {t.createdAt
                            ? new Date(t.createdAt).toLocaleDateString()
                            : "N/A"}
                        </span>
                        <Badge status={t.status} />
                      </div>
                    </div>
                  ))}
                </div>
              )}

              {liveEvents.length > 0 && (
                <div className="border-t border-border bg-muted/20 p-3 space-y-1.5">
                  <div className="text-[10px] font-semibold uppercase tracking-wider text-muted-foreground flex items-center gap-1.5">
                    <Radio className="size-3 text-emerald-500 animate-pulse" />
                    Live Provisioning Stream
                  </div>
                  {liveEvents.slice(0, 3).map((ev, idx) => (
                    <div
                      key={`${ev.tenantId}-${idx}`}
                      className="flex items-center justify-between text-[11px]"
                    >
                      <span className="text-foreground truncate">
                        {ev.message}
                      </span>
                      <Badge
                        status={ev.stage}
                        className="text-[9px] px-1.5 py-0 ml-2 shrink-0"
                      />
                    </div>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>

          <Card>
            <CardHeader className="pb-3">
              <CardTitle className="text-sm font-semibold">
                Tenant Status Distribution
              </CardTitle>
              <CardDescription className="text-xs">
                Aggregation across all non-deleted tenants
              </CardDescription>
            </CardHeader>
            <CardContent className="flex flex-col items-center justify-center pt-2">
              {tenantStatusChartData.length === 0 ? (
                <div className="p-8 text-center text-xs text-muted-foreground">
                  No tenant status data available.
                </div>
              ) : (
                <>
                  <div className="h-44 w-full">
                    <ResponsiveContainer width="100%" height="100%">
                      <PieChart>
                        <Pie
                          data={tenantStatusChartData}
                          cx="50%"
                          cy="50%"
                          innerRadius={45}
                          outerRadius={70}
                          paddingAngle={4}
                          dataKey="value"
                        >
                          {tenantStatusChartData.map((entry, index) => (
                            <Cell key={`cell-${index}`} fill={entry.color} />
                          ))}
                        </Pie>
                        <RechartsTooltip />
                      </PieChart>
                    </ResponsiveContainer>
                  </div>
                  <div className="w-full space-y-2 pt-2 border-t border-border">
                    {tenantStatusChartData.map((item) => (
                      <div
                        key={item.name}
                        className="flex items-center justify-between text-xs"
                      >
                        <div className="flex items-center gap-2">
                          <span
                            className="size-2.5 rounded-full"
                            style={{ backgroundColor: item.color }}
                          />
                          <span className="text-muted-foreground">
                            {item.name}
                          </span>
                        </div>
                        <span className="font-bold text-foreground">
                          {item.value}
                        </span>
                      </div>
                    ))}
                  </div>
                </>
              )}
            </CardContent>
          </Card>
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <Card className="lg:col-span-2">
            <CardHeader className="flex flex-row items-center justify-between pb-3">
              <div>
                <CardTitle className="text-sm font-semibold">
                  Organization User Directory
                </CardTitle>
                <CardDescription className="text-xs">
                  Active accounts within{" "}
                  {activeTenant?.companyName || user?.schemaName}
                </CardDescription>
              </div>
              {canAccessUsers && (
                <Button
                  variant="ghost"
                  size="xs"
                  onClick={() => onNavigate("/users")}
                  className="gap-1 text-xs text-primary"
                >
                  Manage Users <ArrowUpRight className="size-3" />
                </Button>
              )}
            </CardHeader>
            <CardContent className="p-0">
              {recentUsers.length === 0 ? (
                <div className="p-8 text-center text-xs text-muted-foreground">
                  {canAccessUsers
                    ? "No users found in organization directory."
                    : "User directory view requires USER_READ permission."}
                </div>
              ) : (
                <div className="divide-y divide-border">
                  {recentUsers.map((u) => (
                    <div
                      key={u.id}
                      className="flex items-center justify-between p-4 hover:bg-muted/20 transition-colors"
                    >
                      <div className="flex items-center gap-3">
                        <div className="flex size-9 items-center justify-center rounded-full bg-primary/10 text-primary font-bold text-xs">
                          {u.username.charAt(0).toUpperCase()}
                        </div>
                        <div>
                          <div className="font-semibold text-xs text-foreground">
                            @{u.username}
                          </div>
                          <div className="text-[10px] text-muted-foreground">
                            {u.email}
                          </div>
                        </div>
                      </div>
                      <div className="flex flex-wrap items-center gap-1.5">
                        {u.roles.map((r) => (
                          <Badge
                            key={r}
                            variant="outline"
                            className="text-[9px] px-1.5 py-0"
                          >
                            <ShieldCheck className="size-2.5 mr-1 text-primary inline" />
                            {formatRoleLabel(r)}
                          </Badge>
                        ))}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>

          <Card>
            <CardHeader className="pb-3">
              <CardTitle className="text-sm font-semibold">
                Workspace Context Summary
              </CardTitle>
            </CardHeader>
            <CardContent className="space-y-3 text-xs">
              <div className="flex justify-between p-2.5 rounded-lg border border-border bg-muted/20">
                <span className="text-muted-foreground">Company Name</span>
                <span className="font-semibold truncate max-w-[150px]">
                  {activeTenant?.companyName || "N/A"}
                </span>
              </div>
              <div className="flex justify-between p-2.5 rounded-lg border border-border bg-muted/20">
                <span className="text-muted-foreground">Company Code</span>
                <span className="font-semibold">
                  {activeTenant?.companyCode || "N/A"}
                </span>
              </div>
              <div className="flex justify-between p-2.5 rounded-lg border border-border bg-muted/20">
                <span className="text-muted-foreground">Schema</span>
                <span className="font-semibold">
                  {activeTenant?.schemaName || user?.schemaName}
                </span>
              </div>
              <div className="flex justify-between p-2.5 rounded-lg border border-border bg-muted/20">
                <span className="text-muted-foreground">Tenant Status</span>
                <Badge
                  status={activeTenant?.status || "ACTIVE"}
                  className="text-[9px] px-1.5 py-0"
                />
              </div>
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  );
};
