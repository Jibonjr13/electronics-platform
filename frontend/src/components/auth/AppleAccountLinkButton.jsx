import { getApiErrorMessage } from '../../utils/apiErrorMessage';
import { useEffect, useState } from 'react';
import axiosClient from '../../api/axiosClient';

const SCRIPT_ID = 'apple-sign-in-sdk';

export default function AppleAccountLinkButton({ currentPassword, onLinked }) {
  const [ready, setReady] = useState(Boolean(window.AppleID?.auth));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const clientId = import.meta.env.VITE_APPLE_CLIENT_ID;
  const redirectURI = import.meta.env.VITE_APPLE_REDIRECT_URI;

  useEffect(() => {
    if (!clientId || !redirectURI || window.AppleID?.auth) { setReady(Boolean(window.AppleID?.auth)); return undefined; }
    let active = true;
    let script = document.getElementById(SCRIPT_ID);
    const onLoad = () => { if (active) setReady(Boolean(window.AppleID?.auth)); };
    if (!script) {
      script = document.createElement('script'); script.id = SCRIPT_ID;
      script.src = 'https://appleid.cdn-apple.com/appleauth/static/jsapi/appleid/1/en_US/appleid.auth.js';
      script.async = true; document.head.appendChild(script);
    }
    script.addEventListener('load', onLoad);
    return () => { active = false; script?.removeEventListener('load', onLoad); };
  }, [clientId, redirectURI]);

  const connect = async () => {
    if (!currentPassword) { setError('Enter your current password first.'); return; }
    if (!window.AppleID?.auth || !clientId || !redirectURI) { setError('Apple Sign In is not configured for this frontend.'); return; }
    setBusy(true); setError('');
    try {
      const nonceBytes = new Uint8Array(32);
      window.crypto.getRandomValues(nonceBytes);
      const nonce = Array.from(nonceBytes, (byte) => byte.toString(16).padStart(2, '0')).join('');
      window.AppleID.auth.init({ clientId, scope: 'name email', redirectURI, usePopup: true, nonce });
      const result = await window.AppleID.auth.signIn();
      const idToken = result?.authorization?.id_token;
      if (!idToken) throw new Error('Apple did not return an identity token.');
      await axiosClient.post('/account/connections/apple', { credential: idToken, currentPassword, nonce });
      onLinked?.();
    } catch (err) { setError(getApiErrorMessage(err, 'Could not link this Apple account. Please try again.')); }
    finally { setBusy(false); }
  };

  return <div className="space-y-2">
    <button type="button" disabled={busy || !currentPassword || !ready} onClick={connect} className="rounded-lg border border-brand-border px-3 py-2 text-sm font-semibold disabled:opacity-50">{busy ? 'Connecting…' : 'Connect Apple'}</button>
    {error && <p role="alert" className="text-xs text-red-700">{error}</p>}
    {!clientId || !redirectURI ? <p className="text-xs text-brand-muted">Set VITE_APPLE_CLIENT_ID and VITE_APPLE_REDIRECT_URI to enable Apple linking.</p> : null}
  </div>;
}
