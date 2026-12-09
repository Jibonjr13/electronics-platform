
import { getApiErrorMessage } from '../../utils/apiErrorMessage';
import { useFeedback } from '../../components/feedback/FeedbackProvider';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { CheckCircle2, RefreshCw, ShieldAlert, XCircle } from 'lucide-react';
import axiosClient from '../../api/axiosClient';

async function loadRequests() {
  const { data } = await axiosClient.get(
    '/admin/account-deletion-requests'
  );
  return data;
}

export default function AdminAccountDeletionRequestsPage() {
  const { confirm, toast } = useFeedback();
  const queryClient = useQueryClient();

  const {
    data = [],
    isLoading,
    isError,
  } = useQuery({
    queryKey: ['admin-account-deletion-requests'],
    queryFn: loadRequests,
  });

  const mutation = useMutation({
    mutationFn: async ({ id, action }) => {
      const { data } = await axiosClient.post(
        `/admin/account-deletion-requests/${id}/${action}`
      );
      return data;
    },

    onSuccess: (_, variables) => {
      toast(
        variables.action === 'complete'
          ? 'Account deletion completed successfully.'
          : 'Deletion request rejected. Account reactivated.',
        { type: 'success' }
      );

      queryClient.invalidateQueries({
        queryKey: ['admin-account-deletion-requests'],
      });
    },

    onError: (error) => {
      toast(
        getApiErrorMessage(
          error,
          'Could not update the deletion request.'
        ),
        { type: 'error' }
      );
    },
  });

  const handleReject = async (request) => {
    const confirmed = await confirm({
      title: 'Reject deletion request?',
      message: 'The account will be reactivated.',
      confirmLabel: 'Reject request',
    });

    if (confirmed) {
      mutation.mutate({
        id: request.id,
        action: 'reject',
      });
    }
  };

  const handleComplete = async (request) => {
    const confirmed = await confirm({
      title: 'Complete account deletion?',
      message:
        'The account identity and saved address details will be anonymized. Historical order and payment snapshots will be retained.',
      confirmLabel: 'Complete deletion',
      destructive: true,
    });

    if (confirmed) {
      mutation.mutate({
        id: request.id,
        action: 'complete',
      });
    }
  };

  return (
    <main className="mx-auto max-w-7xl px-4 py-8 sm:px-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <p className="text-sm font-semibold text-orange-600">
            Management
          </p>

          <h1 className="mt-1 text-2xl font-bold text-slate-900">
            Account deletion requests
          </h1>

          <p className="mt-1 text-sm text-slate-500">
            Review requests while preserving legally required order and payment records.
          </p>
        </div>

        <button
          type="button"
          disabled={isLoading}
          onClick={() =>
            queryClient.invalidateQueries({
              queryKey: ['admin-account-deletion-requests'],
            })
          }
          className="inline-flex items-center gap-2 rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold disabled:opacity-50"
        >
          <RefreshCw size={15} />
          Refresh
        </button>
      </div>

      {isLoading ? (
        <p className="py-16 text-center text-sm text-slate-500">
          Loading requests…
        </p>
      ) : isError ? (
        <p role="alert" className="py-16 text-center text-sm text-red-600">
          Could not load deletion requests.
        </p>
      ) : data.length === 0 ? (
        <div className="mt-8 rounded-xl border border-dashed border-slate-300 p-12 text-center">
          <ShieldAlert size={28} className="mx-auto text-slate-400" />

          <p className="mt-3 font-semibold text-slate-800">
            No pending deletion requests
          </p>
        </div>
      ) : (
        <div className="mt-7 overflow-x-auto rounded-xl border border-slate-200 bg-white">
          <table className="min-w-full divide-y divide-slate-200 text-sm">
            <thead className="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-4 py-3">Account</th>
                <th className="px-4 py-3">Requested</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Review</th>
              </tr>
            </thead>

            <tbody className="divide-y divide-slate-100">
              {data.map((request) => (
                <tr key={request.id}>
                  <td className="px-4 py-4">
                    <p className="font-semibold text-slate-900">
                      {request.name}
                    </p>

                    <p className="mt-1 text-xs text-slate-500">
                      {request.email} · User #{request.userId}
                    </p>
                  </td>

                  <td className="whitespace-nowrap px-4 py-4 text-slate-600">
                    {new Date(request.requestedAt).toLocaleString()}
                  </td>

                  <td className="px-4 py-4">
                    <span className="rounded-full bg-amber-50 px-2.5 py-1 text-xs font-semibold text-amber-700">
                      Pending
                    </span>
                  </td>

                  <td className="px-4 py-4">
                    <div className="flex justify-end gap-2">
                      <button
                        type="button"
                        disabled={mutation.isPending}
                        onClick={() => handleReject(request)}
                        className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700 disabled:opacity-50"
                      >
                        <XCircle size={14} />
                        Reject
                      </button>

                      <button
                        type="button"
                        disabled={mutation.isPending}
                        onClick={() => handleComplete(request)}
                        className="inline-flex items-center gap-1 rounded-lg bg-red-700 px-3 py-2 text-xs font-semibold text-white disabled:opacity-50"
                      >
                        <CheckCircle2 size={14} />
                        {mutation.isPending &&
                        mutation.variables?.id === request.id
                          ? 'Processing…'
                          : 'Complete deletion'}
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </main>
  );
}
