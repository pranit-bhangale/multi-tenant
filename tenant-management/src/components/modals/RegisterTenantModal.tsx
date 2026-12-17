import React, { useState } from 'react';
import { Building2, Code, Lock, Mail, User } from 'lucide-react';
import { Modal } from '@/components/ui/Modal';
import { Input } from '@/components/ui/Input';
import { Button } from '@/components/ui/button';
import { tenantService } from '@/services/tenantService';
import { useTenant } from '@/context/TenantContext';
import type { TenantRegisterRequest } from '@/types/tenant';

interface RegisterTenantModalProps {
  isOpen: boolean;
  onClose: () => void;
}

const INITIAL_FORM: TenantRegisterRequest = {
  companyName: '',
  companyCode: '',
  email: '',
  adminUsername: '',
  adminEmail: '',
  adminPassword: '',
};

export const RegisterTenantModal: React.FC<RegisterTenantModalProps> = ({ isOpen, onClose }) => {
  const { refreshTenants } = useTenant();
  const [form, setForm] = useState<TenantRegisterRequest>(INITIAL_FORM);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    setForm((prev) => ({ ...prev, [e.target.name]: e.target.value }));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      await tenantService.registerTenant(form);
      await refreshTenants();
      setForm(INITIAL_FORM);
      onClose();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to register tenant');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Register Organization Tenant"
      description="Register a new organization tenant to enable multi-tenancy for your application."
      maxWidth="lg"
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        {error && (
          <div className="p-3 rounded-lg border border-red-500/20 bg-red-500/10 text-red-600 dark:text-red-400 text-xs font-medium">
            {error}
          </div>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label className="text-xs font-medium text-foreground block mb-1">Company Name</label>
            <Input
              name="companyName"
              placeholder="Acme Corporation"
              value={form.companyName}
              onChange={handleChange}
              icon={<Building2 className="size-3.5" />}
              required
            />
          </div>
          <div>
            <label className="text-xs font-medium text-foreground block mb-1">Company Code</label>
            <Input
              name="companyCode"
              placeholder="acme_01"
              value={form.companyCode}
              onChange={handleChange}
              icon={<Code className="size-3.5" />}
              required
            />
          </div>
        </div>

        <div>
          <label className="text-xs font-medium text-foreground block mb-1">Organization Email</label>
          <Input
            type="email"
            name="email"
            placeholder="ops@acme.com"
            value={form.email}
            onChange={handleChange}
            icon={<Mail className="size-3.5" />}
            required
          />
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 pt-2 border-t border-border">
          <div>
            <label className="text-xs font-medium text-foreground block mb-1">Initial Admin Username</label>
            <Input
              name="adminUsername"
              placeholder="acme_admin"
              value={form.adminUsername}
              onChange={handleChange}
              icon={<User className="size-3.5" />}
              required
            />
          </div>
          <div>
            <label className="text-xs font-medium text-foreground block mb-1">Initial Admin Email</label>
            <Input
              type="email"
              name="adminEmail"
              placeholder="admin@acme.com"
              value={form.adminEmail}
              onChange={handleChange}
              icon={<Mail className="size-3.5" />}
              required
            />
          </div>
        </div>

        <div>
          <label className="text-xs font-medium text-foreground block mb-1">Initial Admin Password</label>
          <Input
            type="password"
            name="adminPassword"
            placeholder="Minimum 8 characters"
            value={form.adminPassword}
            onChange={handleChange}
            icon={<Lock className="size-3.5" />}
            required
          />
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="outline" size="sm" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" size="sm" disabled={loading}>
            {loading ? 'Registering...' : 'Register Tenant'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};
