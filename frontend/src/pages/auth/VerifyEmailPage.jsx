import { useEffect, useState } from "react";
import { Link, useLocation, useNavigate, useSearchParams } from "react-router-dom";
import {
  verifyEmail,
  resendVerificationOtp,
  getAuthErrorMessage,
} from "../../api/authApi";

const RESEND_COOLDOWN_SECONDS = 60;

export default function VerifyEmailPage() {
  const location = useLocation();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();

  const initialEmail =
    location.state?.email || searchParams.get("email") || "";

  const [email, setEmail] = useState(initialEmail);
  const [otp, setOtp] = useState("");
  const [loading, setLoading] = useState(false);
  const [resending, setResending] = useState(false);
  const [remainingSeconds, setRemainingSeconds] = useState(0);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");
  const [verified, setVerified] = useState(false);

  useEffect(() => {
    if (remainingSeconds <= 0) {
      return undefined;
    }

    const timer = window.setTimeout(() => {
      setRemainingSeconds((previous) => Math.max(0, previous - 1));
    }, 1000);

    return () => window.clearTimeout(timer);
  }, [remainingSeconds]);

  const handleOtpChange = (event) => {
    const value = event.target.value.replace(/\D/g, "").slice(0, 6);
    setOtp(value);
  };

  const handleVerify = async (event) => {
    event.preventDefault();

    setError("");
    setMessage("");

    const normalizedEmail = email.trim().toLowerCase();

    if (!normalizedEmail) {
      setError("Please enter your email address.");
      return;
    }

    if (!/^\d{6}$/.test(otp)) {
      setError("Please enter the complete 6-digit OTP.");
      return;
    }

    try {
      setLoading(true);

      await verifyEmail(normalizedEmail, otp);

      setVerified(true);
      setMessage("Your email has been successfully verified.");
    } catch (err) {
      setError(getAuthErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  const handleResend = async () => {
    setError("");
    setMessage("");

    const normalizedEmail = email.trim().toLowerCase();

    if (!normalizedEmail) {
      setError("Please enter your email address.");
      return;
    }

    try {
      setResending(true);

      await resendVerificationOtp(normalizedEmail);

      setRemainingSeconds(RESEND_COOLDOWN_SECONDS);
      setOtp("");
      setMessage(
        "If this email requires verification, a new OTP will be sent."
      );
    } catch (err) {
      setError(getAuthErrorMessage(err));
    } finally {
      setResending(false);
    }
  };

  if (verified) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-brand-surface px-4 py-10">
        <div className="w-full max-w-md rounded-2xl border border-brand-border bg-brand-background p-8 text-center shadow-xl">
          <div className="mx-auto mb-5 flex h-16 w-16 items-center justify-center rounded-full bg-green-500/10 text-3xl text-green-400">
            ✓
          </div>

          <h1 className="text-2xl font-bold text-brand-dark">
            Email Verified!
          </h1>

          <p className="mt-3 text-sm text-brand-muted">
            Your account is now active. You can sign in.
          </p>

          <button
            type="button"
            onClick={() => navigate("/login", { replace: true })}
            className="mt-7 w-full rounded-lg bg-brand-orange px-4 py-3 font-semibold text-white transition hover:bg-brand-orange-dark"
          >
            Continue to Login
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="flex min-h-screen items-center justify-center bg-brand-surface px-4 py-10">
      <div className="w-full max-w-md rounded-2xl border border-brand-border bg-brand-background p-6 shadow-xl sm:p-8">
        <div className="mb-8 text-center">
          <div className="mx-auto mb-5 flex h-16 w-16 items-center justify-center rounded-full bg-brand-orange/10 text-3xl text-brand-orange">
            ✉
          </div>

          <h1 className="text-2xl font-bold text-brand-dark">
            Verify Your Email
          </h1>

          <p className="mt-3 text-sm leading-6 text-brand-muted">
            Enter the 6-digit verification code sent to your email address.
            The code expires after 5 minutes.
          </p>
        </div>

        <form onSubmit={handleVerify} className="space-y-5">
          <div>
            <label className="mb-2 block text-sm font-medium text-brand-dark">
              Email Address
            </label>

            <input id="verifyemailpage-enter_your_email-1" name="verifyemailpage_enter_your_email_1"
              type="email"
              value={email ?? ''}
              onChange={(event) => setEmail(event.target.value)}
              required
              autoComplete="email"
              placeholder="Enter your email"
              className="w-full rounded-lg border border-brand-border bg-brand-background px-4 py-3 text-brand-text outline-none transition focus:border-brand-orange"
            />
          </div>

          <div>
            <label className="mb-2 block text-sm font-medium text-brand-dark">
              6-Digit OTP
            </label>

            <input id="verifyemailpage-000000-2" name="verifyemailpage_000000_2"
              type="text"
              inputMode="numeric"
              autoComplete="one-time-code"
              value={otp ?? ''}
              onChange={handleOtpChange}
              maxLength={6}
              required
              placeholder="000000"
              className="w-full rounded-lg border border-brand-border bg-brand-background px-4 py-4 text-center text-2xl font-bold tracking-[0.5em] text-brand-text outline-none transition placeholder:text-brand-muted focus:border-brand-orange"
            />

            <p className="mt-2 text-xs text-brand-muted">
              Enter the 6-digit code from your email.
            </p>
          </div>

          {error && (
            <div
              role="alert"
              className="rounded-lg border border-red-500/30 bg-red-500/10 px-4 py-3 text-sm text-red-400"
            >
              {error}
            </div>
          )}

          {message && (
            <div
              role="status"
              className="rounded-lg border border-green-500/30 bg-green-500/10 px-4 py-3 text-sm text-green-400"
            >
              {message}
            </div>
          )}

          <button
            type="submit"
            disabled={loading || otp.length !== 6}
            className="w-full rounded-lg bg-brand-orange px-4 py-3 font-semibold text-white transition hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-60"
          >
            {loading ? "Verifying..." : "Verify Email"}
          </button>
        </form>

        <div className="mt-6 border-t border-brand-border pt-5 text-center">
          <p className="text-sm text-brand-muted">
            Didn't receive the code?
          </p>

          <button
            type="button"
            onClick={handleResend}
            disabled={resending || remainingSeconds > 0}
            className="mt-2 font-medium text-brand-orange transition hover:text-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-50"
          >
            {resending
              ? "Sending..."
              : remainingSeconds > 0
                ? `Resend OTP in ${remainingSeconds}s`
                : "Resend OTP"}
          </button>
        </div>

        <p className="mt-6 text-center text-sm text-brand-muted">
          Already verified?{" "}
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
