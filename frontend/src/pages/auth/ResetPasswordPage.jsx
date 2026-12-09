import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { Eye, EyeOff, LockKeyhole } from 'lucide-react';

import {
  getAuthErrorMessage,
  resetPassword,
} from '../../api/authApi';

function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();

  const token = searchParams.get('token') || '';

  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  const inputClass =
    'h-12 w-full bg-transparent px-3 text-sm outline-none placeholder:text-brand-muted';

  const fieldClass =
    'flex items-center rounded-lg border border-brand-border px-3 transition focus-within:border-brand-orange focus-within:ring-2 focus-within:ring-brand-orange/10';

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError('');

    if (!token) {
      setError('Password reset token is missing. Please use the link from your email.');
      return;
    }

    if (password.length < 12 || password.length > 128) {
      setError('Password must be between 12 and 128 characters.');
      return;
    }

    if (password !== confirmPassword) {
      setError('Password and confirmation do not match.');
      return;
    }

    setSubmitting(true);

    try {
      await resetPassword({
        token,
        newPassword: password,
      });

      navigate('/login', {
        replace: true,
        state: {
          message: 'Your password has been reset successfully. Please sign in.',
        },
      });
    } catch (err) {
      setError(
        getAuthErrorMessage(
          err,
          'Unable to reset your password. The reset link may be invalid or expired.',
        ),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="flex min-h-[70vh] items-center justify-center bg-brand-surface px-4 py-12">
      <div className="w-full max-w-md rounded-2xl border border-brand-border bg-white p-6 shadow-sm sm:p-8">
        <div className="mb-7 text-center">
          <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-full bg-brand-surface text-brand-orange">
            <LockKeyhole size={25} />
          </div>

          <h1 className="mt-5 text-2xl font-bold text-brand-dark">
            Reset password
          </h1>

          <p className="mt-2 text-sm text-brand-muted">
            Choose a new password with at least 12 characters.
          </p>
        </div>

        <form onSubmit={handleSubmit} className="space-y-5">
          <div>
            <label
              htmlFor="reset-password"
              className="mb-2 block text-sm font-semibold text-brand-dark"
            >
              New password
            </label>

            <div className={fieldClass}>
              <LockKeyhole size={18} className="shrink-0 text-brand-muted" />

              <input
                id="reset-password"
                type={showPassword ? 'text' : 'password'}
                autoComplete="new-password"
                minLength={12}
                maxLength={128}
                required
                value={password ?? ''}
                onChange={(event) => setPassword(event.target.value)}
                placeholder="Enter new password"
                className={inputClass}
              />

              <button
                type="button"
                onClick={() => setShowPassword((previous) => !previous)}
                aria-label={showPassword ? 'Hide password' : 'Show password'}
                className="shrink-0 text-brand-muted hover:text-brand-dark"
              >
                {showPassword ? <EyeOff size={19} /> : <Eye size={19} />}
              </button>
            </div>
          </div>

          <div>
            <label
              htmlFor="reset-confirm-password"
              className="mb-2 block text-sm font-semibold text-brand-dark"
            >
              Confirm new password
            </label>

            <div className={fieldClass}>
              <LockKeyhole size={18} className="shrink-0 text-brand-muted" />

              <input
                id="reset-confirm-password"
                type={showConfirmPassword ? 'text' : 'password'}
                autoComplete="new-password"
                minLength={12}
                maxLength={128}
                required
                value={confirmPassword ?? ''}
                onChange={(event) => setConfirmPassword(event.target.value)}
                placeholder="Confirm new password"
                className={inputClass}
              />

              <button
                type="button"
                onClick={() =>
                  setShowConfirmPassword((previous) => !previous)
                }
                aria-label={
                  showConfirmPassword ? 'Hide password' : 'Show password'
                }
                className="shrink-0 text-brand-muted hover:text-brand-dark"
              >
                {showConfirmPassword ? (
                  <EyeOff size={19} />
                ) : (
                  <Eye size={19} />
                )}
              </button>
            </div>
          </div>

          {!token && (
            <p role="alert" className="text-sm text-red-600">
              The reset token is missing. Please request a new password reset link.
            </p>
          )}

          {error && (
            <p
              role="alert"
              className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-600"
            >
              {error}
            </p>
          )}

          <button
            type="submit"
            disabled={submitting || !token}
            className="w-full rounded-lg bg-brand-orange py-3 text-sm font-semibold text-white transition hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-60"
          >
            {submitting ? 'Resetting password...' : 'Reset password'}
          </button>

          <Link
            to="/login"
            className="block text-center text-sm font-medium text-brand-muted transition hover:text-brand-orange"
          >
            Back to sign in
          </Link>
        </form>
      </div>
    </div>
  );
}

export default ResetPasswordPage;
