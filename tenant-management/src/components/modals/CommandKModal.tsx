import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Search,
  LayoutDashboard,
  Building2,
  Users,
  Shield,
  BarChart3,
  Settings,
  Plus,
} from 'lucide-react';
import { Modal } from '@/components/ui/Modal';
import { Input } from '@/components/ui/Input';
import { useAuth } from '@/context/AuthContext';

interface CommandKModalProps {
  isOpen: boolean;
  onClose: () => void;
  onOpenRegisterTenant: () => void;
  onOpenAddUser: () => void;
}

export const CommandKModal: React.FC<CommandKModalProps> = ({
  isOpen,
  onClose,
  onOpenRegisterTenant,
  onOpenAddUser,
}) => {
  const navigate = useNavigate();
  const { canAccessTenants, canAccessUsers, canCreateUsers, canAccessRoles, canViewReports } = useAuth();
  const [query, setQuery] = useState('');

  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        if (isOpen) onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, onClose]);

  const actions = [
    { label: 'Go to Dashboard Overview', icon: <LayoutDashboard className="size-4" />, run: () => navigate('/dashboard'), visible: true },
    { label: 'Go to Tenants Directory', icon: <Building2 className="size-4" />, run: () => navigate('/tenants'), visible: canAccessTenants },
    { label: 'Go to User Directory', icon: <Users className="size-4" />, run: () => navigate('/users'), visible: canAccessUsers },
    { label: 'Go to Roles & Permissions Matrix', icon: <Shield className="size-4" />, run: () => navigate('/roles'), visible: canAccessRoles },
    { label: 'Go to Reports & Exports (CSV / JSON / PDF)', icon: <BarChart3 className="size-4" />, run: () => navigate('/reports'), visible: canViewReports },
    { label: 'Go to System Settings', icon: <Settings className="size-4" />, run: () => navigate('/settings'), visible: true },
    { label: 'Register New Tenant Organization', icon: <Plus className="size-4 text-primary" />, run: onOpenRegisterTenant, visible: canAccessTenants },
    { label: 'Create Tenant User Account', icon: <Plus className="size-4 text-primary" />, run: onOpenAddUser, visible: canCreateUsers },
  ]
    .filter((a) => a.visible)
    .filter((a) => a.label.toLowerCase().includes(query.trim().toLowerCase()));

  return (
    <Modal isOpen={isOpen} onClose={onClose} title="Quick Command Palette" maxWidth="md">
      <div className="space-y-4">
        <Input
          placeholder="Type a destination or action..."
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          icon={<Search className="size-3.5" />}
          autoFocus
        />

        <div className="space-y-1 max-h-72 overflow-y-auto">
          {actions.length === 0 ? (
            <p className="text-xs text-muted-foreground text-center py-6">No matching commands.</p>
          ) : (
            actions.map((action) => (
              <button
                key={action.label}
                onClick={() => {
                  action.run();
                  onClose();
                }}
                className="flex w-full items-center gap-3 rounded-lg px-3 py-2.5 text-xs font-medium text-foreground hover:bg-accent transition-colors text-left"
              >
                <span className="text-muted-foreground">{action.icon}</span>
                <span>{action.label}</span>
              </button>
            ))
          )}
        </div>
      </div>
    </Modal>
  );
};
