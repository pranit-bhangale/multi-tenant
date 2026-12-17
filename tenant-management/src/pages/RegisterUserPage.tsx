import React, { useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import {
  ArrowLeft,
  Building2,
  Lock,
  Mail,
  User,
  CheckCircle2,
} from "lucide-react";
import { Input } from "@/components/ui/Input";
import { Button } from "@/components/ui/button";
import { Logo } from "@/components/common/Logo";
import { authService } from "@/services/authService";

export const RegisterUserPage: React.FC = () => {
  const [searchParams] = useSearchParams();
  const [companyCode, setCompanyCode] = useState(
    searchParams.get("companyCode") || "",
  );
  const [username, setUsername] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    setSuccess(null);
    try {
      const created = await authService.register({
        companyCode: companyCode.trim(),
        username: username.trim(),
        email: email.trim(),
        password,
      });
      setSuccess(
        `Account @${created.username} created in ${companyCode.trim()}. You can now sign in.`,
      );
      setUsername("");
      setEmail("");
      setPassword("");
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : "Registration failed");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="flex min-h-screen w-full items-center justify-center bg-background text-foreground p-4 antialiased">
      <div className="w-full max-w-md space-y-6">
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
          <h1 className="text-xl font-bold tracking-tight text-foreground">
            Create Workspace User Account
          </h1>
        </div>

        <div className="rounded-2xl border border-border bg-card p-6 shadow-2xl">
          <form onSubmit={handleSubmit} className="space-y-4">
            {error && (
              <div className="p-3 rounded-lg border border-red-500/20 bg-red-500/10 text-red-600 dark:text-red-400 text-xs font-medium">
                {error}
              </div>
            )}
            {success && (
              <div className="p-3 rounded-lg border border-emerald-500/20 bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 text-xs font-medium flex items-center gap-2">
                <CheckCircle2 className="size-4 shrink-0" />
                <span>{success}</span>
              </div>
            )}

            <div>
              <label className="text-xs font-medium text-foreground block mb-1">
                Company Code
              </label>
              <Input
                value={companyCode}
                onChange={(e) => setCompanyCode(e.target.value)}
                placeholder="e.g. acme"
                icon={<Building2 className="size-3.5" />}
                required
              />
            </div>

            <div>
              <label className="text-xs font-medium text-foreground block mb-1">
                Username
              </label>
              <Input
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                placeholder="alice"
                icon={<User className="size-3.5" />}
                required
              />
            </div>

            <div>
              <label className="text-xs font-medium text-foreground block mb-1">
                Email
              </label>
              <Input
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="alice@acme.com"
                icon={<Mail className="size-3.5" />}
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
                placeholder="Minimum 8 characters"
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
              {loading ? "Registering..." : "Register Account"}
            </Button>
          </form>

          <div className="mt-4 pt-4 border-t border-border text-center text-xs text-muted-foreground">
            Already registered?{" "}
            <Link
              to={`/login${companyCode ? `?companyCode=${encodeURIComponent(companyCode)}` : ""}`}
              className="text-primary font-medium hover:underline"
            >
              Sign In
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
};
