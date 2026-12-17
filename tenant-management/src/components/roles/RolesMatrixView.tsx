import React, { useCallback, useEffect, useState } from "react";
import {
  Shield,
  RefreshCw,
  Save,
  Lock,
  ShieldAlert,
  Check,
} from "lucide-react";
import {
  Card,
  CardHeader,
  CardTitle,
  CardDescription,
  CardContent,
} from "@/components/ui/Card";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/Badge";
import { roleService } from "@/services/roleService";
import { useAuth } from "@/context/AuthContext";
import { formatPermissionLabel, formatRoleLabel } from "@/utils/rbac";
import type { PermissionName, RoleName } from "@/types/auth";
import type { PermissionResponse, RoleResponse } from "@/types/identity";

export const RolesMatrixView: React.FC = () => {
  const { canAccessRoles, canManageRoles } = useAuth();
  const [roles, setRoles] = useState<RoleResponse[]>([]);
  const [permissions, setPermissions] = useState<PermissionResponse[]>([]);
  const [draft, setDraft] = useState<Record<RoleName, Set<PermissionName>>>(
    {} as Record<RoleName, Set<PermissionName>>,
  );
  const [loading, setLoading] = useState(true);
  const [savingRole, setSavingRole] = useState<RoleName | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const loadMatrix = useCallback(async () => {
    if (!canAccessRoles) return;
    setLoading(true);
    setError(null);
    try {
      const [rolesList, permsList] = await Promise.all([
        roleService.listRoles(),
        roleService.listPermissions(),
      ]);
      setRoles(rolesList);
      setPermissions(permsList);
      const nextDraft = {} as Record<RoleName, Set<PermissionName>>;
      rolesList.forEach((r) => {
        nextDraft[r.name] = new Set(r.permissions);
      });
      setDraft(nextDraft);
    } catch (err: unknown) {
      setError(
        err instanceof Error ? err.message : "Failed to load RBAC matrix",
      );
    } finally {
      setLoading(false);
    }
  }, [canAccessRoles]);

  useEffect(() => {
    loadMatrix();
  }, [loadMatrix]);

  if (!canAccessRoles) {
    return (
      <Card className="p-8 text-center space-y-3">
        <div className="inline-flex size-12 items-center justify-center rounded-2xl bg-amber-500/10 text-amber-500 mx-auto">
          <Lock className="size-6" />
        </div>
        <h2 className="text-base font-bold text-foreground">
          Access Restricted
        </h2>
        <p className="text-xs text-muted-foreground">
          Requires <code className="font-mono">PERM_ROLE_READ</code>.
        </p>
      </Card>
    );
  }

  const togglePermission = (roleName: RoleName, permName: PermissionName) => {
    if (!canManageRoles) return;
    if (roleName === "TENANT_ADMIN" && permName === "ROLE_MANAGE") return;

    setDraft((prev) => {
      const updated = new Set(prev[roleName] || []);
      if (updated.has(permName)) updated.delete(permName);
      else updated.add(permName);
      return { ...prev, [roleName]: updated };
    });
    setNotice(null);
  };

  const saveRole = async (roleName: RoleName) => {
    setSavingRole(roleName);
    setError(null);
    setNotice(null);
    try {
      const updatedPerms = Array.from(draft[roleName] || []);
      await roleService.assignPermissions(roleName, {
        permissions: updatedPerms,
      });
      setNotice(`Updated permissions for ${formatRoleLabel(roleName)}.`);
      await loadMatrix();
    } catch (err: unknown) {
      setError(
        err instanceof Error
          ? err.message
          : "Failed to update role permissions",
      );
    } finally {
      setSavingRole(null);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between border-b border-border pb-4 gap-4">
        <div>
          <h1 className="text-xl font-bold tracking-tight text-foreground flex items-center gap-2">
            <Shield className="size-5 text-primary" />
            Roles & Permissions Matrix
          </h1>
          <p className="text-xs text-muted-foreground mt-0.5">
            Permissions are bound exclusively to constant tenant roles inside
            your schema
          </p>
        </div>

        <Button
          variant="outline"
          size="sm"
          onClick={loadMatrix}
          disabled={loading}
          className="gap-1.5"
        >
          <RefreshCw className={`size-3.5 ${loading ? "animate-spin" : ""}`} />
          Refresh
        </Button>
      </div>

      {error && (
        <div className="p-3 rounded-lg border border-red-500/20 bg-red-500/10 text-red-600 dark:text-red-400 text-xs flex items-center gap-2">
          <ShieldAlert className="size-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}
      {notice && (
        <div className="p-3 rounded-lg border border-emerald-500/20 bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 text-xs font-medium">
          {notice}
        </div>
      )}

      <Card>
        <CardHeader className="pb-3 border-b border-border">
          <CardTitle className="text-sm font-semibold">
            Tenant Permission Grid
          </CardTitle>
          <CardDescription className="text-xs">
            {canManageRoles
              ? "Toggle permissions per role and save changes."
              : "Read-only view."}
          </CardDescription>
        </CardHeader>
        <CardContent className="p-0 overflow-x-auto">
          <table className="w-full text-left text-xs border-collapse">
            <thead>
              <tr className="border-b border-border bg-muted/30 text-muted-foreground font-semibold uppercase tracking-wider text-[10px]">
                <th className="py-3 px-4">Permission</th>
                {roles.map((role) => (
                  <th key={role.id} className="py-3 px-4 text-center">
                    <div className="flex flex-col items-center gap-1">
                      <span className="text-foreground">
                        {formatRoleLabel(role.name)}
                      </span>
                      {canManageRoles && (
                        <Button
                          size="xs"
                          variant="outline"
                          disabled={savingRole === role.name}
                          onClick={() => saveRole(role.name)}
                          className="h-6 px-2 text-[10px] gap-1"
                        >
                          <Save className="size-2.5" />
                          {savingRole === role.name ? "Saving..." : "Save"}
                        </Button>
                      )}
                    </div>
                  </th>
                ))}
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {permissions.map((perm) => (
                <tr
                  key={perm.id}
                  className="hover:bg-muted/20 transition-colors"
                >
                  <td className="py-3 px-4">
                    <div className="font-semibold text-foreground">
                      {formatPermissionLabel(perm.name)}
                    </div>
                    <div className="text-[10px] text-muted-foreground">
                      {perm.description}
                    </div>
                  </td>
                  {roles.map((role) => {
                    const checked = draft[role.name]?.has(perm.name) ?? false;
                    const locked =
                      role.name === "TENANT_ADMIN" &&
                      perm.name === "ROLE_MANAGE";
                    return (
                      <td
                        key={`${role.id}-${perm.id}`}
                        className="py-3 px-4 text-center"
                      >
                        <button
                          type="button"
                          disabled={!canManageRoles || locked}
                          onClick={() => togglePermission(role.name, perm.name)}
                          title={
                            locked
                              ? "TENANT_ADMIN must retain ROLE_MANAGE"
                              : undefined
                          }
                          className={`inline-flex size-6 items-center justify-center rounded-md border transition-colors ${
                            checked
                              ? "bg-primary text-primary-foreground border-primary"
                              : "bg-background text-transparent border-border hover:border-primary/50"
                          } ${!canManageRoles || locked ? "opacity-70 cursor-not-allowed" : ""}`}
                        >
                          <Check className="size-3.5" />
                        </button>
                      </td>
                    );
                  })}
                </tr>
              ))}
            </tbody>
          </table>
        </CardContent>
      </Card>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        {roles.map((r) => (
          <Card key={r.id} className="p-4 space-y-2">
            <div className="flex items-center justify-between">
              <span className="font-bold text-xs text-foreground">
                {formatRoleLabel(r.name)}
              </span>
              <Badge variant="secondary" className="text-[10px]">
                {r.permissions.length} perms
              </Badge>
            </div>
            <p className="text-[11px] text-muted-foreground">{r.description}</p>
          </Card>
        ))}
      </div>
    </div>
  );
};
