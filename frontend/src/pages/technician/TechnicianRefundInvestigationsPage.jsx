import { getApiErrorMessage } from '../../utils/apiErrorMessage';
import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ClipboardList, Clock3, RefreshCw, ShieldCheck } from 'lucide-react';
import {
  addAssignedRefundInvestigationNote,
  getAssignedRefundInvestigationEvents,
  getAssignedRefundInvestigations,
  startAssignedRefundInvestigation,
} from '../../api/technicianRefundInvestigationApi';

const dateLabel = (value) => value ? new Date(value).toLocaleString() : '—';
const errorLabel = (error) => getApiErrorMessage(error, 'We could not complete that action. Please try again.');

export default function TechnicianRefundInvestigationsPage() {
  const [selectedId, setSelectedId] = useState(null);
  const [note, setNote] = useState('');
  const [error, setError] = useState('');
  const queryClient = useQueryClient();
  const listQuery = useQuery({ queryKey: ['technician-refund-investigations'], queryFn: () => getAssignedRefundInvestigations({ page: 0, size: 50 }) });
  const selected = (listQuery.data?.content ?? []).find((item) => item.id === selectedId);
  const eventsQuery = useQuery({ queryKey: ['technician-refund-events', selectedId], queryFn: () => getAssignedRefundInvestigationEvents(selectedId), enabled: selectedId !== null });
  const refresh = async () => {
    await queryClient.invalidateQueries({ queryKey: ['technician-refund-investigations'] });
    await queryClient.invalidateQueries({ queryKey: ['technician-refund-events', selectedId] });
  };
  const startMutation = useMutation({ mutationFn: startAssignedRefundInvestigation, onSuccess: refresh, onError: (err) => setError(errorLabel(err)) });
  const noteMutation = useMutation({ mutationFn: ({ id, value }) => addAssignedRefundInvestigationNote(id, value), onSuccess: async () => { setNote(''); setError(''); await refresh(); }, onError: (err) => setError(errorLabel(err)) });

  return <main className="mx-auto max-w-6xl px-4 py-8 sm:py-12">
    <div className="mb-7 flex items-center gap-3"><span className="flex size-12 items-center justify-center rounded-xl bg-brand-orange/10 text-brand-orange"><ShieldCheck size={24} /></span><div><p className="text-sm font-semibold text-brand-orange">Technician workspace</p><h1 className="text-2xl font-bold text-brand-dark">Assigned refund investigations</h1><p className="mt-1 text-sm text-brand-muted">Only investigations assigned to your technician account appear here.</p></div></div>
    {listQuery.isError && <p role="alert" className="mb-4 rounded-lg bg-red-50 p-3 text-sm text-red-700">{errorLabel(listQuery.error)}</p>}
    {listQuery.isLoading ? <p className="py-16 text-center text-sm text-brand-muted">Loading assigned work…</p> : (listQuery.data?.content ?? []).length === 0 ? <section className="rounded-xl border border-dashed border-brand-border px-6 py-16 text-center"><ClipboardList size={30} className="mx-auto text-brand-muted" /><h2 className="mt-3 font-semibold text-brand-dark">No assigned investigations</h2><p className="mt-1 text-sm text-brand-muted">New assignments will appear here and in your notifications.</p></section> : <div className="grid gap-5 lg:grid-cols-[minmax(0,1fr)_minmax(0,1fr)]">
      <section className="space-y-3">{listQuery.data.content.map((item) => <button key={item.id} type="button" onClick={() => { setSelectedId(item.id); setError(''); setNote(''); }} className={`w-full rounded-xl border p-4 text-left transition ${selectedId === item.id ? 'border-brand-orange bg-brand-orange/5' : 'border-brand-border bg-brand-background hover:bg-brand-surface'}`}><div className="flex items-start justify-between gap-3"><div><p className="font-semibold text-brand-dark">Refund {item.refundTranId}</p><p className="mt-1 text-xs text-brand-muted">Order {item.orderNumber || '—'}</p></div><span className="rounded-full bg-brand-surface px-2.5 py-1 text-xs font-semibold text-brand-dark">{item.status.replaceAll('_', ' ')}</span></div><p className="mt-3 line-clamp-2 text-sm text-brand-muted">{item.reason}</p><p className="mt-3 text-xs text-brand-muted">Assigned {dateLabel(item.updatedAt)}</p></button>)}</section>
      <section className="min-w-0 rounded-xl border border-brand-border bg-brand-background p-4 sm:p-5">{selected ? <><div className="flex flex-wrap items-start justify-between gap-3"><div><h2 className="text-lg font-bold text-brand-dark">Investigation #{selected.id}</h2><p className="mt-1 text-sm text-brand-muted">Refund {selected.refundTranId} · Order {selected.orderNumber}</p></div>{selected.status === 'OPEN' && <button type="button" disabled={startMutation.isPending} onClick={() => { setError(''); startMutation.mutate(selected.id); }} className="rounded-lg bg-brand-orange px-3 py-2 text-sm font-semibold text-white disabled:opacity-50">{startMutation.isPending ? 'Updating…' : 'Start review'}</button>}</div><div className="mt-4 space-y-2 border-y border-brand-border py-4 text-sm"><p><span className="text-brand-muted">Reason:</span> {selected.reason}</p><p><span className="text-brand-muted">Opened by:</span> {selected.openedByEmail}</p><p><span className="text-brand-muted">Created:</span> {dateLabel(selected.createdAt)}</p></div>
        <section className="mt-5"><div className="flex items-center gap-2"><Clock3 size={17} className="text-brand-orange" /><h3 className="font-semibold text-brand-dark">Activity history</h3></div>{eventsQuery.isLoading ? <p className="py-5 text-sm text-brand-muted">Loading events…</p> : eventsQuery.isError ? <p role="alert" className="py-5 text-sm text-red-700">{errorLabel(eventsQuery.error)}</p> : <div className="mt-3 space-y-4">{(eventsQuery.data ?? []).map((event) => <article key={event.id} className="border-l-2 border-brand-border pl-3"><p className="text-sm font-semibold text-brand-dark">{event.eventType.replaceAll('_', ' ')}</p>{event.note && <p className="mt-1 whitespace-pre-wrap text-sm text-brand-muted">{event.note}</p>}<p className="mt-1 text-xs text-brand-muted">{event.actorEmail} · {dateLabel(event.createdAt)}</p></article>)}</div>}</section>
        {selected.status !== 'CLOSED' && <form className="mt-5 border-t border-brand-border pt-4" onSubmit={(event) => { event.preventDefault(); const value = note.trim(); if (!value) return; noteMutation.mutate({ id: selected.id, value }); }}><label htmlFor="technician-investigation-note" className="block text-sm font-semibold text-brand-dark">Add investigation note</label><textarea id="technician-investigation-note" value={note} onChange={(event) => setNote(event.target.value)} maxLength={1000} rows={3} className="mt-2 w-full rounded-lg border border-brand-border bg-brand-background p-3 text-sm" placeholder="Record your findings…" /><div className="mt-2 flex items-center justify-between"><span className="text-xs text-brand-muted">{note.length}/1000</span><button type="submit" disabled={!note.trim() || noteMutation.isPending} className="rounded-lg bg-brand-orange px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">{noteMutation.isPending ? 'Saving…' : 'Add note'}</button></div></form>}
        {error && <p role="alert" className="mt-4 rounded-lg bg-red-50 p-3 text-sm text-red-700">{error}</p>}
      </> : <div className="flex min-h-64 flex-col items-center justify-center text-center text-sm text-brand-muted"><ClipboardList size={28} /><p className="mt-3">Select an assigned investigation to review.</p></div>}</section>
    </div>}
    <button type="button" onClick={() => listQuery.refetch()} disabled={listQuery.isFetching} className="mt-5 inline-flex items-center gap-2 rounded-lg border border-brand-border px-3 py-2 text-sm font-semibold text-brand-dark disabled:opacity-50"><RefreshCw size={15} className={listQuery.isFetching ? 'animate-spin' : ''} /> Refresh assignments</button>
  </main>;
}
