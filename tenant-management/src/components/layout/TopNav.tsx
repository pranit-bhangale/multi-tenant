import React from 'react';
import { Sun, Moon, Search, Menu, Sparkles } from 'lucide-react';
import { useTheme } from '@/context/ThemeContext';
import { useAuth } from '@/context/AuthContext';
import { UserDropdown } from './UserDropdown';
import { Button } from '@/components/ui/button';
import { Tooltip } from '@/components/ui/Tooltip';

interface TopNavProps {
  onToggleMobileDrawer: () => void;
  onOpenCommandK: () => void;
  onOpenSettingsModal: () => void;
}

export const TopNav: React.FC<TopNavProps> = ({
  onToggleMobileDrawer,
  onOpenCommandK,
  onOpenSettingsModal,
}) => {
  const { theme, toggleTheme } = useTheme();
  const { isSuperAdmin, user } = useAuth();

  return (
    <header className="relative flex h-14 w-full items-center justify-between border-b border-border/70 bg-card/80 px-3 sm:px-4 backdrop-blur-md transition-colors select-none shrink-0 z-40 gap-2">
      <div className="flex items-center gap-2 shrink-0 min-w-0">
        <Button
          variant="ghost"
          size="icon-sm"
          onClick={onToggleMobileDrawer}
          className="md:hidden text-muted-foreground hover:text-foreground shrink-0"
        >
          <Menu className="size-4" />
        </Button>

        <div className="flex items-center gap-2 min-w-0">
          <div className="flex size-6 items-center justify-center rounded-lg bg-primary text-primary-foreground font-bold shrink-0">
            <Sparkles className="size-3.5" />
          </div>
          <span className="font-bold text-foreground text-xs truncate">
            {isSuperAdmin ? 'TenantCore Operations' : 'TenantCore Workspace'}
          </span>
          <span
            className={`rounded-full border px-2 py-0.5 text-[10px] font-semibold hidden sm:inline shrink-0 ${
              isSuperAdmin
                ? 'border-primary/30 bg-primary/10 text-primary'
                : 'border-border bg-muted/40 text-muted-foreground'
            }`}
          >
            {isSuperAdmin ? 'Platform Admin' : user?.schemaName || 'Tenant Schema'}
          </span>
        </div>
      </div>

      <div className="flex items-center gap-1.5 shrink-0 ml-auto">
        <Tooltip content="Quick Command Palette (Ctrl+K)" side="bottom">
          <Button
            variant="ghost"
            size="icon-sm"
            onClick={onOpenCommandK}
            className="text-muted-foreground hover:text-foreground"
          >
            <Search className="size-4" />
          </Button>
        </Tooltip>

        <Tooltip content={`Switch to ${theme === 'dark' ? 'Light' : 'Dark'} Mode`} side="bottom">
          <Button
            variant="ghost"
            size="icon-sm"
            onClick={toggleTheme}
            className="text-muted-foreground hover:text-foreground transition-transform active:scale-95"
          >
            {theme === 'dark' ? <Sun className="size-4 text-amber-400" /> : <Moon className="size-4" />}
          </Button>
        </Tooltip>

        <div className="h-4 w-px bg-border/80 mx-1" />

        <UserDropdown onOpenSettings={onOpenSettingsModal} />
      </div>
    </header>
  );
};
