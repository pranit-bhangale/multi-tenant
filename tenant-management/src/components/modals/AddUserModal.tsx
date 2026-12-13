import React, { useState } from 'react';
import { Lock, Mail, ShieldCheck, User } from 'lucide-react';
import { Modal } from '@/components/ui/Modal';
import { Input } from '@/components/ui/Input';
import { Button } from '@/components/ui/button';
import { userService } from '@/services/userService';
import { useAuth } from '@/context/AuthContext';
import { TENANT_ROLE_NAMES, formatRoleLabel } from '@/utils/rbac';
import type { RoleName } from '@/types/auth';

interface AddUserModalProps {
  isOpen: boolean;
  onClose: () => void;
  onUserAdded: () => void;
}

export const AddUserModal: React.FC<AddUserModalProps> = ({ isOpen, onClose, onUserAdded }) => {
  const { hasRole } = useAuth();
  const isTenantAdmin = hasRole('TENANT_ADMIN');
  const assignableRoles = TENANT_ROLE_NAMES.filter((r) => isTenantAdmin || r !== 'TENANT_ADMIN');

  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [selectedRoles, setSelectedRoles] = useState<RoleName[]>(['USER']);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const toggleRole = (role: RoleName) => {
    setSelectedRoles((prev) =>
      prev.includes(role)
        ? prev.length > 1
          ? prev.filter((r) => r !== role)
          : prev
        : [...prev, role]
    );
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      await userService.createUser({
        username: username.trim(),
        email: email.trim(),
        password,
        roles: selectedRoles,
      });
      setUsername('');
      setEmail('');
      setPassword('');
      setSelectedRoles(['USER']);
      onUserAdded();
      onClose();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to create user');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Create Tenant User"
      description="Provisions a user account inside the active isolated tenant schema"
      maxWidth="md"
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        {error && (
          <div className="p-3 rounded-lg border border-red-500/20 bg-red-500/10 text-red-600 dark:text-red-400 text-xs font-medium">
            {error}
          </div>
        )}

        <div>
          <label className="text-xs font-medium text-foreground block mb-1">Username</label>
          <Input
            placeholder="alice"
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            icon={<User className="size-3.5" />}
            required
          />
        </div>

        <div>
          <label className="text-xs font-medium text-foreground block mb-1">Email Address</label>
          <Input
            type="email"
            placeholder="alice@acme.com"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            icon={<Mail className="size-3.5" />}
            required
          />
        </div>

        <div>
          <label className="text-xs font-medium text-foreground block mb-1">Password</label>
          <Input
            type="password"
            placeholder="Minimum 8 characters"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            icon={<Lock className="size-3.5" />}
            required
          />
        </div>

        <div className="space-y-2 pt-1">
          <label className="text-xs font-medium text-foreground flex items-center gap-1.5">
            <ShieldCheck className="size-3.5 text-primary" />
            <span>Assigned Roles</span>
          </label>
          <div className="grid grid-cols-2 gap-2">
            {assignableRoles.map((role) => {
              const checked = selectedRoles.includes(role);
              return (
                <button
                  key={role}
                  type="button"
                  onClick={() => toggleRole(role)}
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
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="outline" size="sm" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" size="sm" disabled={loading}>
            {loading ? 'Creating...' : 'Create User'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};
