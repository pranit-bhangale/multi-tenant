import React, { useCallback, useEffect, useState } from 'react';
import {
  Search,
  Plus,
  ShieldCheck,
  RefreshCw,
  Trash2,
  ChevronLeft,
  ChevronRight,
  ShieldAlert,
  Lock,
  UserCog,
  Power,
  AlertTriangle,
} from 'lucide-react';
import { Card, CardHeader, CardTitle, CardContent } from '@/components/ui/Card';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/Badge';
import { Input } from '@/components/ui/Input';
import { Modal } from '@/components/ui/Modal';
import { userService } from '@/services/userService';
import { TENANT_ROLE_NAMES, formatRoleLabel } from '@/utils/rbac';
import { useAuth } from '@/context/AuthContext';
import type { RoleName } from '@/types/auth';
import type { UserResponse } from '@/types/identity';
import type { PageResponse } from '@/types/api';

interface UserManagementViewProps {
  refreshSignal: number;
  onOpenAddUserModal: () => void;
}

export const UserManagementView: React.FC<UserManagementViewProps> = ({
  refreshSignal,
  onOpenAddUserModal,
}) => {
  const {
    user: currentUser,
    hasRole,
    isAuthenticated,
    canAccessUsers,
    canCreateUsers,
    canUpdateUsers,
    canDeleteUsers,
    canHardDeleteUsers,
  } = useAuth();

  const [data, setData] = useState<PageResponse<UserResponse> | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);
  const [keyword, setKeyword] = useState('');
  const [includeDeleted, setIncludeDeleted] = useState(false);
  const [page, setPage] = useState(0);
  const [size] = useState(10);

  const [roleTarget, setRoleTarget] = useState<UserResponse | null>(null);
  const [editingRoles, setEditingRoles] = useState<RoleName[]>([]);
  const [savingRoles, setSavingRoles] = useState(false);

  const isTenantAdmin = hasRole('TENANT_ADMIN');
  const assignableRoles = TENANT_ROLE_NAMES.filter((r) => isTenantAdmin || r !== 'TENANT_ADMIN');

  const fetchUsers = useCallback(async () => {
    if (!isAuthenticated || !canAccessUsers) return;
    setLoading(true);
    setError(null);
    try {
      const res = await userService.getUsers({
        page,
        size,
        includeDeleted,
        keyword: keyword.trim() || undefined,
      });
      setData(res);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to fetch users');
    } finally {
      setLoading(false);
    }
  }, [isAuthenticated, canAccessUsers, page, size, includeDeleted, keyword]);

  useEffect(() => {
    fetchUsers();
  }, [fetchUsers, refreshSignal]);

  if (!canAccessUsers) {
    return (
      <div className="space-y-6">
        <div className="border-b border-border pb-4">
          <h1 className="text-xl font-bold tracking-tight text-foreground">User Directory & Access Control</h1>
          <p className="text-xs text-muted-foreground mt-0.5">Tenant-Scoped User Management</p>
        </div>
        <Card className="p-8 text-center space-y-3">
          <div className="inline-flex size-12 items-center justify-center rounded-2xl bg-amber-500/10 text-amber-500 mx-auto">
            <Lock className="size-6" />
          </div>
          <h2 className="text-base font-bold text-foreground">Access Restricted</h2>
          <p className="text-xs text-muted-foreground">
            Requires <code className="font-mono">PERM_USER_READ</code> inside an active tenant workspace.
          </p>
        </Card>
      </div>
    );
  }

  const handleToggleEnabled = async (u: UserResponse) => {
    try {
      await userService.updateStatus(u.id, !u.enabled);
      await fetchUsers();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Status update failed');
    }
  };

  const handleSoftDelete = async (u: UserResponse) => {
    if (!window.confirm(`Soft-delete user @${u.username}? Their active sessions will be revoked immediately.`)) {
      return;
    }
    try {
      await userService.softDelete(u.id);
      await fetchUsers();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Soft delete failed');
    }
  };

  const handleHardDelete = async (u: UserResponse) => {
    if (!window.confirm(`PERMANENTLY delete @${u.username} from the tenant schema? This cannot be undone.`)) {
      return;
    }
    try {
      await userService.hardDelete(u.id);
      await fetchUsers();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Hard delete failed');
    }
  };

  const openRoleEditor = (u: UserResponse) => {
    setRoleTarget(u);
    setEditingRoles([...u.roles]);
  };

  const handleSaveRoles = async () => {
    if (!roleTarget || editingRoles.length === 0) return;
    setSavingRoles(true);
    try {
      await userService.assignRoles(roleTarget.id, { roles: editingRoles });
      setRoleTarget(null);
      await fetchUsers();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Role update failed');
    } finally {
      setSavingRoles(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between border-b border-border pb-4 gap-4">
        <div>
          <h1 className="text-xl font-bold tracking-tight text-foreground">
            User Directory & Access Control
          </h1>
          <p className="text-xs text-muted-foreground mt-0.5">
            Manage tenant users, role assignments, account activation, and deletions
          </p>
        </div>

        <div className="flex items-center gap-2">
          <Button variant="outline" size="sm" onClick={fetchUsers} disabled={loading} className="gap-1.5">
            <RefreshCw className={`size-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </Button>
          {canCreateUsers && (
            <Button size="sm" onClick={onOpenAddUserModal} className="gap-1.5">
              <Plus className="size-3.5" />
              Add User Account
            </Button>
          )}
        </div>
      </div>

      <Card>
        <CardContent className="p-4 flex flex-col sm:flex-row items-center justify-between gap-3">
          <div className="relative w-full max-w-sm">
            <Input
              placeholder="Search by username or email..."
              value={keyword}
              onChange={(e) => {
                setKeyword(e.target.value);
                setPage(0);
              }}
              icon={<Search className="size-3.5" />}
            />
          </div>

          <label className="flex items-center gap-2 text-xs text-muted-foreground cursor-pointer select-none">
            <input
              type="checkbox"
              checked={includeDeleted}
              onChange={(e) => {
                setIncludeDeleted(e.target.checked);
                setPage(0);
              }}
              className="rounded border-border accent-primary"
            />
            <span>Include soft-deleted users</span>
          </label>
        </CardContent>
      </Card>

      <Card>
        <CardHeader className="pb-3 border-b border-border">
          <div className="flex items-center justify-between">
            <CardTitle className="text-sm font-semibold">User Accounts</CardTitle>
            <span className="text-xs text-muted-foreground font-medium">
              Total: {data?.totalElements ?? 0} users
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
                <th className="py-3 px-4">User</th>
                <th className="py-3 px-4">Email</th>
                <th className="py-3 px-4">Roles</th>
                <th className="py-3 px-4">Status</th>
                <th className="py-3 px-4 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {!data?.contents || data.contents.length === 0 ? (
                <tr>
                  <td colSpan={5} className="py-8 text-center text-muted-foreground">
                    {loading ? 'Loading users...' : 'No users found matching query.'}
                  </td>
                </tr>
              ) : (
                data.contents.map((u) => {
                  const isSelf = currentUser?.userId === u.id;
                  return (
                    <tr key={u.id} className="hover:bg-muted/20 transition-colors">
                      <td className="py-3 px-4 font-semibold text-foreground">
                        <div className="flex items-center gap-2">
                          <div className="flex size-7 items-center justify-center rounded-full bg-primary/10 text-primary font-bold text-xs">
                            {u.username.charAt(0).toUpperCase()}
                          </div>
                          <div>
                            <div className="flex items-center gap-1.5">
                              <span>@{u.username}</span>
                              {isSelf && <Badge variant="secondary" className="text-[9px] px-1 py-0">You</Badge>}
                            </div>
                            <div className="text-[10px] text-muted-foreground font-normal">
                              {u.effectivePermissions.length} permissions
                            </div>
                          </div>
                        </div>
                      </td>
                      <td className="py-3 px-4 text-muted-foreground">{u.email}</td>
                      <td className="py-3 px-4">
                        <div className="flex flex-wrap gap-1">
                          {u.roles.map((r) => (
                            <Badge key={r} variant="outline" className="text-[9px] font-medium px-1.5 py-0">
                              <ShieldCheck className="size-2.5 mr-1 text-primary inline" />
                              {formatRoleLabel(r)}
                            </Badge>
                          ))}
                        </div>
                      </td>
                      <td className="py-3 px-4">
                        {u.deleted ? (
                          <Badge variant="destructive">Deleted</Badge>
                        ) : u.enabled ? (
                          <Badge variant="success">Active</Badge>
                        ) : (
                          <Badge variant="warning">Disabled</Badge>
                        )}
                      </td>
                      <td className="py-3 px-4 text-right">
                        <div className="flex items-center justify-end gap-1">
                          {canUpdateUsers && !u.deleted && (
                            <>
                              <Button
                                variant="ghost"
                                size="icon-xs"
                                onClick={() => openRoleEditor(u)}
                                title="Assign Roles"
                                className="text-muted-foreground hover:text-primary"
                              >
                                <UserCog className="size-3.5" />
                              </Button>
                              {!isSelf && (
                                <Button
                                  variant="ghost"
                                  size="icon-xs"
                                  onClick={() => handleToggleEnabled(u)}
                                  title={u.enabled ? 'Disable User' : 'Enable User'}
                                  className="text-muted-foreground hover:text-amber-500"
                                >
                                  <Power className="size-3.5" />
                                </Button>
                              )}
                            </>
                          )}
                          {canDeleteUsers && !u.deleted && !isSelf && (
                            <Button
                              variant="ghost"
                              size="icon-xs"
                              onClick={() => handleSoftDelete(u)}
                              title="Soft Delete User"
                              className="text-muted-foreground hover:text-destructive"
                            >
                              <Trash2 className="size-3.5" />
                            </Button>
                          )}
                          {canHardDeleteUsers && !isSelf && (
                            <Button
                              variant="ghost"
                              size="icon-xs"
                              onClick={() => handleHardDelete(u)}
                              title="Hard Delete Permanently"
                              className="text-muted-foreground hover:text-red-600"
                            >
                              <AlertTriangle className="size-3.5" />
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
        isOpen={!!roleTarget}
        onClose={() => setRoleTarget(null)}
        title={`Assign Roles — @${roleTarget?.username ?? ''}`}
        description="Updating roles immediately revokes active session so new authorities take effect on re-login"
        maxWidth="sm"
      >
        <div className="space-y-4">
          <div className="grid grid-cols-1 gap-2">
            {assignableRoles.map((role) => {
              const checked = editingRoles.includes(role);
              return (
                <button
                  key={role}
                  type="button"
                  onClick={() =>
                    setEditingRoles((prev) =>
                      prev.includes(role)
                        ? prev.length > 1
                          ? prev.filter((r) => r !== role)
                          : prev
                        : [...prev, role]
                    )
                  }
                  className={`flex items-center justify-between rounded-lg border px-3 py-2 text-xs font-medium transition-colors ${
                    checked
                      ? 'border-primary bg-primary/10 text-primary'
                      : 'border-border bg-muted/20 text-muted-foreground hover:bg-accent'
                  }`}
                >
                  <span>{formatRoleLabel(role)}</span>
                  <span className={`size-2 rounded-full ${checked ? 'bg-primary' : 'bg-muted-foreground/30'}`} />
                </button>
              );
            })}
          </div>
          <div className="flex justify-end gap-2">
            <Button variant="outline" size="sm" onClick={() => setRoleTarget(null)}>
              Cancel
            </Button>
            <Button size="sm" disabled={savingRoles} onClick={handleSaveRoles}>
              {savingRoles ? 'Saving...' : 'Save Roles'}
            </Button>
          </div>
        </div>
      </Modal>
    </div>
  );
};
