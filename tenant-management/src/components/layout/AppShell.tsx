import React, { useEffect, useState } from 'react';
import { Routes, Route, useNavigate, Navigate } from 'react-router-dom';
import { useAuth } from '@/context/AuthContext';
import { Sidebar } from './Sidebar';
import { TopNav } from './TopNav';
import { MobileDrawer } from './MobileDrawer';
import { DashboardView } from '@/components/dashboard/DashboardView';
import { TenantManagementView } from '@/components/tenants/TenantManagementView';
import { UserManagementView } from '@/components/users/UserManagementView';
import { RolesMatrixView } from '@/components/roles/RolesMatrixView';
import { ReportsView } from '@/components/reports/ReportsView';
import { SettingsView } from '@/components/settings/SettingsView';
import { RegisterTenantModal } from '@/components/modals/RegisterTenantModal';
import { AddUserModal } from '@/components/modals/AddUserModal';
import { CommandKModal } from '@/components/modals/CommandKModal';
import { ProfileSettingsModal } from '@/components/modals/ProfileSettingsModal';

export const AppShell: React.FC = () => {
  const { canAccessTenants, canAccessUsers, canAccessRoles, canViewReports } = useAuth();
  const navigate = useNavigate();

  const [isSidebarCollapsed, setIsSidebarCollapsed] = useState(false);
  const [isMobileDrawerOpen, setIsMobileDrawerOpen] = useState(false);
  const [isRegisterTenantOpen, setIsRegisterTenantOpen] = useState(false);
  const [isAddUserOpen, setIsAddUserOpen] = useState(false);
  const [isCommandKOpen, setIsCommandKOpen] = useState(false);
  const [isSettingsModalOpen, setIsSettingsModalOpen] = useState(false);
  const [userRefreshSignal, setUserRefreshSignal] = useState(0);

  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        setIsCommandKOpen((open) => !open);
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, []);

  const wrapPage = (node: React.ReactNode) => (
    <div className="overflow-y-auto h-full p-4 sm:p-6 lg:p-8 max-w-7xl mx-auto">{node}</div>
  );

  const dashboardElement = wrapPage(
    <DashboardView
      onNavigate={(path) => navigate(path)}
      onOpenRegisterTenant={() => setIsRegisterTenantOpen(true)}
      onOpenAddUser={() => setIsAddUserOpen(true)}
    />
  );

  return (
    <div className="flex h-screen w-full overflow-hidden bg-background text-foreground antialiased font-sans">
      <div className="hidden md:flex shrink-0 h-full">
        <Sidebar
          isCollapsed={isSidebarCollapsed}
          onToggleCollapse={() => setIsSidebarCollapsed(!isSidebarCollapsed)}
        />
      </div>

      <MobileDrawer isOpen={isMobileDrawerOpen} onClose={() => setIsMobileDrawerOpen(false)} />

      <div className="flex flex-1 flex-col min-w-0 h-full overflow-hidden">
        <TopNav
          onToggleMobileDrawer={() => setIsMobileDrawerOpen(true)}
          onOpenCommandK={() => setIsCommandKOpen(true)}
          onOpenSettingsModal={() => setIsSettingsModalOpen(true)}
        />

        <main className="flex-1 overflow-hidden relative">
          <Routes>
            <Route path="/" element={dashboardElement} />
            <Route path="/dashboard" element={dashboardElement} />
            <Route
              path="/tenants"
              element={
                canAccessTenants
                  ? wrapPage(
                      <TenantManagementView
                        onOpenRegisterModal={() => setIsRegisterTenantOpen(true)}
                      />
                    )
                  : <Navigate to="/dashboard" replace />
              }
            />
            <Route
              path="/users"
              element={
                canAccessUsers
                  ? wrapPage(
                      <UserManagementView
                        refreshSignal={userRefreshSignal}
                        onOpenAddUserModal={() => setIsAddUserOpen(true)}
                      />
                    )
                  : <Navigate to="/dashboard" replace />
              }
            />
            <Route
              path="/roles"
              element={
                canAccessRoles ? wrapPage(<RolesMatrixView />) : <Navigate to="/dashboard" replace />
              }
            />
            <Route
              path="/reports"
              element={
                canViewReports ? wrapPage(<ReportsView />) : <Navigate to="/dashboard" replace />
              }
            />
            <Route path="/settings" element={wrapPage(<SettingsView />)} />
            <Route path="*" element={<Navigate to="/dashboard" replace />} />
          </Routes>
        </main>
      </div>

      <RegisterTenantModal
        isOpen={isRegisterTenantOpen}
        onClose={() => setIsRegisterTenantOpen(false)}
      />
      <AddUserModal
        isOpen={isAddUserOpen}
        onClose={() => setIsAddUserOpen(false)}
        onUserAdded={() => setUserRefreshSignal((n) => n + 1)}
      />
      <CommandKModal
        isOpen={isCommandKOpen}
        onClose={() => setIsCommandKOpen(false)}
        onOpenRegisterTenant={() => setIsRegisterTenantOpen(true)}
        onOpenAddUser={() => setIsAddUserOpen(true)}
      />
      <ProfileSettingsModal
        isOpen={isSettingsModalOpen}
        onClose={() => setIsSettingsModalOpen(false)}
      />
    </div>
  );
};
