import { useState } from 'react';
import axiosClient from '../../api/axiosClient';

export default function GithubAccountLinkButton({ currentPassword, onLinked }) {
  const [flow, setFlow] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const begin = async () => {
    if (!currentPassword) { setError('Enter your current password first.'); return; }
    setBusy(true); setError('');
    try {
      const { data } = await axiosClient.post('/account/connections/github/device');
      setFlow(data);
    } catch (err) { setError(err.response?.data?.detail || 'Unable to start GitHub authorization.'); }
    finally { setBusy(false); }
  };

  const complete = async () => {
    if (!flow?.deviceCode || !currentPassword) return;
    setBusy(true); setError('');
    try {
      const { data } = await axiosClient.post('/account/connections/github/device/complete', { deviceCode: flow.deviceCode, currentPassword });
      if (data.linked) { setFlow(null); onLinked?.(); }
      else setError('Authorization is still pending. Complete the GitHub prompt, then check again.');
    } catch (err) { setError(err.response?.data?.detail || 'GitHub account linking failed.'); }
    finally { setBusy(false); }
  };

  return <div className="space-y-2">
    {!flow ? <button type="button" disabled={busy || !currentPassword} onClick={begin} className="rounded-lg border border-brand-border px-3 py-2 text-sm font-semibold disabled:opacity-50">{busy ? 'Starting…' : 'Connect GitHub'}</button> : <div className="rounded-lg bg-brand-surface p-3">
      <p className="text-xs text-brand-muted">Enter this code at GitHub device authorization:</p>
      <p className="my-2 text-2xl font-bold tracking-[0.2em] text-brand-dark">{flow.userCode}</p>
      <button type="button" onClick={() => window.open(flow.verificationUri, 'github-device-authorization', 'noopener,noreferrer')} className="mr-2 text-xs font-semibold text-brand-orange underline">Open GitHub</button>
      <button type="button" disabled={busy} onClick={complete} className="rounded-lg bg-brand-orange px-3 py-2 text-xs font-semibold text-white disabled:opacity-50">{busy ? 'Checking…' : 'I have authorized'}</button>
      <button type="button" onClick={() => setFlow(null)} className="ml-2 text-xs text-brand-muted underline">Cancel</button>
    </div>}
    {error && <p role="alert" className="text-xs text-red-700">{error}</p>}
  </div>;
}
