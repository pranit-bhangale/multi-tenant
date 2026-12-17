import React, { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import {
  Building2,
  Mail,
  User,
  Lock,
  Code,
  ArrowLeft,
  Radio,
  CheckCircle2,
} from "lucide-react";
import { Input } from "@/components/ui/Input";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/Badge";
import { Logo } from "@/components/common/Logo";
import { tenantService } from "@/services/tenantService";
import type {
  TenantProvisioningEvent,
  TenantRegisterRequest,
  TenantResponse,
} from "@/types/tenant";

const INITIAL_FORM: TenantRegisterRequest = {
  companyName: "",
  companyCode: "",
  email: "",
  adminUsername: "",
  adminEmail: "",
  adminPassword: "",
};

export const RegisterTenantPage: React.FC = () => {
  const [formData, setFormData] = useState<TenantRegisterRequest>(INITIAL_FORM);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [registered, setRegistered] = useState<TenantResponse | null>(null);
  const [events, setEvents] = useState<TenantProvisioningEvent[]>([]);

  useEffect(() => {
    if (!registered?.tenantId) return;
    const unsubscribe = tenantService.subscribeToEvents((_stage, payload) => {
      setEvents((prev) => {
        const exists = prev.some(
          (e) =>
            e.stage === payload.stage && e.occurredAt === payload.occurredAt,
        );
        return exists ? prev : [...prev, payload];
      });
    }, registered.tenantId);
    return unsubscribe;
  }, [registered?.tenantId]);

  const handleChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    setFormData((prev) => ({ ...prev, [e.target.name]: e.target.value }));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    setEvents([]);
    try {
      const created = await tenantService.registerTenant(formData);
      setRegistered(created);
      setFormData(INITIAL_FORM);
    } catch (err: unknown) {
      setError(
        err instanceof Error ? err.message : "Tenant registration failed",
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="flex min-h-screen w-full items-center justify-center bg-background text-foreground p-4 relative overflow-hidden antialiased">
      <div className="w-full max-w-lg space-y-6 my-8">
        <div className="flex items-center justify-between">
          <Link
            to="/"
            className="inline-flex items-center gap-1.5 text-xs text-muted-foreground hover:text-foreground"
          >
            <ArrowLeft className="size-3.5" /> Back to Home
          </Link>
          <Logo size="sm" />
        </div>

        <div className="text-center space-y-1">
          <div className="inline-flex size-10 items-center justify-center rounded-xl bg-primary text-primary-foreground shadow-md mb-2">
            <Building2 className="size-5" />
          </div>
          <h1 className="text-xl font-bold tracking-tight text-foreground">
            Register Organization Tenant
          </h1>
        </div>

        <div className="rounded-2xl border border-border bg-card p-6 shadow-2xl backdrop-blur-md space-y-5">
          <form onSubmit={handleSubmit} className="space-y-4">
            {error && (
              <div className="p-3 rounded-lg border border-red-500/20 bg-red-500/10 text-red-600 dark:text-red-400 text-xs font-medium">
                {error}
              </div>
            )}

            <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
              <div>
                <label className="text-xs font-medium text-foreground block mb-1">
                  Company Name
                </label>
                <Input
                  name="companyName"
                  placeholder="Acme Corporation"
                  value={formData.companyName}
                  onChange={handleChange}
                  icon={<Building2 className="size-3.5" />}
                  required
                />
              </div>

              <div>
                <label className="text-xs font-medium text-foreground block mb-1">
                  Company Code
                </label>
                <Input
                  name="companyCode"
                  placeholder="acme_01"
                  value={formData.companyCode}
                  onChange={handleChange}
                  icon={<Code className="size-3.5" />}
                  required
                />
              </div>
            </div>

            <div>
              <label className="text-xs font-medium text-foreground block mb-1">
                Company Contact Email
              </label>
              <Input
                type="email"
                name="email"
                placeholder="ops@acme.com"
                value={formData.email}
                onChange={handleChange}
                icon={<Mail className="size-3.5" />}
                required
              />
            </div>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-3 pt-2 border-t border-border">
              <div>
                <label className="text-xs font-medium text-foreground block mb-1">
                  Initial Admin Username
                </label>
                <Input
                  name="adminUsername"
                  placeholder="acme_admin"
                  value={formData.adminUsername}
                  onChange={handleChange}
                  icon={<User className="size-3.5" />}
                  required
                />
              </div>
              <div>
                <label className="text-xs font-medium text-foreground block mb-1">
                  Initial Admin Email
                </label>
                <Input
                  type="email"
                  name="adminEmail"
                  placeholder="admin@acme.com"
                  value={formData.adminEmail}
                  onChange={handleChange}
                  icon={<Mail className="size-3.5" />}
                  required
                />
              </div>
            </div>

            <div>
              <label className="text-xs font-medium text-foreground block mb-1">
                Initial Admin Password
              </label>
              <Input
                type="password"
                name="adminPassword"
                placeholder="Minimum 8 characters"
                value={formData.adminPassword}
                onChange={handleChange}
                icon={<Lock className="size-3.5" />}
                required
              />
            </div>

            <Button
              type="submit"
              size="lg"
              className="w-full"
              disabled={loading}
            >
              {loading ? "Submitting Registration..." : "Register Workspace"}
            </Button>
          </form>

          {registered && (
            <div className="rounded-xl border border-emerald-500/20 bg-emerald-500/5 p-4 space-y-3 text-xs">
              <div className="flex items-center justify-between">
                <span className="font-bold text-foreground flex items-center gap-1.5">
                  <CheckCircle2 className="size-4 text-emerald-500" />
                  {registered.companyName} ({registered.companyCode})
                </span>
                <Badge status={registered.status} />
              </div>

              <div className="text-[11px] text-muted-foreground flex items-center gap-1.5">
                <Radio className="size-3 text-emerald-500 animate-pulse" />
                <span>
                  Live SSE Provisioning Stream (
                  <code className="font-mono">{registered.schemaName}</code>)
                </span>
              </div>

              <div className="space-y-1.5 max-h-40 overflow-y-auto">
                {events.map((ev, idx) => (
                  <div
                    key={`${ev.stage}-${idx}`}
                    className="flex items-center justify-between bg-card/80 rounded-lg px-2.5 py-1.5 border border-border/60"
                  >
                    <span className="text-[11px] text-foreground">
                      {ev.message}
                    </span>
                    <Badge
                      status={ev.stage}
                      className="text-[9px] px-1.5 py-0 ml-2 shrink-0"
                    />
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
