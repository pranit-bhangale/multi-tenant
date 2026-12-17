import React from "react";
import { ShieldCheck, Layers, User } from "lucide-react";
import { Modal } from "@/components/ui/Modal";
import { Badge } from "@/components/ui/Badge";
import { useAuth } from "@/context/AuthContext";
import {
  extractPermissions,
  extractRoles,
  formatPermissionLabel,
  formatRoleLabel,
} from "@/utils/rbac";

interface ProfileSettingsModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export const ProfileSettingsModal: React.FC<ProfileSettingsModalProps> = ({
  isOpen,
  onClose,
}) => {
  const { user, isSuperAdmin } = useAuth();
  if (!user) return null;

  const roles = extractRoles(user);
  const permissions = extractPermissions(user);

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Active Session"
      description="View your active session details."
      maxWidth="md"
    >
      <div className="space-y-4 text-xs">
        <div className="rounded-xl border border-border bg-muted/20 p-4 space-y-2.5">
          <div className="flex items-center justify-between">
            <span className="text-muted-foreground flex items-center gap-1.5">
              <User className="size-3.5" /> Username
            </span>
            <span className="font-semibold text-foreground">
              {user.username}
            </span>
          </div>
          {user.email && (
            <div className="flex items-center justify-between">
              <span className="text-muted-foreground">Email</span>
              <span className="font-medium text-foreground">{user.email}</span>
            </div>
          )}
          <div className="flex items-center justify-between">
            <span className="text-muted-foreground flex items-center gap-1.5">
              <Layers className="size-3.5" /> Schema Scope
            </span>
            <Badge variant="secondary" className="text-[10px]">
              {isSuperAdmin ? "platform" : user.schemaName}
            </Badge>
          </div>
        </div>

        <div className="space-y-2">
          <div className="font-semibold text-foreground flex items-center gap-1.5">
            <ShieldCheck className="size-3.5 text-primary" /> Assigned Roles
          </div>
          <div className="flex flex-wrap gap-1.5">
            {roles.map((r) => (
              <Badge key={r} variant="default" className="text-[10px]">
                {formatRoleLabel(r)}
              </Badge>
            ))}
          </div>
        </div>

        <div className="space-y-2">
          <div className="font-semibold text-foreground">
            Effective Permissions ({permissions.length})
          </div>
          <div className="flex flex-wrap gap-1.5">
            {permissions.map((p) => (
              <Badge key={p} variant="outline" className="text-[10px]">
                {formatPermissionLabel(p)}
              </Badge>
            ))}
          </div>
        </div>
      </div>
    </Modal>
  );
};
