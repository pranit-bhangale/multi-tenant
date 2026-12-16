import React, { useState, useRef, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { Settings, LogOut, ShieldCheck, ChevronDown, User } from 'lucide-react';
import { useAuth } from '@/context/AuthContext';
import { useTenant } from '@/context/TenantContext';
import { extractRoles, formatRoleLabel } from '@/utils/rbac';

interface UserDropdownProps {
  onOpenSettings: () => void;
}

export const UserDropdown: React.FC<UserDropdownProps> = ({ onOpenSettings }) => {
  const { user, logout, isSuperAdmin } = useAuth();
  const { activeTenant } = useTenant();
  const navigate = useNavigate();
  const [isOpen, setIsOpen] = useState(false);
  const dropdownRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const handleClickOutside = (e: MouseEvent) => {
      if (dropdownRef.current && !dropdownRef.current.contains(e.target as Node)) {
        setIsOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  if (!user) return null;

  const roles = extractRoles(user);
  const primaryRole = roles[0] ? formatRoleLabel(roles[0]) : 'User';
  const initial = user.username.charAt(0).toUpperCase();

  return (
    <div className="relative" ref={dropdownRef}>
      <button
        onClick={() => setIsOpen(!isOpen)}
        className="flex items-center gap-2 rounded-full border border-border/70 bg-background/80 p-1 pr-2.5 hover:bg-accent transition-colors text-xs"
      >
        <div className="flex size-6 items-center justify-center rounded-full bg-primary text-primary-foreground font-bold text-[11px]">
          {initial}
        </div>
        <div className="hidden sm:flex flex-col items-start leading-tight text-left">
          <span className="font-semibold text-foreground text-[11px]">{user.username}</span>
          <span className="text-[9px] text-muted-foreground">{primaryRole}</span>
        </div>
        <ChevronDown className="size-3 text-muted-foreground" />
      </button>

      {isOpen && (
        <div className="absolute right-0 top-full mt-2 w-64 rounded-xl border border-border bg-card p-1.5 shadow-2xl z-50 animate-in fade-in zoom-in-95 duration-150">
          <div className="px-3 py-2.5 border-b border-border/70 space-y-1">
            <div className="flex items-center justify-between">
              <span className="text-xs font-bold text-foreground flex items-center gap-1.5">
                <User className="size-3.5 text-primary" />
                {user.username}
              </span>
              <span className="text-[10px] font-semibold px-1.5 py-0.5 rounded bg-primary/10 text-primary">
                {primaryRole}
              </span>
            </div>
            {user.email && (
              <p className="text-[11px] text-muted-foreground truncate">{user.email}</p>
            )}
            <div className="flex items-center gap-1 text-[10px] text-muted-foreground">
              <ShieldCheck className="size-3 text-emerald-500" />
              <span>
                {isSuperAdmin
                  ? 'Schema: platform'
                  : `Workspace: ${activeTenant?.companyCode || user.schemaName}`}
              </span>
            </div>
          </div>

          <div className="py-1">
            <button
              onClick={() => {
                setIsOpen(false);
                onOpenSettings();
              }}
              className="flex w-full items-center gap-2 rounded-lg px-3 py-2 text-xs text-foreground hover:bg-accent transition-colors"
            >
              <Settings className="size-3.5 text-muted-foreground" />
              <span>Session & System Info</span>
            </button>
            <button
              onClick={async () => {
                setIsOpen(false);
                await logout();
                navigate('/login', { replace: true });
              }}
              className="flex w-full items-center gap-2 rounded-lg px-3 py-2 text-xs text-destructive hover:bg-destructive/10 transition-colors"
            >
              <LogOut className="size-3.5" />
              <span>Sign Out (Revoke All Sessions)</span>
            </button>
          </div>
        </div>
      )}
    </div>
  );
};
