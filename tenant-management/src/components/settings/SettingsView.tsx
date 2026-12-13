import React, { useEffect, useState } from 'react';
import { ShieldCheck, Server, Layers, Activity, ExternalLink } from 'lucide-react';
import { Card, CardHeader, CardTitle, CardContent, CardDescription } from '@/components/ui/Card';
import { Badge } from '@/components/ui/Badge';
import { useAuth } from '@/context/AuthContext';
import { useTenant } from '@/context/TenantContext';
import { getApiBaseUrl } from '@/lib/api/apiClient';
import { extractRoles, formatRoleLabel } from '@/utils/rbac';

export const SettingsView: React.FC = () => {
  const { user, isSuperAdmin } = useAuth();
  const { activeTenant } = useTenant();
  const [healthStatus, setHealthStatus] = useState<'UP' | 'DOWN' | 'CHECKING'>('CHECKING');

  useEffect(() => {
    let mounted = true;
    fetch(`${getApiBaseUrl()}/actuator/health`)
      .then((res) => (res.ok ? res.json() : { status: 'DOWN' }))
      .then((data) => {
        if (mounted) setHealthStatus(data?.status === 'UP' ? 'UP' : 'DOWN');
      })
      .catch(() => {
        if (mounted) setHealthStatus('DOWN');
      });
    return () => {
      mounted = false;
    };
  }, []);

  const roles = extractRoles(user);

  return (
    <div className="space-y-6">
      <div className="border-b border-border pb-4">
        <h1 className="text-xl font-bold tracking-tight text-foreground">System & Engine Settings</h1>
        <p className="text-xs text-muted-foreground mt-0.5">
          Service health, API versioning, session security policy, and isolated tenant context
        </p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
        <Card>
          <CardHeader>
            <CardTitle className="text-sm font-semibold flex items-center gap-2">
              <Server className="size-4 text-primary" /> Backend Service Health
            </CardTitle>
            <CardDescription className="text-xs">Spring Boot Actuator & OpenAPI specs</CardDescription>
          </CardHeader>
          <CardContent className="space-y-3 text-xs">
            <div className="flex items-center justify-between p-2.5 rounded-lg border border-border bg-muted/20">
              <span className="text-muted-foreground flex items-center gap-1.5">
                <Activity className="size-3.5 text-emerald-500" />
                Health Check
              </span>
              <Badge
                variant={healthStatus === 'UP' ? 'success' : healthStatus === 'DOWN' ? 'destructive' : 'secondary'}
                className="gap-1.5 text-xs"
              >
                {healthStatus}
              </Badge>
            </div>

            <div className="flex items-center justify-between p-2.5 rounded-lg border border-border bg-muted/20">
              <span className="text-muted-foreground">API Version Header</span>
              <Badge variant="outline" className="font-mono text-[10px]">
                X-API-Version: v1
              </Badge>
            </div>

            <div className="flex items-center justify-between p-2.5 rounded-lg border border-border bg-muted/20">
              <span className="text-muted-foreground">Swagger UI</span>
              <a
                href="/swagger-ui/index.html"
                target="_blank"
                rel="noreferrer"
                className="text-xs text-primary hover:underline font-medium flex items-center gap-1"
              >
                API Docs <ExternalLink className="size-3" />
              </a>
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle className="text-sm font-semibold flex items-center gap-2">
              <ShieldCheck className="size-4 text-emerald-500" /> Security Policy
            </CardTitle>
            <CardDescription className="text-xs">RS256 JWT + HttpOnly cookies + Redis revocation</CardDescription>
          </CardHeader>
          <CardContent className="space-y-3 text-xs">
            <div className="flex justify-between p-2.5 rounded-lg border border-border bg-muted/20">
              <span className="text-muted-foreground">Active User</span>
              <span className="font-semibold">{user?.username || 'Guest'}</span>
            </div>
            <div className="flex justify-between p-2.5 rounded-lg border border-border bg-muted/20">
              <span className="text-muted-foreground">Roles</span>
              <span className="font-semibold">{roles.map(formatRoleLabel).join(', ') || 'N/A'}</span>
            </div>
            <div className="flex justify-between p-2.5 rounded-lg border border-border bg-muted/20">
              <span className="text-muted-foreground">Account Status</span>
              <span className="font-semibold text-emerald-500">
                {user?.enabled ? 'Active & Enabled' : 'Disabled'}
              </span>
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle className="text-sm font-semibold flex items-center gap-2">
              <Layers className="size-4 text-purple-500" /> Isolation Context
            </CardTitle>
            <CardDescription className="text-xs">PostgreSQL schema-per-tenant binding</CardDescription>
          </CardHeader>
          <CardContent className="space-y-3 text-xs">
            <div className="flex justify-between p-2.5 rounded-lg border border-border bg-muted/20">
              <span className="text-muted-foreground">Active Schema</span>
              <span className="font-mono font-semibold">
                {isSuperAdmin ? 'platform' : activeTenant?.schemaName || user?.schemaName}
              </span>
            </div>
            <div className="flex justify-between p-2.5 rounded-lg border border-border bg-muted/20">
              <span className="text-muted-foreground">Company Code</span>
              <span className="font-semibold">{isSuperAdmin ? 'platform' : activeTenant?.companyCode || 'N/A'}</span>
            </div>
            <div className="flex justify-between p-2.5 rounded-lg border border-border bg-muted/20">
              <span className="text-muted-foreground">Status</span>
              <Badge status={isSuperAdmin ? 'ACTIVE' : activeTenant?.status || 'ACTIVE'} className="text-[10px]" />
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  );
};
