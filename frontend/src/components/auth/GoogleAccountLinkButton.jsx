import { useCallback, useEffect, useRef, useState } from 'react';
import { linkGoogleAccount } from '../../api/authApi';

const GOOGLE_CLIENT_ID = import.meta.env.VITE_GOOGLE_CLIENT_ID;
let activeHandler = null;
let initializedClientId = null;

export default function GoogleAccountLinkButton({ currentPassword, onLinked }) {
  const buttonRef = useRef(null);
  const handlerRef = useRef(null);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [loading, setLoading] = useState(false);

  const handleCredential = useCallback(async (response) => {
    if (!response?.credential) { setError('Google did not return an identity token.'); return; }
    if (!currentPassword) { setError('Enter your current account password first.'); return; }
    setLoading(true); setError(''); setSuccess('');
    try {
      await linkGoogleAccount({ idToken: response.credential, currentPassword });
      setSuccess('Google account linked successfully.');
      onLinked?.();
    } catch (requestError) {
      setError(requestError.response?.data?.detail || requestError.response?.data?.message || 'Could not link this Google account.');
    } finally { setLoading(false); }
  }, [currentPassword, onLinked]);

  handlerRef.current = handleCredential;

  useEffect(() => {
    if (!GOOGLE_CLIENT_ID) { setError('Google account linking is not configured.'); return undefined; }
    let cancelled = false;
    activeHandler = (response) => handlerRef.current?.(response);
    const render = () => {
      if (cancelled || !window.google?.accounts?.id || !buttonRef.current) return;
      if (initializedClientId !== GOOGLE_CLIENT_ID) {
        window.google.accounts.id.initialize({ client_id: GOOGLE_CLIENT_ID, callback: (response) => activeHandler?.(response) });
        initializedClientId = GOOGLE_CLIENT_ID;
      }
      buttonRef.current.replaceChildren();
      window.google.accounts.id.renderButton(buttonRef.current, { type: 'standard', theme: 'outline', size: 'large', text: 'continue_with', shape: 'rectangular', width: 280 });
    };
    let script = document.querySelector('script[src="https://accounts.google.com/gsi/client"]');
    if (window.google?.accounts?.id) render();
    else if (script) script.addEventListener('load', render);
    else {
      script = document.createElement('script'); script.src = 'https://accounts.google.com/gsi/client'; script.async = true; script.defer = true; script.onload = render;
      script.onerror = () => { if (!cancelled) setError('Unable to load Google Sign-In.'); };
      document.head.appendChild(script);
    }
    return () => { cancelled = true; script?.removeEventListener('load', render); activeHandler = null; };
  }, []);

  return <div><div ref={buttonRef} className="min-h-10" />{loading && <p className="mt-2 text-xs text-brand-muted">Linking Google account…</p>}{error && <p role="alert" className="mt-2 text-xs text-red-600">{error}</p>}{success && <p role="status" className="mt-2 text-xs text-green-700">{success}</p>}</div>;
}
