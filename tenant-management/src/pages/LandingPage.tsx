import React from "react";
import { useNavigate } from "react-router-dom";
import {
  Check,
  ArrowRight,
  Building2,
  Sun,
  Moon,
  Shield,
  Database,
  Cpu,
  Layers,
  BarChart3,
  Radio,
} from "lucide-react";
import { Logo } from "@/components/common/Logo";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/context/AuthContext";
import { useTheme } from "@/context/ThemeContext";

export const LandingPage: React.FC = () => {
  const navigate = useNavigate();
  const { isAuthenticated } = useAuth();
  const { theme, toggleTheme } = useTheme();

  return (
    <div className="min-h-screen w-full bg-zinc-50 dark:bg-[#09090b] text-zinc-900 dark:text-zinc-100 font-sans flex flex-col justify-between selection:bg-primary/30 selection:text-white overflow-x-hidden antialiased transition-colors duration-200">
      <header className="sticky top-0 z-50 w-full border-b border-zinc-200 dark:border-white/[0.08] bg-white/80 dark:bg-[#09090b]/90 backdrop-blur-md shrink-0 transition-colors duration-200">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 h-14 flex items-center justify-between relative">
          <Logo size="sm" onClick={() => navigate("/")} />

          <nav className="hidden md:flex items-center gap-6 text-[14px] font-medium text-zinc-600 dark:text-zinc-400 mx-auto">
            <a
              href="#tiers"
              className="hover:text-zinc-900 dark:hover:text-white transition-colors"
            >
              Architecture
            </a>
            <a
              href="#capabilities"
              className="hover:text-zinc-900 dark:hover:text-white transition-colors"
            >
              Capabilities
            </a>
          </nav>

          <div className="flex items-center gap-2.5">
            <button
              onClick={toggleTheme}
              className="p-1.5 rounded-lg border border-zinc-200 dark:border-white/10 bg-zinc-100 dark:bg-white/[0.03] hover:bg-zinc-200 dark:hover:bg-white/[0.08] text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-white transition-colors"
              aria-label="Toggle Theme"
            >
              {theme === "dark" ? (
                <Sun className="size-3.5 text-amber-400" />
              ) : (
                <Moon className="size-3.5 text-zinc-700" />
              )}
            </button>

            {isAuthenticated ? (
              <Button
                size="sm"
                onClick={() => navigate("/dashboard")}
                className="h-8 text-[13px] font-semibold gap-1.5 px-3"
              >
                Dashboard <ArrowRight className="size-3" />
              </Button>
            ) : (
              <>
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => navigate("/login")}
                  className="h-8 text-[13px] font-medium text-zinc-700 dark:text-zinc-300 hover:text-zinc-900 dark:hover:text-white"
                >
                  Sign In
                </Button>
                <Button
                  size="sm"
                  onClick={() => navigate("/register-tenant")}
                  className="h-8 text-[13px] font-semibold gap-1.5 px-3 bg-zinc-900 hover:bg-zinc-800 text-white dark:bg-white dark:text-zinc-950 dark:hover:bg-zinc-200 shadow-xs"
                >
                  <Building2 className="size-3.5" />
                  Register Workspace
                </Button>
              </>
            )}
          </div>
        </div>
      </header>

      <main className="flex-1 max-w-6xl mx-auto px-4 sm:px-6 w-full py-10 space-y-10 flex flex-col justify-center items-center">
        <div className="text-center space-y-3 max-w-3xl mx-auto">
          <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-[11px] font-semibold bg-primary/10 text-primary border border-primary/20">
            <Cpu className="size-3" />
            <span>• Schema-Per-Tenant • Analytics</span>
          </div>

          <h1 className="text-2xl sm:text-4xl font-bold tracking-tight text-zinc-900 dark:text-white">
            TenantCore Control Plane
          </h1>
          <p className="text-xs sm:text-sm text-zinc-600 dark:text-zinc-400 leading-relaxed max-w-2xl mx-auto">
            Enterprise multi-tenant onboarding, Schema isolation, RBAC
            governance, and CSV/JSON/PDF analytical reporting.
          </p>

          <div className="pt-2 flex flex-wrap items-center justify-center gap-3">
            <Button
              size="lg"
              onClick={() => navigate("/register-tenant")}
              className="gap-2"
            >
              <Building2 className="size-4" /> Register Organization
            </Button>
            <Button
              size="lg"
              variant="outline"
              onClick={() => navigate("/register")}
              className="gap-2"
            >
              Join Workspace
            </Button>
          </div>
        </div>

        <section
          id="tiers"
          className="grid grid-cols-1 md:grid-cols-3 gap-4 max-w-5xl mx-auto w-full"
        >
          <div className="rounded-xl border border-zinc-200 dark:border-white/10 bg-white dark:bg-white/[0.02] p-5 flex flex-col justify-between">
            <div className="space-y-3">
              <div>
                <div className="text-sm font-bold text-zinc-900 dark:text-white">
                  Schema Isolation
                </div>
              </div>
              <ul className="space-y-2 text-xs text-zinc-700 dark:text-zinc-300 pt-2 border-t border-zinc-100 dark:border-white/5">
                <li className="flex items-center gap-2">
                  <Check className="size-3.5 text-primary shrink-0" /> Dedicated
                  tenant schema
                </li>
                <li className="flex items-center gap-2">
                  <Check className="size-3.5 text-primary shrink-0" /> Hibernate
                  & jOOQ routing
                </li>
                <li className="flex items-center gap-2">
                  <Check className="size-3.5 text-primary shrink-0" />{" "}
                  Distributed provisioning locks
                </li>
              </ul>
            </div>
          </div>

          <div className="rounded-xl border border-primary/40 bg-white dark:bg-white/[0.03] p-5 flex flex-col justify-between shadow-sm">
            <div className="space-y-3">
              <div>
                <div className="text-sm font-bold text-zinc-900 dark:text-white">
                  Zero-Trust RBAC & Sessions
                </div>
              </div>
              <ul className="space-y-2 text-xs text-zinc-700 dark:text-zinc-300 pt-2 border-t border-zinc-100 dark:border-white/5">
                <li className="flex items-center gap-2">
                  <Check className="size-3.5 text-emerald-500 shrink-0" />{" "}
                  HttpOnly cookie JWT + single-use rotation
                </li>
                <li className="flex items-center gap-2">
                  <Check className="size-3.5 text-emerald-500 shrink-0" />{" "}
                  Cross-tenant token/header enforcement
                </li>
                <li className="flex items-center gap-2">
                  <Check className="size-3.5 text-emerald-500 shrink-0" />{" "}
                  Instant user-wide revocation
                </li>
              </ul>
            </div>
          </div>

          <div className="rounded-xl border border-zinc-200 dark:border-white/10 bg-white dark:bg-white/[0.02] p-5 flex flex-col justify-between">
            <div className="space-y-3">
              <div>
                <div className="text-sm font-bold text-zinc-900 dark:text-white">
                  Analytics & Exports
                </div>
              </div>
              <ul className="space-y-2 text-xs text-zinc-700 dark:text-zinc-300 pt-2 border-t border-zinc-100 dark:border-white/5">
                <li className="flex items-center gap-2">
                  <Check className="size-3.5 text-primary shrink-0" />{" "}
                  Single-pass SQL aggregation
                </li>
                <li className="flex items-center gap-2">
                  <Check className="size-3.5 text-primary shrink-0" /> Real-time
                  SSE onboarding stream
                </li>
                <li className="flex items-center gap-2">
                  <Check className="size-3.5 text-primary shrink-0" /> CSV, JSON
                  & PDF report downloads
                </li>
              </ul>
            </div>
          </div>
        </section>

        <section
          id="capabilities"
          className="grid grid-cols-2 md:grid-cols-4 gap-3 max-w-5xl w-full text-xs"
        >
          {[
            {
              icon: <Database className="size-4 text-primary" />,
              title: "Schema Per Tenant",
              desc: "Startup + async schema upgrades",
            },
            {
              icon: <Shield className="size-4 text-emerald-500" />,
              title: "Granular PERM_*",
              desc: "Role-bound RBAC matrix",
            },
            {
              icon: <Radio className="size-4 text-amber-500" />,
              title: "Redis Pub/Sub SSE",
              desc: "Multi-node live progress",
            },
            {
              icon: <BarChart3 className="size-4 text-blue-500" />,
              title: "CSV / JSON / PDF",
              desc: "jOOQ matrix & governance export",
            },
          ].map((item) => (
            <div
              key={item.title}
              className="rounded-xl border border-border bg-card/70 p-4 space-y-1.5"
            >
              <div className="flex items-center gap-2 font-semibold text-foreground">
                {item.icon}
                <span>{item.title}</span>
              </div>
              <p className="text-[11px] text-muted-foreground">{item.desc}</p>
            </div>
          ))}
        </section>
      </main>

      <footer className="border-t border-border/60 py-4 text-center text-[11px] text-muted-foreground flex items-center justify-center gap-2">
        <Layers className="size-3.5" />
        <span>TenantCore Control Plane</span>
      </footer>
    </div>
  );
};
