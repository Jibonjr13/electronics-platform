import { useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, Mail } from 'lucide-react';

import {
  getAuthErrorMessage,
  requestPasswordReset,
} from '../../api/authApi';

function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState(false);

  const handleSubmit = async (event) => {
    event.preventDefault();

    setError('');
    setSubmitting(true);

    try {
      await requestPasswordReset(email.trim());
      setSuccess(true);
    } catch (err) {
      setError(
        getAuthErrorMessage(
          err,
          'Unable to process your request. Please try again.',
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
            <Mail size={25} />
          </div>

          <h1 className="mt-5 text-2xl font-bold text-brand-dark">
            Forgot password?
          </h1>

          <p className="mt-2 text-sm leading-6 text-brand-muted">
            Enter the email address associated with your account.
            We will process your password reset request.
          </p>
        </div>

        {success ? (
          <div>
            <div
              role="status"
              className="rounded-lg border border-green-200 bg-green-50 p-4 text-sm leading-6 text-green-800"
            >
              If an account is associated with that email address,
              password reset instructions will be sent to it.
              Please check your inbox.
            </div>

            <Link
              to="/login"
              className="mt-6 flex w-full items-center justify-center gap-2 rounded-lg bg-brand-orange py-3 text-sm font-semibold text-white transition hover:bg-brand-orange-dark"
            >
              <ArrowLeft size={17} />
              Back to sign in
            </Link>
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="space-y-5">
            <div>
              <label
                htmlFor="forgot-email"
                className="mb-2 block text-sm font-semibold text-brand-dark"
              >
                Email address
              </label>

              <div className="flex items-center rounded-lg border border-brand-border px-3 focus-within:border-brand-orange">
                <Mail size={18} className="shrink-0 text-brand-muted" />

                <input
                  id="forgot-email"
                  type="email"
                  autoComplete="email"
                  maxLength={255}
                  required
                  value={email ?? ''}
                  onChange={(event) => setEmail(event.target.value)}
                  placeholder="Enter your email"
                  className="h-12 w-full bg-transparent px-3 text-sm outline-none"
                />
              </div>
            </div>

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
              disabled={submitting}
              className="w-full rounded-lg bg-brand-orange py-3 text-sm font-semibold text-white transition hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-60"
            >
              {submitting ? 'Submitting...' : 'Send reset instructions'}
            </button>

            <Link
              to="/login"
              className="flex items-center justify-center gap-2 text-sm font-medium text-brand-muted transition hover:text-brand-orange"
            >
              <ArrowLeft size={16} />
              Back to sign in
            </Link>
          </form>
        )}
      </div>
    </div>
  );
}

export default ForgotPasswordPage;
