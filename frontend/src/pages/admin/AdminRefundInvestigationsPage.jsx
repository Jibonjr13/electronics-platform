import { getApiErrorMessage } from '../../utils/apiErrorMessage';
import CustomSelect from '../../components/ui/CustomSelect';
import axiosClient from '../../api/axiosClient';

import { useState } from 'react';
import {
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query';

import {
  AlertCircle,
  CheckCircle2,
  Clock3,
  FileText,
  RefreshCw,
  ShieldAlert,
  X,
} from 'lucide-react';

import {
  addRefundInvestigationNote,
  assignRefundInvestigationTechnician,
  getRefundInvestigationEvents,
  getRefundInvestigations,
  updateRefundInvestigationStatus,
} from '../../api/adminRefundInvestigationApi';

const PAGE_SIZE = 10;

const STATUS_OPTIONS = [
  'OPEN',
  'UNDER_REVIEW',
  'CLOSED',
];

const STATUS_STYLES = {
  OPEN: 'bg-blue-50 text-blue-700 ring-blue-200',
  UNDER_REVIEW: 'bg-amber-50 text-amber-700 ring-amber-200',
  CLOSED: 'bg-green-50 text-green-700 ring-green-200',
};

const formatDate = (value) => {
  if (!value) return '—';

  const date = new Date(value);

  if (Number.isNaN(date.getTime())) return '—';

  return new Intl.DateTimeFormat('en-BD', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date);
};

const getErrorMessage = (error) =>
  getApiErrorMessage(error, 'We could not complete that action. Please try again.');

function StatusBadge({ status }) {
  return (
    <span
      className={`inline-flex items-center rounded-full px-3 py-1 text-xs font-semibold ring-1 ring-inset ${
        STATUS_STYLES[status] ||
        'bg-gray-50 text-gray-700 ring-gray-200'
      }`}
    >
      {status?.replaceAll('_', ' ') || 'UNKNOWN'}
    </span>
  );
}

function DetailRow({ label, children }) {
  return (
    <div className="flex flex-col gap-1 border-b border-brand-border py-3 last:border-0 sm:flex-row sm:items-start sm:justify-between">
      <span className="text-sm text-brand-muted">
        {label}
      </span>

      <span className="break-all text-sm font-medium text-brand-dark sm:max-w-[65%] sm:text-right">
        {children || '—'}
      </span>
    </div>
  );
}

function AdminRefundInvestigationsPage() {
  const queryClient = useQueryClient();

  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [selectedId, setSelectedId] = useState(null);
  const [note, setNote] = useState('');
  const [actionError, setActionError] = useState('');
  const [technicianId, setTechnicianId] = useState('');

  const investigationsQuery = useQuery({
    queryKey: [
      'admin-refund-investigations',
      statusFilter,
      page,
    ],
    queryFn: () =>
      getRefundInvestigations({
        status: statusFilter || undefined,
        page,
        size: PAGE_SIZE,
      }),
  });

  const investigations =
    investigationsQuery.data?.content ?? [];

  const totalPages =
    investigationsQuery.data?.totalPages ?? 0;

  const totalElements =
    investigationsQuery.data?.totalElements ?? 0;

  const selectedInvestigation = investigations.find(
    (item) => item.id === selectedId,
  );

  const techniciansQuery = useQuery({
    queryKey: ['admin-active-technicians'],
    queryFn: async () => {
      const { data } = await axiosClient.get('/admin/users', { params: { role: 'TECHNICIAN', status: 'ACTIVE', page: 0, size: 100 } });
      return data.content ?? [];
    },
    staleTime: 60_000,
  });

  const eventsQuery = useQuery({
    queryKey: [
      'admin-refund-investigation-events',
      selectedId,
    ],
    queryFn: () =>
      getRefundInvestigationEvents(selectedId),
    enabled: selectedId !== null,
  });

  const invalidateInvestigations = () =>
    queryClient.invalidateQueries({
      queryKey: ['admin-refund-investigations'],
    });

  const invalidateEvents = () =>
    queryClient.invalidateQueries({
      queryKey: [
        'admin-refund-investigation-events',
        selectedId,
      ],
    });

  const statusMutation = useMutation({
    mutationFn: ({ investigationId, status }) =>
      updateRefundInvestigationStatus(
        investigationId,
        status,
      ),

    onSuccess: async () => {
      setActionError('');
      await invalidateInvestigations();
      await invalidateEvents();
    },

    onError: (error) => {
      setActionError(getErrorMessage(error));
    },
  });

  const assignmentMutation = useMutation({
    mutationFn: ({ investigationId, assigneeId }) => assignRefundInvestigationTechnician(investigationId, assigneeId),
    onSuccess: async () => { setActionError(''); setTechnicianId(''); await invalidateInvestigations(); },
    onError: (error) => setActionError(getErrorMessage(error)),
  });

  const noteMutation = useMutation({
    mutationFn: ({ investigationId, note }) =>
      addRefundInvestigationNote(
        investigationId,
        note,
      ),

    onSuccess: async () => {
      setNote('');
      setActionError('');
      await invalidateEvents();
    },

    onError: (error) => {
      setActionError(getErrorMessage(error));
    },
  });

  const handleStatusChange = (event) => {
    const nextStatus = event.target.value;

    if (!selectedInvestigation || !nextStatus) return;

    setActionError('');

    statusMutation.mutate({
      investigationId: selectedInvestigation.id,
      status: nextStatus,
    });
  };

  const handleAddNote = (event) => {
    event.preventDefault();

    if (!selectedInvestigation) return;

    const trimmedNote = note.trim();

    if (!trimmedNote) {
      setActionError('Please enter a note.');
      return;
    }

    if (trimmedNote.length > 1000) {
      setActionError('Note cannot exceed 1000 characters.');
      return;
    }

    setActionError('');

    noteMutation.mutate({
      investigationId: selectedInvestigation.id,
      note: trimmedNote,
    });
  };

  const handleFilterChange = (value) => {
    setStatusFilter(value);
    setPage(0);
  };

  const handleSelectInvestigation = (investigation) => {
    setSelectedId(investigation.id);
    setNote('');
    setActionError('');
  };

  const handleCloseDetails = () => {
    setSelectedId(null);
    setNote('');
    setActionError('');
  };

  return (
    <div className="space-y-6">

      {/* Page heading */}

      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <div className="flex items-center gap-2">
            <ShieldAlert
              size={24}
              className="text-brand-orange"
            />

            <h1 className="text-2xl font-bold text-brand-dark">
              Refund Investigations
            </h1>
          </div>

          <p className="mt-1 text-sm text-brand-muted">
            Review unresolved refund transactions and manage investigations.
          </p>
        </div>

        <button
          type="button"
          onClick={() => {
            investigationsQuery.refetch();

            if (selectedId !== null) {
              eventsQuery.refetch();
            }
          }}
          disabled={investigationsQuery.isFetching}
          className="inline-flex items-center justify-center gap-2 rounded-lg border border-brand-border bg-white px-4 py-2.5 text-sm font-semibold text-brand-dark transition hover:bg-brand-surface disabled:opacity-50"
        >
          <RefreshCw
            size={16}
            className={
              investigationsQuery.isFetching
                ? 'animate-spin'
                : ''
            }
          />
          Refresh
        </button>
      </div>

      {/* Filter and result count */}

      <section className="flex flex-col gap-4 rounded-xl border border-brand-border bg-white p-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-sm font-semibold text-brand-dark">
            Investigation records
          </p>

          <p className="mt-1 text-xs text-brand-muted">
            {totalElements} total records
          </p>
        </div>

        <div className="flex items-center gap-3">
          <label
            htmlFor="investigation-status"
            className="text-sm font-medium text-brand-muted"
          >
            Status
          </label>

          <CustomSelect
            id="investigation-status"
            value={statusFilter ?? ''}
            onChange={(event) =>
              handleFilterChange(event.target.value)
            }
            className="min-w-40 rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none focus:border-brand-orange focus:ring-2 focus:ring-orange-100"
          >
            <option value="">All statuses</option>

            {STATUS_OPTIONS.map((status) => (
              <option key={status} value={status}>
                {status.replaceAll('_', ' ')}
              </option>
            ))}
          </CustomSelect>
        </div>
      </section>

      {/* List error */}

      {investigationsQuery.isError && (
        <div className="flex items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <AlertCircle size={19} className="mt-0.5 shrink-0" />

          <div>
            <p className="font-semibold">
              Unable to load investigations
            </p>

            <p className="mt-1">
              {getErrorMessage(investigationsQuery.error)}
            </p>
          </div>
        </div>
      )}

      {/* Investigation table */}

      <section className="overflow-hidden rounded-xl border border-brand-border bg-white">

        {investigationsQuery.isLoading ? (
          <div className="flex min-h-64 items-center justify-center gap-3 text-sm text-brand-muted">
            <RefreshCw
              size={19}
              className="animate-spin"
            />
            Loading investigations...
          </div>
        ) : investigations.length === 0 ? (
          <div className="flex min-h-64 flex-col items-center justify-center px-4 text-center">
            <div className="flex size-14 items-center justify-center rounded-full bg-brand-surface">
              <CheckCircle2
                size={26}
                className="text-brand-muted"
              />
            </div>

            <h3 className="mt-4 font-semibold text-brand-dark">
              No investigations found
            </h3>

            <p className="mt-1 max-w-sm text-sm text-brand-muted">
              There are no refund investigations matching the selected status.
            </p>
          </div>
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="w-full min-w-212.5 text-left">
                <thead className="border-b border-brand-border bg-brand-surface">
                  <tr>
                    <th className="px-5 py-4 text-xs font-bold uppercase tracking-wide text-brand-muted">
                      Refund
                    </th>

                    <th className="px-5 py-4 text-xs font-bold uppercase tracking-wide text-brand-muted">
                      Order
                    </th>

                    <th className="px-5 py-4 text-xs font-bold uppercase tracking-wide text-brand-muted">
                      Reason
                    </th>

                    <th className="px-5 py-4 text-xs font-bold uppercase tracking-wide text-brand-muted">
                      Status
                    </th>

                    <th className="px-5 py-4 text-xs font-bold uppercase tracking-wide text-brand-muted">
                      Opened
                    </th>

                    <th className="px-5 py-4 text-right text-xs font-bold uppercase tracking-wide text-brand-muted">
                      Action
                    </th>
                  </tr>
                </thead>

                <tbody className="divide-y divide-brand-border">
                  {investigations.map((investigation) => (
                    <tr
                      key={investigation.id}
                      className={`transition hover:bg-brand-surface/60 ${
                        selectedId === investigation.id
                          ? 'bg-orange-50/50'
                          : ''
                      }`}
                    >
                      <td className="px-5 py-4">
                        <p className="text-sm font-semibold text-brand-dark">
                          {investigation.refundTranId}
                        </p>

                        <p className="mt-1 text-xs text-brand-muted">
                          ID: {investigation.id}
                        </p>
                      </td>

                      <td className="px-5 py-4">
                        <span className="text-sm font-medium text-brand-dark">
                          {investigation.orderNumber || '—'}
                        </span>
                      </td>

                      <td className="max-w-64 px-5 py-4">
                        <p className="line-clamp-2 text-sm text-brand-muted">
                          {investigation.reason || '—'}
                        </p>
                      </td>

                      <td className="px-5 py-4">
                        <StatusBadge
                          status={investigation.status}
                        />
                      </td>

                      <td className="px-5 py-4 text-sm text-brand-muted">
                        {formatDate(investigation.createdAt)}
                      </td>

                      <td className="px-5 py-4 text-right">
                        <button
                          type="button"
                          onClick={() =>
                            handleSelectInvestigation(
                              investigation,
                            )
                          }
                          className="rounded-lg border border-brand-border bg-white px-3 py-2 text-xs font-semibold text-brand-dark transition hover:border-brand-orange hover:text-brand-orange"
                        >
                          View details
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* Pagination */}

            <div className="flex flex-col gap-3 border-t border-brand-border px-5 py-4 sm:flex-row sm:items-center sm:justify-between">
              <p className="text-xs text-brand-muted">
                Page {page + 1} of {Math.max(totalPages, 1)}
                {' · '}
                {totalElements} records
              </p>

              <div className="flex items-center gap-2">
                <button
                  type="button"
                  disabled={page === 0}
                  onClick={() =>
                    setPage((current) => current - 1)
                  }
                  className="rounded-lg border border-brand-border px-3 py-2 text-sm font-medium text-brand-dark hover:bg-brand-surface disabled:cursor-not-allowed disabled:opacity-40"
                >
                  Previous
                </button>

                <button
                  type="button"
                  disabled={
                    totalPages === 0 ||
                    page >= totalPages - 1
                  }
                  onClick={() =>
                    setPage((current) => current + 1)
                  }
                  className="rounded-lg border border-brand-border px-3 py-2 text-sm font-medium text-brand-dark hover:bg-brand-surface disabled:cursor-not-allowed disabled:opacity-40"
                >
                  Next
                </button>
              </div>
            </div>
          </>
        )}
      </section>

      {/* Investigation details drawer */}

      {selectedId !== null && (
        <div className="fixed inset-0 z-70 flex justify-end bg-black/40">
          <button
            type="button"
            aria-label="Close investigation details"
            onClick={handleCloseDetails}
            className="absolute inset-0 cursor-default"
          />

          <aside className="relative flex h-full w-full max-w-2xl flex-col overflow-hidden bg-white shadow-2xl">
            {/* Drawer header */}

            <div className="flex shrink-0 items-center justify-between border-b border-brand-border px-5 py-4 sm:px-6">
              <div>
                <h2 className="text-lg font-bold text-brand-dark">
                  Investigation details
                </h2>

                <p className="mt-1 text-xs text-brand-muted">
                  Investigation #{selectedId}
                </p>
              </div>

              <button
                type="button"
                onClick={handleCloseDetails}
                aria-label="Close details"
                className="rounded-lg p-2 text-brand-muted hover:bg-brand-surface"
              >
                <X size={20} />
              </button>
            </div>

            {/* Drawer content */}

            <div className="min-h-0 flex-1 overflow-y-auto p-5 sm:p-6">
              {selectedInvestigation ? (
                <div className="space-y-6">

                  {/* Basic information */}

                  <section className="rounded-xl border border-brand-border p-4">
                    <div className="flex flex-wrap items-center justify-between gap-3">
                      <h3 className="font-semibold text-brand-dark">
                        Refund information
                      </h3>

                      <StatusBadge
                        status={selectedInvestigation.status}
                      />
                    </div>

                    <div className="mt-3">
                      <DetailRow label="Refund transaction">
                        {selectedInvestigation.refundTranId}
                      </DetailRow>

                      <DetailRow label="Order number">
                        {selectedInvestigation.orderNumber}
                      </DetailRow>

                      <DetailRow label="Payment transaction ID">
                        {selectedInvestigation.paymentTransactionId}
                      </DetailRow>

                      <DetailRow label="Investigation reason">
                        {selectedInvestigation.reason}
                      </DetailRow>

                      <DetailRow label="Opened by">
                        {selectedInvestigation.openedByEmail}
                      </DetailRow>

                      <DetailRow label="Assigned to">
                        {selectedInvestigation.assignedToEmail}
                      </DetailRow>

                      <DetailRow label="Created">
                        {formatDate(selectedInvestigation.createdAt)}
                      </DetailRow>

                      <DetailRow label="Last updated">
                        {formatDate(selectedInvestigation.updatedAt)}
                      </DetailRow>

                      <DetailRow label="Closed at">
                        {formatDate(selectedInvestigation.closedAt)}
                      </DetailRow>
                    </div>
                  </section>

                  {/* Status management */}

                  <section className="rounded-xl border border-brand-border p-4">
                    <h3 className="font-semibold text-brand-dark">
                      Investigation status
                    </h3>

                    <p className="mt-1 text-xs text-brand-muted">
                      Update the investigation workflow status.
                    </p>

                    <div className="mt-4">
                      <CustomSelect id="adminrefundinvestigationspage-status-1" name="adminrefundinvestigationspage_status_1"
                        value={selectedInvestigation.status ?? ''}
                        onChange={handleStatusChange}
                        disabled={
                          selectedInvestigation.status === 'CLOSED' ||
                          statusMutation.isPending
                        }
                        className="w-full rounded-lg border border-brand-border bg-white px-3 py-3 text-sm text-brand-dark outline-none focus:border-brand-orange focus:ring-2 focus:ring-orange-100 disabled:cursor-not-allowed disabled:bg-brand-surface disabled:opacity-70"
                      >
                        {STATUS_OPTIONS.map((status) => (
                          <option
                            key={status}
                            value={status}
                          >
                            {status.replaceAll('_', ' ')}
                          </option>
                        ))}
                      </CustomSelect>

                      {statusMutation.isPending && (
                        <p className="mt-2 text-xs text-brand-muted">
                          Updating status...
                        </p>
                      )}

                      {selectedInvestigation.status === 'CLOSED' && (
                        <p className="mt-2 text-xs text-green-700">
                          This investigation is closed and cannot be modified.
                        </p>
                      )}
                    </div>
                  </section>

                  {/* Technician assignment */}
                  <section className="rounded-xl border border-brand-border p-4">
                    <h3 className="font-semibold text-brand-dark">Technician responsibility</h3>
                    <p className="mt-1 text-xs text-brand-muted">Assign this open investigation to an active technician. The assigned technician receives an in-app and email notification.</p>
                    <div className="mt-3 flex flex-col gap-2 sm:flex-row">
                      <CustomSelect id="refund-investigation-technician" value={technicianId} onChange={(event) => setTechnicianId(event.target.value)} disabled={selectedInvestigation.status === 'CLOSED' || techniciansQuery.isLoading} className="min-w-0 flex-1 rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm">
                        <option value="">Select active technician</option>
                        {(techniciansQuery.data ?? []).map((technician) => <option key={technician.id} value={technician.id}>{technician.name} ({technician.email})</option>)}
                      </CustomSelect>
                      <button type="button" disabled={!technicianId || selectedInvestigation.status === 'CLOSED' || assignmentMutation.isPending} onClick={() => assignmentMutation.mutate({ investigationId: selectedInvestigation.id, assigneeId: Number(technicianId) })} className="rounded-lg bg-brand-orange px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-50">{assignmentMutation.isPending ? 'Assigning…' : 'Assign technician'}</button>
                    </div>
                    {techniciansQuery.isError && <p role="alert" className="mt-2 text-xs text-red-700">Unable to load active technicians.</p>}
                  </section>

                  {/* Add note */}

                  <section className="rounded-xl border border-brand-border p-4">
                    <div className="flex items-center gap-2">
                      <FileText
                        size={18}
                        className="text-brand-orange"
                      />

                      <h3 className="font-semibold text-brand-dark">
                        Investigation notes
                      </h3>
                    </div>

                    <form
                      onSubmit={handleAddNote}
                      className="mt-4 space-y-3"
                    >
                      <textarea id="adminrefundinvestigationspage-write_an_investigation_note-2" name="adminrefundinvestigationspage_write_an_investigation_note_2"
                        value={note ?? ''}
                        onChange={(event) =>
                          setNote(event.target.value)
                        }
                        rows={4}
                        maxLength={1000}
                        disabled={
                          selectedInvestigation.status === 'CLOSED' ||
                          noteMutation.isPending
                        }
                        placeholder="Write an investigation note..."
                        className="w-full resize-y rounded-lg border border-brand-border px-3 py-3 text-sm text-brand-dark outline-none placeholder:text-brand-muted focus:border-brand-orange focus:ring-2 focus:ring-orange-100 disabled:cursor-not-allowed disabled:bg-brand-surface"
                      />

                      <div className="flex items-center justify-between gap-3">
                        <span className="text-xs text-brand-muted">
                          {note.length}/1000 characters
                        </span>

                        <button
                          type="submit"
                          disabled={
                            !note.trim() ||
                            selectedInvestigation.status === 'CLOSED' ||
                            noteMutation.isPending
                          }
                          className="rounded-lg bg-brand-orange px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-50"
                        >
                          {noteMutation.isPending
                            ? 'Saving...'
                            : 'Add note'}
                        </button>
                      </div>
                    </form>
                  </section>

                  {/* Event history */}

                  <section className="rounded-xl border border-brand-border p-4">
                    <div className="flex items-center gap-2">
                      <Clock3
                        size={18}
                        className="text-brand-orange"
                      />

                      <h3 className="font-semibold text-brand-dark">
                        Event history
                      </h3>
                    </div>

                    {eventsQuery.isLoading ? (
                      <div className="flex items-center gap-2 py-6 text-sm text-brand-muted">
                        <RefreshCw
                          size={16}
                          className="animate-spin"
                        />
                        Loading event history...
                      </div>
                    ) : eventsQuery.isError ? (
                      <div className="mt-4 rounded-lg bg-red-50 p-3 text-sm text-red-700">
                        {getErrorMessage(eventsQuery.error)}
                      </div>
                    ) : !eventsQuery.data?.length ? (
                      <p className="py-6 text-sm text-brand-muted">
                        No events available.
                      </p>
                    ) : (
                      <div className="mt-5 space-y-5">
                        {eventsQuery.data.map((event) => (
                          <div
                            key={event.id}
                            className="relative border-l-2 border-brand-border pl-4"
                          >
                            <span className="absolute -left-5px top-1 size-2 rounded-full bg-brand-orange" />

                            <p className="text-sm font-semibold text-brand-dark">
                              {event.eventType?.replaceAll('_', ' ') || 'Event'}
                            </p>

                            {event.note && (
                              <p className="mt-1 whitespace-pre-wrap text-sm text-brand-muted">
                                {event.note}
                              </p>
                            )}

                            <p className="mt-2 text-xs text-brand-muted">
                              {event.actorEmail || 'System'}
                              {' · '}
                              {formatDate(event.createdAt)}
                            </p>
                          </div>
                        ))}
                      </div>
                    )}
                  </section>

                </div>
              ) : (
                <div className="flex min-h-48 items-center justify-center text-sm text-brand-muted">
                  <RefreshCw
                    size={18}
                    className="mr-2 animate-spin"
                  />
                  Loading investigation details...
                </div>
              )}

              {/* Action error */}

              {actionError && (
                <div className="mt-5 flex items-start gap-2 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
                  <AlertCircle
                    size={17}
                    className="mt-0.5 shrink-0"
                  />

                  <p>{actionError}</p>
                </div>
              )}
            </div>
          </aside>
        </div>
      )}
    </div>
  );
}

export default AdminRefundInvestigationsPage;
