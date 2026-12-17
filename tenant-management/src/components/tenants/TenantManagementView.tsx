import React, { useCallback, useEffect, useState } from "react";
import {
  Search,
  Plus,
  CheckCircle2,
  AlertOctagon,
  PauseCircle,
  PlayCircle,
  RefreshCw,
  SlidersHorizontal,
  ChevronLeft,
  ChevronRight,
  ShieldAlert,
  Lock,
  ExternalLink,
  Radio,
} from "lucide-react";
import { Card, CardHeader, CardTitle, CardContent } from "@/components/ui/Card";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/Badge";
import { Input } from "@/components/ui/Input";
import { Modal } from "@/components/ui/Modal";
import { tenantService } from "@/services/tenantService";
import { useTenant } from "@/context/TenantContext";
import { useAuth } from "@/context/AuthContext";
import type { TenantResponse, TenantStatus } from "@/types/tenant";
import type { PageResponse } from "@/types/api";

interface TenantManagementViewProps {
  onOpenRegisterModal: () => void;
}

const STATUS_TABS: Array<"ALL" | TenantStatus> = [
  "ALL",
  "ACTIVE",
  "PENDING",
  "PROVISIONING",
  "APPROVED",
  "SUSPENDED",
  "INACTIVE",
];

export const TenantManagementView: React.FC<TenantManagementViewProps> = ({
  onOpenRegisterModal,
}) => {
  const { isAuthenticated, canAccessTenants } = useAuth();
  const { refreshTenants: refreshGlobalTenants, liveEvents } = useTenant();
  const [data, setData] = useState<PageResponse<TenantResponse> | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  const [keyword, setKeyword] = useState("");
  const [statusFilter, setStatusFilter] = useState<"ALL" | TenantStatus>("ALL");
  const [page, setPage] = useState(0);
  const [size] = useState(10);
  const [actionInProgress, setActionInProgress] = useState<string | null>(null);
  const [selectedTenant, setSelectedTenant] = useState<TenantResponse | null>(
    null,
  );

  const fetchTenants = useCallback(async () => {
    if (!isAuthenticated || !canAccessTenants) return;
    setLoading(true);
    setError(null);
    try {
      const res = await tenantService.getTenants({
        page,
        size,
        keyword: keyword.trim() || undefined,
        status: statusFilter === "ALL" ? "" : statusFilter,
        sortBy: "createdAt",
        sortDirection: "DESC",
      });
      setData(res);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : "Failed to fetch tenants");
    } finally {
      setLoading(false);
    }
  }, [isAuthenticated, canAccessTenants, page, size, keyword, statusFilter]);

  useEffect(() => {
    fetchTenants();
  }, [fetchTenants]);

  // Refresh table automatically when live SSE provisioning events arrive
  useEffect(() => {
    if (liveEvents.length > 0) {
      fetchTenants();
    }
  }, [liveEvents.length, fetchTenants]);

  if (!canAccessTenants) {
    return (
      <div className="space-y-6">
        <div className="border-b border-border pb-4">
          <h1 className="text-xl font-bold tracking-tight text-foreground">
            Multi-Tenant Management
          </h1>
          <p className="text-xs text-muted-foreground mt-0.5">
            Platform Tenant Provisioning
          </p>
        </div>
        <Card className="p-8 text-center space-y-3">
          <div className="inline-flex size-12 items-center justify-center rounded-2xl bg-amber-500/10 text-amber-500 mx-auto">
            <Lock className="size-6" />
          </div>
          <h2 className="text-base font-bold text-foreground">
            Access Restricted
          </h2>
          <p className="text-xs text-muted-foreground max-w-md mx-auto">
            Platform Admin authority (
            <code className="font-mono text-foreground">
              ROLE_PLATFORM_ADMIN
            </code>
            ) is required.
          </p>
        </Card>
      </div>
    );
  }

  const handleAction = async (
    tenantId: string,
    actionType: "approve" | "activate" | "deactivate" | "suspend",
  ) => {
    setActionInProgress(tenantId);
    setError(null);
    try {
      if (actionType === "approve") await tenantService.approveTenant(tenantId);
      else if (actionType === "activate")
        await tenantService.activateTenant(tenantId);
      else if (actionType === "deactivate")
        await tenantService.deactivateTenant(tenantId);
      else if (actionType === "suspend")
        await tenantService.suspendTenant(tenantId);

      await Promise.all([fetchTenants(), refreshGlobalTenants()]);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : "Lifecycle action failed");
    } finally {
      setActionInProgress(null);
    }
  };

  const tenants = data?.contents ?? [];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between border-b border-border pb-4 gap-4">
        <div>
          <h1 className="text-xl font-bold tracking-tight text-foreground">
            Multi-Tenant Management
          </h1>
        </div>

        <div className="flex items-center gap-2">
          <Button
            variant="outline"
            size="sm"
            onClick={fetchTenants}
            disabled={loading}
            className="gap-1.5"
          >
            <RefreshCw
              className={`size-3.5 ${loading ? "animate-spin" : ""}`}
            />
            Refresh
          </Button>
          <Button size="sm" onClick={onOpenRegisterModal} className="gap-1.5">
            <Plus className="size-3.5" />
            Register Tenant
          </Button>
        </div>
      </div>

      {liveEvents.length > 0 && (
        <div className="rounded-xl border border-emerald-500/20 bg-emerald-500/5 px-4 py-2.5 flex items-center justify-between text-xs">
          <div className="flex items-center gap-2 truncate">
            <Radio className="size-3.5 text-emerald-500 animate-pulse shrink-0" />
            <span className="font-medium text-foreground truncate">
              {liveEvents[0].message}
            </span>
          </div>
          <Badge
            status={liveEvents[0].stage}
            className="text-[10px] shrink-0 ml-2"
          />
        </div>
      )}

      <Card>
        <CardContent className="p-4 flex flex-col md:flex-row items-center justify-between gap-3">
          <div className="relative w-full md:w-80">
            <Input
              placeholder="Search by company name, code, or email..."
              value={keyword}
              onChange={(e) => {
                setKeyword(e.target.value);
                setPage(0);
              }}
              icon={<Search className="size-3.5" />}
            />
          </div>

          <div className="flex items-center gap-1.5 w-full md:w-auto overflow-x-auto pb-1 md:pb-0">
            <SlidersHorizontal className="size-3.5 text-muted-foreground shrink-0 mr-1" />
            {STATUS_TABS.map((st) => (
              <button
                key={st}
                onClick={() => {
                  setStatusFilter(st);
                  setPage(0);
                }}
                className={`px-2.5 py-1 rounded-md text-xs font-medium transition-colors whitespace-nowrap ${
                  statusFilter === st
                    ? "bg-primary text-primary-foreground shadow-xs"
                    : "bg-muted/40 text-muted-foreground hover:bg-accent hover:text-foreground"
                }`}
              >
                {st}
              </button>
            ))}
          </div>
        </CardContent>
      </Card>

      <Card>
        <CardHeader className="pb-3 border-b border-border">
          <div className="flex items-center justify-between">
            <CardTitle className="text-sm font-semibold">
              Tenant Directory
            </CardTitle>
            <span className="text-xs text-muted-foreground font-medium">
              Total: {data?.totalElements ?? 0} records
            </span>
          </div>
        </CardHeader>
        <CardContent className="p-0 overflow-x-auto">
          {error && (
            <div className="p-4 m-4 rounded-lg border border-amber-500/20 bg-amber-500/10 text-amber-600 dark:text-amber-400 text-xs flex items-center gap-2">
              <ShieldAlert className="size-4 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          <table className="w-full text-left text-xs border-collapse">
            <thead>
              <tr className="border-b border-border bg-muted/30 text-muted-foreground font-semibold uppercase tracking-wider text-[10px]">
                <th className="py-3 px-4">Company</th>
                <th className="py-3 px-4">Code & Schema</th>
                <th className="py-3 px-4">Admin</th>
                <th className="py-3 px-4">Status</th>
                <th className="py-3 px-4">Created</th>
                <th className="py-3 px-4 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {tenants.length === 0 ? (
                <tr>
                  <td
                    colSpan={6}
                    className="py-8 text-center text-muted-foreground"
                  >
                    {loading
                      ? "Loading tenants..."
                      : "No tenants found matching criteria."}
                  </td>
                </tr>
              ) : (
                tenants.map((tenant) => {
                  const isBusy = actionInProgress === tenant.tenantId;
                  return (
                    <tr
                      key={tenant.tenantId}
                      className="hover:bg-muted/20 transition-colors"
                    >
                      <td className="py-3 px-4 font-semibold text-foreground">
                        <div className="flex items-center gap-2">
                          <div className="flex size-7 items-center justify-center rounded-md bg-primary/10 text-primary font-bold text-xs">
                            {tenant.companyName.charAt(0).toUpperCase()}
                          </div>
                          <div>
                            <div>{tenant.companyName}</div>
                            <div className="text-[10px] text-muted-foreground font-normal">
                              {tenant.email}
                            </div>
                          </div>
                        </div>
                      </td>
                      <td className="py-3 px-4">
                        <div className="font-semibold text-foreground">
                          {tenant.companyCode}
                        </div>
                        <div className="text-[10px] text-muted-foreground font-mono">
                          {tenant.schemaName}
                        </div>
                      </td>
                      <td className="py-3 px-4 text-muted-foreground">
                        <div>{tenant.adminEmail}</div>
                        <div className="text-[10px]">
                          @{tenant.adminUsername}
                        </div>
                      </td>
                      <td className="py-3 px-4">
                        <Badge status={tenant.status} />
                      </td>
                      <td className="py-3 px-4 text-muted-foreground font-medium text-[11px]">
                        {tenant.createdAt
                          ? new Date(tenant.createdAt).toLocaleDateString()
                          : "N/A"}
                      </td>
                      <td className="py-3 px-4 text-right">
                        <div className="flex items-center justify-end gap-1.5">
                          <Button
                            variant="ghost"
                            size="xs"
                            onClick={() => setSelectedTenant(tenant)}
                            className="text-[11px]"
                          >
                            Details
                          </Button>

                          {tenant.status === "PENDING" && (
                            <Button
                              variant="default"
                              size="xs"
                              disabled={isBusy}
                              onClick={() =>
                                handleAction(tenant.tenantId, "approve")
                              }
                              className="gap-1 text-[11px] bg-emerald-600 hover:bg-emerald-700 text-white"
                            >
                              <CheckCircle2 className="size-3" /> Approve
                            </Button>
                          )}

                          {tenant.status === "APPROVED" && (
                            <Button
                              variant="default"
                              size="xs"
                              disabled={isBusy}
                              onClick={() =>
                                handleAction(tenant.tenantId, "activate")
                              }
                              className="gap-1 text-[11px]"
                            >
                              <PlayCircle className="size-3" /> Activate
                            </Button>
                          )}

                          {tenant.status === "ACTIVE" && (
                            <>
                              <Button
                                variant="outline"
                                size="xs"
                                disabled={isBusy}
                                onClick={() =>
                                  handleAction(tenant.tenantId, "suspend")
                                }
                                className="gap-1 text-[11px] text-amber-500 hover:bg-amber-500/10"
                              >
                                <PauseCircle className="size-3" /> Suspend
                              </Button>
                              <Button
                                variant="outline"
                                size="xs"
                                disabled={isBusy}
                                onClick={() =>
                                  handleAction(tenant.tenantId, "deactivate")
                                }
                                className="gap-1 text-[11px] text-red-500 hover:bg-red-500/10"
                              >
                                <AlertOctagon className="size-3" /> Deactivate
                              </Button>
                            </>
                          )}

                          {(tenant.status === "SUSPENDED" ||
                            tenant.status === "INACTIVE") && (
                            <Button
                              variant="outline"
                              size="xs"
                              disabled={isBusy}
                              onClick={() =>
                                handleAction(tenant.tenantId, "activate")
                              }
                              className="gap-1 text-[11px] text-emerald-500 hover:bg-emerald-500/10"
                            >
                              <PlayCircle className="size-3" /> Re-Activate
                            </Button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>

          {data && data.totalPages > 1 && (
            <div className="flex items-center justify-between px-4 py-3 border-t border-border bg-muted/20 text-xs">
              <span className="text-muted-foreground">
                Page {data.page + 1} of {data.totalPages}
              </span>
              <div className="flex items-center gap-1">
                <Button
                  variant="outline"
                  size="icon-xs"
                  disabled={data.first}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                >
                  <ChevronLeft className="size-3" />
                </Button>
                <Button
                  variant="outline"
                  size="icon-xs"
                  disabled={data.last}
                  onClick={() => setPage((p) => p + 1)}
                >
                  <ChevronRight className="size-3" />
                </Button>
              </div>
            </div>
          )}
        </CardContent>
      </Card>

      <Modal
        isOpen={!!selectedTenant}
        onClose={() => setSelectedTenant(null)}
        title={selectedTenant?.companyName}
        description={`Schema: ${selectedTenant?.schemaName ?? ""}`}
        maxWidth="md"
      >
        {selectedTenant && (
          <div className="space-y-3 text-xs">
            <div className="flex justify-between p-2.5 rounded-lg border border-border bg-muted/20">
              <span className="text-muted-foreground">Tenant ID</span>
              <span className="font-mono text-[11px]">
                {selectedTenant.tenantId}
              </span>
            </div>
            <div className="flex justify-between p-2.5 rounded-lg border border-border bg-muted/20">
              <span className="text-muted-foreground">Status</span>
              <Badge status={selectedTenant.status} />
            </div>
            <div className="flex justify-between p-2.5 rounded-lg border border-border bg-muted/20">
              <span className="text-muted-foreground">Login Link</span>
              {selectedTenant.loginLink ? (
                <a
                  href={selectedTenant.loginLink}
                  target="_blank"
                  rel="noreferrer"
                  className="text-primary hover:underline inline-flex items-center gap-1"
                >
                  Open <ExternalLink className="size-3" />
                </a>
              ) : (
                <span className="text-muted-foreground">
                  Available once ACTIVE
                </span>
              )}
            </div>
            <div className="flex justify-between p-2.5 rounded-lg border border-border bg-muted/20">
              <span className="text-muted-foreground">Registration Link</span>
              {selectedTenant.registrationLink ? (
                <a
                  href={selectedTenant.registrationLink}
                  target="_blank"
                  rel="noreferrer"
                  className="text-primary hover:underline inline-flex items-center gap-1"
                >
                  Open <ExternalLink className="size-3" />
                </a>
              ) : (
                <span className="text-muted-foreground">
                  Available once ACTIVE
                </span>
              )}
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
};
