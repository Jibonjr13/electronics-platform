import { useCallback, useState } from "react";
import {
  Link,
  useNavigate,
} from "react-router-dom";

import { Eye, EyeOff } from "lucide-react";

import { registerUser, getAuthErrorMessage } from "../../api/authApi";
import GoogleSignInButton from "../../components/auth/GoogleSignInButton";

export default function RegisterPage() {
  const navigate = useNavigate();

  const [form, setForm] = useState({
    name: "",
    email: "",
    phone: "",
    password: "",
    confirmPassword: "",
  });

  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  const handleGoogleSuccess = useCallback(
    (result) => {
      const roles = result.user?.roles ?? [];

      if (roles.includes("ADMIN")) {
        navigate("/admin", { replace: true });
      } else {
        navigate("/", { replace: true });
      }
    },
    [navigate],
  );

  const handleChange = (event) => {
    const { name, value } = event.target;

    setForm((previous) => ({
      ...previous,
      [name]: value,
    }));
  };

  const handleSubmit = async (event) => {
    event.preventDefault();

    setError("");

    const name = form.name.trim();
    const email = form.email.trim().toLowerCase();
    const phone = form.phone.trim();

    if (!name || !email || !form.password) {
      setError("Please fill in all required fields.");
      return;
    }

    if (form.password.length < 12 || form.password.length > 128) {
      setError("Password must be between 12 and 128 characters.");
      return;
    }

    if (new TextEncoder().encode(form.password).length > 72) {
      setError("Password must not exceed 72 UTF-8 bytes.");
      return;
    }

    if (form.password !== form.confirmPassword) {
      setError("Passwords do not match.");
      return;
    }

    try {
      setLoading(true);

      await registerUser({
        name,
        email,
        phone: phone || null,
        password: form.password,
      });

      navigate("/verify-email", {
        replace: true,
        state: { email },
      });
    } catch (err) {
      setError(getAuthErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="flex min-h-screen items-center justify-center bg-brand-surface px-4 py-10">
      <div className="w-full max-w-md rounded-2xl border border-brand-border bg-brand-background p-6 shadow-xl sm:p-8">
        <div className="mb-8 text-center">
          <h1 className="text-3xl font-bold text-brand-dark">
            Create Account
          </h1>

          <p className="mt-2 text-sm text-brand-muted">
            Join ELNIKOLA Platform today.
          </p>
        </div>

        <form onSubmit={handleSubmit} className="space-y-5">
          <div>
            <label
              htmlFor="name"
              className="mb-2 block text-sm font-medium text-brand-dark"
            >
              Full Name
            </label>

            <input
              id="name"
              type="text"
              name="name"
              value={form.name ?? ''}
              onChange={handleChange}
              required
              autoComplete="name"
              placeholder="Enter your full name"
              className="w-full rounded-lg border border-brand-border bg-brand-background px-4 py-3 text-brand-text outline-none transition focus:border-brand-orange"
            />
          </div>

          <div>
            <label
              htmlFor="email"
              className="mb-2 block text-sm font-medium text-brand-dark"
            >
              Email Address
            </label>

            <input
              id="email"
              type="email"
              name="email"
              value={form.email ?? ''}
              onChange={handleChange}
              required
              autoComplete="email"
              placeholder="Enter your email"
              className="w-full rounded-lg border border-brand-border bg-brand-background px-4 py-3 text-brand-text outline-none transition focus:border-brand-orange"
            />
          </div>

          <div>
            <label
              htmlFor="phone"
              className="mb-2 block text-sm font-medium text-brand-dark"
            >
              Phone Number
              <span className="ml-1 text-brand-muted">(Optional)</span>
            </label>

            <input
              id="phone"
              type="tel"
              name="phone"
              value={form.phone ?? ''}
              onChange={handleChange}
              autoComplete="tel"
              placeholder="Enter your phone number"
              className="w-full rounded-lg border border-brand-border bg-brand-background px-4 py-3 text-brand-text outline-none transition focus:border-brand-orange"
            />
          </div>

          <div>
            <label
              htmlFor="password"
              className="mb-2 block text-sm font-medium text-brand-dark"
            >
              Password
            </label>

            <div className="relative">
              <input
                id="password"
                type={showPassword ? "text" : "password"}
                name="password"
                value={form.password ?? ''}
                onChange={handleChange}
                required
                autoComplete="new-password"
                placeholder="Create a password"
                className="w-full rounded-lg border border-brand-border bg-brand-background px-4 py-3 pr-12 text-brand-text outline-none transition focus:border-brand-orange"
              />

              <button
                type="button"
                onClick={() =>
                  setShowPassword((previous) => !previous)
                }
                aria-label={
                  showPassword ? "Hide password" : "Show password"
                }
                className="absolute right-3 top-1/2 -translate-y-1/2 text-brand-muted hover:text-brand-dark"
              >
                {showPassword ? (
                  <EyeOff size={20} />
                ) : (
                  <Eye size={20} />
                )}
              </button>
            </div>

            <p className="mt-2 text-xs text-brand-muted">
              Use 12–128 characters. Passwords must also satisfy the
              server's password policy.
            </p>
          </div>

          <div>
            <label
              htmlFor="confirmPassword"
              className="mb-2 block text-sm font-medium text-brand-dark"
            >
              Confirm Password
            </label>

            <div className="relative">
              <input
                id="confirmPassword"
                type={showConfirmPassword ? "text" : "password"}
                name="confirmPassword"
                value={form.confirmPassword ?? ''}
                onChange={handleChange}
                required
                autoComplete="new-password"
                placeholder="Confirm your password"
                className="w-full rounded-lg border border-brand-border bg-brand-background px-4 py-3 pr-12 text-brand-text outline-none transition focus:border-brand-orange"
              />

              <button
                type="button"
                onClick={() =>
                  setShowConfirmPassword((previous) => !previous)
                }
                aria-label={
                  showConfirmPassword
                    ? "Hide confirm password"
                    : "Show confirm password"
                }
                className="absolute right-3 top-1/2 -translate-y-1/2 text-brand-muted hover:text-brand-dark"
              >
                {showConfirmPassword ? (
                  <EyeOff size={20} />
                ) : (
                  <Eye size={20} />
                )}
              </button>
            </div>
          </div>

          {error && (
            <div
              role="alert"
              className="rounded-lg border border-red-500/30 bg-red-500/10 px-4 py-3 text-sm text-red-400"
            >
              {error}
            </div>
          )}

          <button
            type="submit"
            disabled={loading}
            className="w-full rounded-lg bg-brand-orange px-4 py-3 font-semibold text-white transition hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-60"
          >
            {loading ? "Creating Account..." : "Create Account"}
          </button>
        </form>

        <div className="my-6 flex items-center gap-3">
          <div className="h-px flex-1 bg-brand-border" />

          <span className="text-sm text-brand-muted">
            OR
          </span>

          <div className="h-px flex-1 bg-brand-border" />
        </div>

        <GoogleSignInButton
          onSuccess={handleGoogleSuccess}
        />

        <p className="mt-7 text-center text-sm text-brand-muted">
          Already have an account?{" "}
          <Link
            to="/login"
            className="font-medium text-brand-orange hover:text-brand-orange-dark"
          >
            Sign in
          </Link>
        </p>
      </div>
    </div>
  );
}
