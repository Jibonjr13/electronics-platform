import { useCallback, useEffect, useState } from "react";
import {
  Link,
  useLocation,
  useNavigate,
} from "react-router-dom";

import { Eye, EyeOff } from "lucide-react";

import { useAuth } from "../../context/useAuth";
import { getAuthErrorMessage } from "../../api/authApi";
import GoogleSignInButton from "../../components/auth/GoogleSignInButton";

export default function LoginPage() {
  const navigate = useNavigate();
  const location = useLocation();

  const { login, beginPasskeyLogin, completePasskeyLogin, isAuthenticated, user } = useAuth();

  const [form, setForm] = useState({
    email: "",
    password: "",
    totpCode: "",
    secondFactorMethod: "",
    secondFactorCode: "",
  });

  const [showPassword, setShowPassword] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [verificationRequired, setVerificationRequired] = useState(false);
  const [requiresTotp, setRequiresTotp] = useState(false);
  const [requiresOtp, setRequiresOtp] = useState(false);
  const [pendingPasskey, setPendingPasskey] = useState(null);

  // Redirect after successful authentication.
  const redirectAfterLogin = useCallback(
    (authenticatedUser) => {
      const roles = authenticatedUser?.roles ?? [];

      const requestedPath = location.state?.from?.pathname;

      // Return to the protected page the user originally requested.
      if (
        requestedPath &&
        requestedPath !== "/login" &&
        requestedPath !== "/register"
      ) {
        navigate(requestedPath, { replace: true });
        return;
      }

      // ADMIN goes to admin dashboard.
      if (roles.includes("ADMIN")) {
        navigate("/admin", { replace: true });
        return;
      }

      // CUSTOMER and TECHNICIAN go to the home page by default.
      navigate("/", { replace: true });
    },
    [location.state, navigate],
  );

  // Redirect if the user is already authenticated.
  useEffect(() => {
    const handlePasskeyLogin = async () => {
    const email = form.email.trim().toLowerCase();
    if (!email) { setError('Enter your email address first.'); return; }
    setLoading(true); setError('');
    try {
      if (!pendingPasskey) {
        const challenge = await beginPasskeyLogin(email);
        setPendingPasskey(challenge);
      } else {
        const result = await completePasskeyLogin(pendingPasskey.email, pendingPasskey.options);
        redirectAfterLogin(result.user);
      }
    } catch (err) {
      setPendingPasskey(null);
      setError(getAuthErrorMessage(err, 'Passkey sign-in failed.'));
    } finally { setLoading(false); }
  };

  if (isAuthenticated) {
      redirectAfterLogin(user);
    }
  }, [isAuthenticated, user, redirectAfterLogin]);

  // Google login success.
  const handleGoogleSuccess = useCallback(
    (result) => {
      redirectAfterLogin(result.user);
    },
    [redirectAfterLogin],
  );

  // Form input changes.
  const handleChange = (event) => {
    const { name, value } = event.target;

    if (name === "email") {
      setPendingPasskey(null);

      setForm((previous) => ({
        ...previous,
        email: value,
        password: "",
        totpCode: "",
        secondFactorMethod: "",
        secondFactorCode: "",
      }));

      setError("");
      setVerificationRequired(false);
      setRequiresTotp(false);
      setRequiresOtp(false);

      return;
    }

    setForm((previous) => ({
      ...previous,
      [name]: value,
    }));
  };


  // Email/password login.
  const handleSubmit = async (event) => {
    event.preventDefault();

    setError("");
    setVerificationRequired(false);

    const email = form.email.trim().toLowerCase();

    if (!email || !form.password) {
      setError("Please enter your email and password.");
      return;
    }

    try {
      setLoading(true);

      const result = await login({
        email,
        password: form.password,
        totpCode: form.totpCode || null,
        secondFactorMethod: form.secondFactorMethod,
        secondFactorCode: form.secondFactorCode || null,
      });

      redirectAfterLogin(result.user);
    } catch (err) {
      const message = getAuthErrorMessage(err);
      if (err.response?.status === 428) {
        if (message.toLowerCase().includes("authenticator")) {
          setRequiresTotp(true);
        } else {
          setRequiresOtp(true);
          setForm((previous) => ({ ...previous, secondFactorMethod: message.toLowerCase().includes('sms') ? 'SMS' : 'EMAIL' }));
        }
      }
      setError(message);
      setVerificationRequired(
        err.response?.status === 403 &&
        message === "Your email address is not verified. Please verify your email before signing in."
      );
    } finally {
      setLoading(false);
    }
  };

  const handlePasskeyLogin = async () => {
    const email = form.email.trim().toLowerCase();
    if (!email) { setError('Enter your email address first.'); return; }
    setLoading(true); setError('');
    try {
      if (!pendingPasskey) {
        const challenge = await beginPasskeyLogin(email);
        setPendingPasskey(challenge);
      } else {
        const result = await completePasskeyLogin(pendingPasskey.email, pendingPasskey.options);
        redirectAfterLogin(result.user);
      }
    } catch (err) {
      setPendingPasskey(null);
      setError(getAuthErrorMessage(err, 'Passkey sign-in failed.'));
    } finally { setLoading(false); }
  };

  if (isAuthenticated) {
    return null;
  }

  return (
    <div className="flex min-h-screen items-center justify-center bg-brand-surface px-4 py-10">
      <div className="w-full max-w-md rounded-2xl border border-brand-border bg-brand-background p-6 shadow-xl sm:p-8">

        {/* Page heading */}
        <div className="mb-8 text-center">
          <h1 className="text-3xl font-bold text-brand-dark">
            Welcome Back
          </h1>

          <p className="mt-2 text-sm text-brand-muted">
            Sign in to your ELNIKOLA Platform account.
          </p>
        </div>

        {/* Email and password form */}
        <form onSubmit={handleSubmit} className="space-y-5">

          {/* Email */}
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

          {/* Password */}
          <div>
            <div className="mb-2 flex items-center justify-between">
              <label
                htmlFor="password"
                className="block text-sm font-medium text-brand-dark"
              >
                Password
              </label>

              <Link
                to="/forgot-password"
                className="text-sm text-brand-orange hover:text-brand-orange-dark"
              >
                Forgot password?
              </Link>
            </div>

            <div className="relative">
              <input
                id="password"
                type={showPassword ? "text" : "password"}
                name="password"
                value={form.password ?? ''}
                onChange={handleChange}
                required
                autoComplete="off"
                placeholder="Enter your password"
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
          </div>

          {requiresOtp && (
            <div className="space-y-2">
              <label htmlFor="secondFactorCode" className="block text-sm font-medium text-brand-dark">One-time verification code</label>
              <input id="secondFactorCode" name="secondFactorCode" inputMode="numeric" autoComplete="one-time-code" pattern="[0-9]{6}" maxLength={6} value={form.secondFactorCode} onChange={handleChange} className="w-full rounded-lg border border-brand-border bg-brand-background px-4 py-3 text-brand-text outline-none focus:border-brand-orange" placeholder="6-digit code" />
              <p className="text-xs text-brand-muted">Submit your email and password again with the code sent to your registered {form.secondFactorMethod.toLowerCase()}.</p>
            </div>
          )}

          {requiresTotp && (
            <div>
              <label htmlFor="totpCode" className="mb-2 block text-sm font-medium text-brand-dark">Authenticator code</label>
              <input id="totpCode" name="totpCode" inputMode="numeric" autoComplete="one-time-code" pattern="[0-9]{6}" maxLength={6} value={form.totpCode} onChange={handleChange} className="w-full rounded-lg border border-brand-border bg-brand-background px-4 py-3 text-brand-text outline-none focus:border-brand-orange" placeholder="6-digit code" />
            </div>
          )}

          <button type="button" onClick={handlePasskeyLogin} disabled={loading || !form.email.trim() || !window.PublicKeyCredential} className="w-full rounded-lg border border-brand-border px-4 py-3 text-sm font-semibold text-brand-dark hover:bg-brand-surface disabled:cursor-not-allowed disabled:opacity-50">{loading ? 'Please wait…' : pendingPasskey ? 'Continue with passkey' : 'Sign in with a passkey'}</button>

          {/* Error message */}
          {error && (
            <div
              role="alert"
              className="rounded-lg border border-red-500/30 bg-red-500/10 px-4 py-3 text-sm text-red-400"
            >
              {error}
            </div>
          )}
          {verificationRequired && (
            <Link
              to={`/verify-email?email=${encodeURIComponent(form.email.trim().toLowerCase())}`}
              className="inline-flex text-sm font-medium text-brand-orange hover:text-brand-orange-dark"
            >
              Verify your email address
            </Link>
          )}

          {/* Login button */}
          <button
            type="submit"
            disabled={loading}
            className="w-full rounded-lg bg-brand-orange px-4 py-3 font-semibold text-white transition hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-60"
          >
            {loading ? "Signing In..." : "Sign In"}
          </button>
        </form>

        {/* OR separator */}
        <div className="my-6 flex items-center gap-3">
          <div className="h-px flex-1 bg-brand-border" />

          <span className="text-sm text-brand-muted">
            OR
          </span>

          <div className="h-px flex-1 bg-brand-border" />
        </div>

        {/* Google login */}
        <GoogleSignInButton
          onSuccess={handleGoogleSuccess}
        />

        {/* Register link */}
        <p className="mt-7 text-center text-sm text-brand-muted">
          Don't have an account?{" "}

          <Link
            to="/register"
            className="font-medium text-brand-orange hover:text-brand-orange-dark"
          >
            Create Account
          </Link>
        </p>
      </div>
    </div>
  );
}
