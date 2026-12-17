import React, { useEffect, useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { ArrowRight, Building2, Lock, Moon, Sun, User } from "lucide-react";
import { Input } from "@/components/ui/Input";
import { Button } from "@/components/ui/button";
import { Logo } from "@/components/common/Logo";
import { useAuth } from "@/context/AuthContext";
import { useTheme } from "@/context/ThemeContext";

export const LoginPage: React.FC = () => {
  const { login, isAuthenticated } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();

  const [companyCode, setCompanyCode] = useState(
    searchParams.get("companyCode") || "",
  );
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (isAuthenticated) {
      navigate("/dashboard", { replace: true });
    }
  }, [isAuthenticated, navigate]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      await login({
        username: username.trim(),
        password,
        companyCode: companyCode.trim() ? companyCode.trim() : undefined,
      });
    } catch (err: unknown) {
      setError(
        err instanceof Error ? err.message : "Invalid username or password",
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="flex min-h-screen w-full items-center justify-center bg-background text-foreground p-4 relative overflow-hidden antialiased">
      <div className="absolute -top-40 -left-40 size-96 rounded-full bg-primary/10 blur-3xl pointer-events-none" />
      <div className="absolute -bottom-40 -right-40 size-96 rounded-full bg-purple-500/10 blur-3xl pointer-events-none" />

      <div className="absolute top-4 right-4 flex items-center gap-2">
        <button
          onClick={toggleTheme}
          className="p-2 rounded-lg border border-border bg-card hover:bg-accent text-muted-foreground hover:text-foreground transition-colors"
          aria-label="Toggle Theme"
        >
          {theme === "dark" ? (
            <Sun className="size-4 text-amber-400" />
          ) : (
            <Moon className="size-4" />
          )}
        </button>
      </div>

      <div className="w-full max-w-md space-y-6">
        <div className="text-center flex flex-col items-center space-y-2">
          <Logo
            size="lg"
            subtitle="Multi-Tenant Governance & RBAC"
            onClick={() => navigate("/")}
          />
          <h1 className="text-xl font-bold tracking-tight text-foreground pt-2">
            Sign In to Your Workspace
          </h1>
        </div>

        <div className="rounded-2xl border border-border bg-card p-6 shadow-2xl backdrop-blur-md">
          <form onSubmit={handleSubmit} className="space-y-4">
            {error && (
              <div className="p-3 rounded-lg border border-red-500/20 bg-red-500/10 text-red-600 dark:text-red-400 text-xs font-medium">
                {error}
              </div>
            )}

            <div>
              <label className="text-xs font-medium text-foreground block mb-1">
                Company Code{" "}
              </label>
              <Input
                value={companyCode}
                onChange={(e) => setCompanyCode(e.target.value)}
                placeholder="e.g. acme"
                icon={<Building2 className="size-3.5" />}
              />
            </div>

            <div>
              <label className="text-xs font-medium text-foreground block mb-1">
                Username
              </label>
              <Input
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                placeholder="Enter username"
                icon={<User className="size-3.5" />}
                required
              />
            </div>

            <div>
              <label className="text-xs font-medium text-foreground block mb-1">
                Password
              </label>
              <Input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="••••••••"
                icon={<Lock className="size-3.5" />}
                required
              />
            </div>

            <Button
              type="submit"
              size="lg"
              className="w-full gap-2"
              disabled={loading}
            >
              {loading ? "Signing in..." : "Sign In"}
              <ArrowRight className="size-4" />
            </Button>
          </form>

          <div className="mt-5 pt-4 border-t border-border flex items-center justify-between text-xs text-muted-foreground">
            <Link
              to="/register"
              className="hover:text-foreground hover:underline"
            >
              Register User
            </Link>
            <Link
              to="/register-tenant"
              className="text-primary font-medium hover:underline"
            >
              Register New Organization
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
};
