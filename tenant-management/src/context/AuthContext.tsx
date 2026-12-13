import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { authService } from '@/services/authService';
import type { LoginRequest, PermissionName, RoleName, UserDetail } from '@/types/auth';
import { hasPermission as checkPerm, hasRole as checkRole } from '@/utils/rbac';

interface AuthContextType {
  user: UserDetail | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  login: (credentials: LoginRequest) => Promise<void>;
  logout: () => Promise<void>;
  refreshUser: () => Promise<void>;
  hasRole: (role: RoleName) => boolean;
  hasPermission: (permission: PermissionName) => boolean;
  isSuperAdmin: boolean;
  canAccessTenants: boolean;
  canAccessUsers: boolean;
  canCreateUsers: boolean;
  canUpdateUsers: boolean;
  canDeleteUsers: boolean;
  canHardDeleteUsers: boolean;
  canAccessRoles: boolean;
  canManageRoles: boolean;
  canViewReports: boolean;
  canExportReports: boolean;
}

const AUTH_SESSION_KEY = 'tenantcore_logged_in';

const AuthContext = createContext<AuthContextType | undefined>(undefined);

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [user, setUser] = useState<UserDetail | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);

  const fetchCurrentUser = useCallback(async () => {
    try {
      const userData = await authService.getMe();
      setUser(userData);
      if (userData.tenantId) {
        localStorage.setItem('tenantcore_active_tenant_id', userData.tenantId);
      } else {
        localStorage.removeItem('tenantcore_active_tenant_id');
      }
      sessionStorage.setItem(AUTH_SESSION_KEY, 'true');
    } catch (err) {
      setUser(null);
      sessionStorage.removeItem(AUTH_SESSION_KEY);
      localStorage.removeItem('tenantcore_active_tenant_id');
      throw err;
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    const hasSessionFlag = sessionStorage.getItem(AUTH_SESSION_KEY) === 'true';
    if (hasSessionFlag) {
      fetchCurrentUser().catch(() => {
        setIsLoading(false);
      });
    } else {
      setIsLoading(false);
    }
  }, [fetchCurrentUser]);

  // Proactive background refresh every 13 minutes (access token default TTL is 15 minutes)
  useEffect(() => {
    if (!user) return;
    const THIRTEEN_MINUTES_MS = 13 * 60 * 1000;
    const timer = setInterval(async () => {
      try {
        await authService.refreshToken();
      } catch {
        // Handled on next API request if session expired/revoked
      }
    }, THIRTEEN_MINUTES_MS);
    return () => clearInterval(timer);
  }, [user]);

  const login = async (credentials: LoginRequest) => {
    setIsLoading(true);
    try {
      await authService.login(credentials);
      sessionStorage.setItem(AUTH_SESSION_KEY, 'true');
      await fetchCurrentUser();
    } catch (err) {
      sessionStorage.removeItem(AUTH_SESSION_KEY);
      setIsLoading(false);
      throw err;
    }
  };

  const logout = async () => {
    setIsLoading(true);
    try {
      await authService.logout();
    } catch {
      // Clear local state regardless of network response
    } finally {
      sessionStorage.removeItem(AUTH_SESSION_KEY);
      localStorage.removeItem('tenantcore_active_tenant_id');
      setUser(null);
      setIsLoading(false);
    }
  };

  const hasRole = (role: RoleName) => checkRole(user, role);
  const hasPermission = (perm: PermissionName) => checkPerm(user, perm);

  const isSuperAdmin = hasRole('PLATFORM_ADMIN');
  const canAccessTenants = isSuperAdmin || hasPermission('TENANT_READ');
  const canAccessUsers = !isSuperAdmin && hasPermission('USER_READ');
  const canCreateUsers = !isSuperAdmin && hasPermission('USER_CREATE');
  const canUpdateUsers = !isSuperAdmin && hasPermission('USER_UPDATE');
  const canDeleteUsers = !isSuperAdmin && hasPermission('USER_DELETE');
  const canHardDeleteUsers = !isSuperAdmin && hasPermission('USER_HARD_DELETE');
  const canAccessRoles = !isSuperAdmin && hasPermission('ROLE_READ');
  const canManageRoles = !isSuperAdmin && hasPermission('ROLE_MANAGE');
  const canViewReports = isSuperAdmin || hasPermission('REPORT_VIEW');
  const canExportReports = isSuperAdmin || hasPermission('REPORT_EXPORT');

  return (
    <AuthContext.Provider
      value={{
        user,
        isAuthenticated: !!user,
        isLoading,
        login,
        logout,
        refreshUser: fetchCurrentUser,
        hasRole,
        hasPermission,
        isSuperAdmin,
        canAccessTenants,
        canAccessUsers,
        canCreateUsers,
        canUpdateUsers,
        canDeleteUsers,
        canHardDeleteUsers,
        canAccessRoles,
        canManageRoles,
        canViewReports,
        canExportReports,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = (): AuthContextType => {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
};
