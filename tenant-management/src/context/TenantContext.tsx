import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { tenantService } from '@/services/tenantService';
import { useAuth } from './AuthContext';
import type { TenantProvisioningEvent, TenantResponse } from '@/types/tenant';

interface TenantContextType {
  activeTenant: TenantResponse | null;
  tenants: TenantResponse[];
  liveEvents: TenantProvisioningEvent[];
  isLoadingTenants: boolean;
  error: string | null;
  refreshTenants: () => Promise<void>;
}

const TenantContext = createContext<TenantContextType | undefined>(undefined);

export const TenantProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { isAuthenticated, canAccessTenants, user } = useAuth();
  const [tenants, setTenants] = useState<TenantResponse[]>([]);
  const [activeTenant, setActiveTenant] = useState<TenantResponse | null>(null);
  const [liveEvents, setLiveEvents] = useState<TenantProvisioningEvent[]>([]);
  const [isLoadingTenants, setIsLoadingTenants] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const refreshTenants = useCallback(async () => {
    if (!isAuthenticated || !user) {
      setTenants([]);
      setActiveTenant(null);
      return;
    }
    setIsLoadingTenants(true);
    setError(null);
    try {
      if (canAccessTenants) {
        localStorage.removeItem('tenantcore_active_tenant_id');
        setActiveTenant(null);
        const response = await tenantService.getTenants({ page: 0, size: 10 });
        setTenants(response?.contents ?? []);
      } else if (user.tenantId) {
        setTenants([]);
        localStorage.setItem('tenantcore_active_tenant_id', user.tenantId);
        const currentTenant = await tenantService.getCurrentTenant(user.tenantId);
        setActiveTenant(currentTenant ?? null);
      }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load tenant context');
      setTenants([]);
      setActiveTenant(null);
    } finally {
      setIsLoadingTenants(false);
    }
  }, [isAuthenticated, canAccessTenants, user]);

  useEffect(() => {
    if (isAuthenticated) {
      refreshTenants();
    } else {
      setTenants([]);
      setActiveTenant(null);
      setLiveEvents([]);
    }
  }, [isAuthenticated, refreshTenants]);

  // Subscribe Platform Admin to real-time global provisioning SSE stream
  useEffect(() => {
    if (!isAuthenticated || !canAccessTenants) return;
    const unsubscribe = tenantService.subscribeToEvents((_stage, event) => {
      setLiveEvents((prev) => [event, ...prev].slice(0, 15));
      refreshTenants();
    });
    return unsubscribe;
  }, [isAuthenticated, canAccessTenants, refreshTenants]);

  return (
    <TenantContext.Provider
      value={{
        activeTenant,
        tenants,
        liveEvents,
        isLoadingTenants,
        error,
        refreshTenants,
      }}
    >
      {children}
    </TenantContext.Provider>
  );
};

export const useTenant = (): TenantContextType => {
  const context = useContext(TenantContext);
  if (!context) {
    throw new Error('useTenant must be used within a TenantProvider');
  }
  return context;
};
