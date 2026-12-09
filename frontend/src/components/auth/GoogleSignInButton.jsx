import { useCallback, useEffect, useRef, useState } from "react";
import { useAuth } from "../../context/useAuth";
import { getAuthErrorMessage } from "../../api/authApi";

const GOOGLE_CLIENT_ID = import.meta.env.VITE_GOOGLE_CLIENT_ID;

// Google Identity Services initialize only once per client ID.
let initializedGoogleClientId = null;

// The currently mounted Google button's response handler.
let activeGoogleResponseHandler = null;

export default function GoogleSignInButton({ onSuccess }) {
  const buttonRef = useRef(null);
  const handleGoogleResponseRef = useRef(null);

  const { loginWithGoogle } = useAuth();

  const [error, setError] = useState(() =>
    GOOGLE_CLIENT_ID ? "" : "Google Sign-In is not configured."
  );

  const [loading, setLoading] = useState(false);
  const [pendingCredential, setPendingCredential] = useState('');
  const [totpCode, setTotpCode] = useState('');
  const [otpCode, setOtpCode] = useState('');
  const [otpRequired, setOtpRequired] = useState(false);
  const [factorMethod, setFactorMethod] = useState('EMAIL');

  const handleGoogleResponse = useCallback(
    async (response) => {
      if (!response.credential) {
        setError("Google authentication failed.");
        return;
      }

      try {
        setError("");
        setLoading(true);

        const result = await loginWithGoogle(response.credential);
        onSuccess?.(result);
      } catch (err) {
        if (err.response?.status === 428) {
          setPendingCredential(response.credential);
          const message = getAuthErrorMessage(err);
          setOtpRequired(!message.toLowerCase().includes('authenticator'));
          setFactorMethod(message.toLowerCase().includes('sms') ? 'SMS' : 'EMAIL');
          setError(message);
        } else {
          setError(getAuthErrorMessage(err));
        }
      } finally {
        setLoading(false);
      }
    },
    [loginWithGoogle, onSuccess]
  );

  // Always keep the latest callback available.
  handleGoogleResponseRef.current = handleGoogleResponse;

  useEffect(() => {
    if (!GOOGLE_CLIENT_ID) return undefined;

    let cancelled = false;

    // Register the latest component callback.
    activeGoogleResponseHandler = (response) => {
      handleGoogleResponseRef.current?.(response);
    };

    const initializeGoogle = () => {
      if (
        cancelled ||
        !window.google?.accounts?.id ||
        !buttonRef.current
      ) {
        return;
      }

      // Prevent duplicate initialization.
      if (initializedGoogleClientId !== GOOGLE_CLIENT_ID) {
        window.google.accounts.id.initialize({
          client_id: GOOGLE_CLIENT_ID,
          callback: (response) => {
            activeGoogleResponseHandler?.(response);
          },
        });

        initializedGoogleClientId = GOOGLE_CLIENT_ID;
      }

      // Render the button whenever this component mounts.
      buttonRef.current.innerHTML = "";

      window.google.accounts.id.renderButton(buttonRef.current, {
        type: "standard",
        theme: "outline",
        size: "large",
        text: "continue_with",
        shape: "rectangular",
        width: 320,
      });
    };

    let script = document.querySelector(
      'script[src="https://accounts.google.com/gsi/client"]'
    );

    if (window.google?.accounts?.id) {
      initializeGoogle();
    } else if (script) {
      script.addEventListener("load", initializeGoogle);
    } else {
      script = document.createElement("script");
      script.src = "https://accounts.google.com/gsi/client";
      script.async = true;
      script.defer = true;

      script.onload = initializeGoogle;

      script.onerror = () => {
        if (!cancelled) {
          setError("Unable to load Google Sign-In.");
        }
      };

      document.head.appendChild(script);
    }

    return () => {
      cancelled = true;

      script?.removeEventListener("load", initializeGoogle);

      activeGoogleResponseHandler = null;
    };
  }, []);

  const submitTotp = async () => {
    const code = otpRequired ? otpCode : totpCode;
    if (!pendingCredential || !/^\d{6}$/.test(code)) return;
    try {
      setLoading(true); setError('');
      const result = await loginWithGoogle(pendingCredential, otpRequired ? null : totpCode, otpRequired ? factorMethod : null, otpRequired ? otpCode : null);
      setPendingCredential(''); setTotpCode(''); setOtpCode(''); setOtpRequired(false); onSuccess?.(result);
    } catch (err) { setError(getAuthErrorMessage(err)); }
    finally { setLoading(false); }
  };

  return (
    <div className="w-full">
      <div ref={buttonRef} className="flex min-h-10 justify-center" />
      {pendingCredential && <div className="mt-3 space-y-2">{otpRequired && <p className="text-xs text-gray-500">Enter the one-time code sent to your registered {factorMethod.toLowerCase()}.</p>}<div className="flex items-center gap-2"><input id="google-signin-verification-code" name="verificationCode" aria-label="Google sign-in verification code" inputMode="numeric" autoComplete="one-time-code" maxLength={6} value={otpRequired ? otpCode : totpCode} onChange={(event) => (otpRequired ? setOtpCode : setTotpCode)(event.target.value.replace(/\D/g, '').slice(0, 6))} placeholder={otpRequired ? '6-digit verification code' : '6-digit authenticator code'} className="min-w-0 flex-1 rounded-lg border border-gray-300 px-3 py-2 text-sm" /><button type="button" disabled={loading || (otpRequired ? otpCode.length : totpCode.length) !== 6} onClick={submitTotp} className="rounded-lg bg-brand-orange px-3 py-2 text-sm font-semibold text-white disabled:opacity-50">Verify</button></div></div>}

      {loading && (
        <p className="mt-2 text-center text-sm text-gray-400">
          Signing in with Google...
        </p>
      )}

      {error && (
        <p role="alert" className="mt-2 text-center text-sm text-red-400">
          {error}
        </p>
      )}
    </div>
  );
}