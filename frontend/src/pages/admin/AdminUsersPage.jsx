import CustomSelect from '../../components/ui/CustomSelect';

import { useState } from 'react';
import {
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query';
import {
  AlertCircle,
  ChevronLeft,
  ChevronRight,
  Clock,
  Eye,
  LoaderCircle,
  RefreshCw,
  Search,
  Shield,
  UserRound,
  X,
} from 'lucide-react';

import {
  getAdminUsers,
  getAdminUserDetails,
  grantAdminUserRole,
  revokeAdminUserRole,
  updateAdminUserStatus,
  getAdminUserAuditLogs,
} from '../../api/adminUserApi';
import { useAuth } from '../../context/useAuth';

const PAGE_SIZE = 20;
const AUDIT_PAGE_SIZE = 10;

const STATUS_OPTIONS = [
  { value: 'ACTIVE', label: 'Active' },
  { value: 'BLOCKED', label: 'Blocked' },
  { value: 'DISABLED', label: 'Disabled' },
];

const ROLE_OPTIONS = [
  { value: 'CUSTOMER', label: 'Customer' },
  { value: 'ADMIN', label: 'Admin' },
  { value: 'TECHNICIAN', label: 'Technician' },
];

function formatDate(value) {
  if (!value) return '—';

  const date = new Date(value);

  if (Number.isNaN(date.getTime())) return '—';

  return new Intl.DateTimeFormat('en-BD', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(date);
}

function getStatusStyle(status) {
  const styles = {
    ACTIVE: 'bg-emerald-50 text-emerald-700',
    BLOCKED: 'bg-red-50 text-red-700',
    DISABLED: 'bg-gray-100 text-gray-600',
    PENDING_VERIFICATION: 'bg-amber-50 text-amber-700',
  };

  return styles[status] || 'bg-gray-100 text-gray-600';
}

function getRoleStyle(role) {
  const styles = {
    ADMIN: 'bg-violet-50 text-violet-700',
    TECHNICIAN: 'bg-blue-50 text-blue-700',
    CUSTOMER: 'bg-gray-100 text-gray-600',
  };

  return styles[role] || 'bg-gray-100 text-gray-600';
}

function getErrorMessage(error) {
  return getApiErrorMessage(error, 'We could not complete that action. Please try again.');
}

function getAuditActionLabel(action) {
  const labels = {
    ROLE_GRANTED: 'Role granted',
    ROLE_REVOKED: 'Role revoked',
    ACCOUNT_STATUS_CHANGED: 'Account status changed',
  };

  return labels[action] || action?.replaceAll('_', ' ') || 'Unknown action';
}

function AdminUsersPage() {
  const queryClient = useQueryClient();
  const { user } = useAuth();

  const [page, setPage] = useState(0);
  const [keywordInput, setKeywordInput] = useState('');
  const [filters, setFilters] = useState({
    keyword: '',
    status: '',
    role: '',
  });

  const [selectedUserId, setSelectedUserId] = useState(null);
  const [auditPage, setAuditPage] = useState(0);

  const [actionModal, setActionModal] = useState(null);
  const [actionRole, setActionRole] = useState('TECHNICIAN');
  const [actionStatus, setActionStatus] = useState('ACTIVE');
  const [actionReason, setActionReason] = useState('');

  const usersQuery = useQuery({
    queryKey: ['admin-users', filters, page],
    queryFn: () =>
      getAdminUsers({
        ...filters,
        page,
        size: PAGE_SIZE,
      }),
    placeholderData: (previousData) => previousData,
  });

  const detailsQuery = useQuery({
    queryKey: ['admin-user-details', selectedUserId],
    queryFn: () => getAdminUserDetails(selectedUserId),
    enabled: selectedUserId !== null,
  });

  const auditQuery = useQuery({
    queryKey: ['admin-user-audit', selectedUserId, auditPage],
    queryFn: () =>
      getAdminUserAuditLogs(
        selectedUserId,
        auditPage,
        AUDIT_PAGE_SIZE,
      ),
    enabled: selectedUserId !== null,
  });

  const actionMutation = useMutation({
    mutationFn: async () => {
      const reason = actionReason.trim();

      if (!reason) {
        throw new Error('A reason is required.');
      }

      if (actionModal.type === 'GRANT_ROLE') {
        return grantAdminUserRole(selectedUserId, {
          roleName: actionRole,
          reason,
        });
      }

      if (actionModal.type === 'REVOKE_ROLE') {
        return revokeAdminUserRole(
          selectedUserId,
          actionRole,
          reason,
        );
      }

      if (actionModal.type === 'CHANGE_STATUS') {
        return updateAdminUserStatus(selectedUserId, {
          status: actionStatus,
          reason,
        });
      }

      throw new Error('Invalid action.');
    },

    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({
          queryKey: ['admin-users'],
        }),
        queryClient.invalidateQueries({
          queryKey: ['admin-user-details', selectedUserId],
        }),
        queryClient.invalidateQueries({
          queryKey: ['admin-user-audit', selectedUserId],
        }),
        queryClient.invalidateQueries({
          queryKey: ['admin-user-audit-logs'],
        }),
      ]);

      setActionModal(null);
      setActionReason('');
    },
  });

  const users = usersQuery.data?.content ?? [];
  const totalPages = usersQuery.data?.totalPages ?? 0;
  const totalElements = usersQuery.data?.totalElements ?? 0;

  const selectedUser = detailsQuery.data;
  const currentUserId = user?.id;

  const isOwnAccount =
    selectedUser &&
    currentUserId != null &&
    String(selectedUser.id) === String(currentUserId);

  function handleSearch(event) {
    event.preventDefault();

    setPage(0);
    setFilters((current) => ({
      ...current,
      keyword: keywordInput.trim(),
    }));
  }

  function handleFilterChange(field, value) {
    setPage(0);
    setFilters((current) => ({
      ...current,
      [field]: value,
    }));
  }

  function openUserDetails(userId) {
    setSelectedUserId(userId);
    setAuditPage(0);
  }

  function closeUserDetails() {
    setSelectedUserId(null);
    setActionModal(null);
    setActionReason('');
  }

  function openActionModal(type, role = null) {
    setActionRole(role || 'TECHNICIAN');
    setActionReason('');
    actionMutation.reset();
    setActionModal({ type });
  }

  function handleActionSubmit(event) {
    event.preventDefault();
    actionMutation.mutate();
  }

  const detailRoles = selectedUser?.roles ?? [];
  const canGrantRole =
    selectedUser?.accountStatus === 'ACTIVE' &&
    Boolean(selectedUser?.emailVerifiedAt);

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <p className="text-sm font-medium text-brand-orange">
            Store management
          </p>
          <h1 className="mt-1 text-2xl font-bold tracking-tight text-brand-dark sm:text-3xl">
            User Management
          </h1>
          <p className="mt-2 text-sm text-brand-muted">
            Manage customer accounts, administrator roles and technicians.
          </p>
        </div>

        <button
          type="button"
          onClick={() => usersQuery.refetch()}
          disabled={usersQuery.isFetching}
          className="inline-flex items-center justify-center gap-2 self-start rounded-lg border border-brand-border bg-white px-4 py-2.5 text-sm font-semibold text-brand-dark transition hover:bg-brand-surface disabled:opacity-60"
        >
          <RefreshCw
            size={16}
            className={usersQuery.isFetching ? 'animate-spin' : ''}
          />
          Refresh
        </button>
      </div>

      <section className="space-y-4 rounded-xl border border-brand-border bg-white p-5">
        <form
          onSubmit={handleSearch}
          className="flex flex-col gap-3 sm:flex-row"
        >
          <div className="relative flex-1">
            <Search
              size={17}
              className="absolute left-3 top-1/2 -translate-y-1/2 text-brand-muted"
            />
            <input id="adminuserspage-search_by_name_email_or_phone-1" name="adminuserspage_search_by_name_email_or_phone_1"
              type="search"
              value={keywordInput ?? ''}
              onChange={(event) => setKeywordInput(event.target.value)}
              placeholder="Search by name, email or phone..."
              className="w-full rounded-lg border border-brand-border bg-white py-2.5 pl-10 pr-3 text-sm text-brand-dark outline-none transition focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/10"
            />
          </div>

          <button
            type="submit"
            className="inline-flex items-center justify-center gap-2 rounded-lg bg-brand-dark px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-dark/90"
          >
            <Search size={16} />
            Search
          </button>
        </form>

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <div>
            <label
              htmlFor="user-status-filter"
              className="mb-1.5 block text-xs font-semibold text-brand-muted"
            >
              Account status
            </label>
            <CustomSelect
              id="user-status-filter"
              value={filters.status ?? ''}
              onChange={(event) =>
                handleFilterChange('status', event.target.value)
              }
              className="w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none focus:border-brand-orange"
            >
              <option value="">All statuses</option>
              <option value="PENDING_VERIFICATION">
                Pending verification
              </option>
              <option value="ACTIVE">Active</option>
              <option value="BLOCKED">Blocked</option>
              <option value="DISABLED">Disabled</option>
            </CustomSelect>
          </div>

          <div>
            <label
              htmlFor="user-role-filter"
              className="mb-1.5 block text-xs font-semibold text-brand-muted"
            >
              Role
            </label>
            <CustomSelect
              id="user-role-filter"
              value={filters.role ?? ''}
              onChange={(event) =>
                handleFilterChange('role', event.target.value)
              }
              className="w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none focus:border-brand-orange"
            >
              <option value="">All roles</option>
              {ROLE_OPTIONS.map((role) => (
                <option key={role.value} value={role.value}>
                  {role.label}
                </option>
              ))}
            </CustomSelect>
          </div>
        </div>
      </section>

      <section className="overflow-hidden rounded-xl border border-brand-border bg-white">
        <div className="flex flex-col gap-1 border-b border-brand-border px-5 py-4 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h2 className="font-bold text-brand-dark">All users</h2>
            <p className="mt-1 text-xs text-brand-muted">
              {totalElements.toLocaleString('en-BD')} users in total
            </p>
          </div>
          <p className="text-xs text-brand-muted">
            Showing up to {PAGE_SIZE} users per page
          </p>
        </div>

        {usersQuery.isLoading ? (
          <div className="space-y-4 p-5">
            {Array.from({ length: 6 }).map((_, index) => (
              <div
                key={index}
                className="h-12 animate-pulse rounded-lg bg-brand-surface"
              />
            ))}
          </div>
        ) : usersQuery.isError ? (
          <div className="flex flex-col items-center gap-3 px-5 py-14 text-center">
            <AlertCircle size={26} className="text-red-500" />
            <p className="text-sm text-brand-muted">
              {getErrorMessage(usersQuery.error)}
            </p>
            <button
              type="button"
              onClick={() => usersQuery.refetch()}
              className="text-sm font-semibold text-brand-orange hover:text-brand-orange-dark"
            >
              Try again
            </button>
          </div>
        ) : users.length === 0 ? (
          <div className="px-5 py-14 text-center">
            <UserRound
              size={30}
              className="mx-auto text-brand-muted"
            />
            <p className="mt-3 font-semibold text-brand-dark">
              No users found
            </p>
            <p className="mt-1 text-sm text-brand-muted">
              Try changing your search or filters.
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-240 text-left text-sm">
              <thead className="bg-brand-surface text-xs text-brand-muted">
                <tr>
                  <th className="px-5 py-3 font-semibold">User</th>
                  <th className="px-5 py-3 font-semibold">Phone</th>
                  <th className="px-5 py-3 font-semibold">Roles</th>
                  <th className="px-5 py-3 font-semibold">Status</th>
                  <th className="px-5 py-3 font-semibold">Joined</th>
                  <th className="px-5 py-3 text-right font-semibold">
                    Action
                  </th>
                </tr>
              </thead>

              <tbody className="divide-y divide-brand-border">
                {users.map((item) => (
                  <tr
                    key={item.id}
                    className="transition hover:bg-brand-surface/50"
                  >
                    <td className="px-5 py-4">
                      <p className="font-semibold text-brand-dark">
                        {item.name || 'Unnamed user'}
                      </p>
                      <p className="mt-1 text-xs text-brand-muted">
                        {item.email}
                      </p>
                    </td>

                    <td className="whitespace-nowrap px-5 py-4 text-brand-muted">
                      {item.phone || '—'}
                    </td>

                    <td className="px-5 py-4">
                      <div className="flex max-w-56 flex-wrap gap-1.5">
                        {(item.roles ?? []).map((role) => (
                          <span
                            key={role}
                            className={`rounded-full px-2 py-1 text-[10px] font-semibold ${getRoleStyle(role)}`}
                          >
                            {role}
                          </span>
                        ))}
                      </div>
                    </td>

                    <td className="whitespace-nowrap px-5 py-4">
                      <span
                        className={`rounded-full px-2.5 py-1 text-[11px] font-semibold ${getStatusStyle(item.accountStatus)}`}
                      >
                        {item.accountStatus?.replaceAll('_', ' ')}
                      </span>
                    </td>

                    <td className="whitespace-nowrap px-5 py-4 text-xs text-brand-muted">
                      {formatDate(item.createdAt)}
                    </td>

                    <td className="whitespace-nowrap px-5 py-4 text-right">
                      <button
                        type="button"
                        onClick={() => openUserDetails(item.id)}
                        className="inline-flex items-center gap-2 rounded-lg border border-brand-border px-3 py-2 text-xs font-semibold text-brand-dark transition hover:border-brand-orange hover:text-brand-orange"
                      >
                        <Eye size={15} />
                        Details
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {!usersQuery.isLoading &&
          !usersQuery.isError &&
          totalPages > 0 && (
            <div className="flex flex-col gap-3 border-t border-brand-border px-5 py-4 sm:flex-row sm:items-center sm:justify-between">
              <p className="text-xs text-brand-muted">
                Page {page + 1} of {totalPages}
              </p>

              <div className="flex items-center gap-2">
                <button
                  type="button"
                  disabled={page === 0}
                  onClick={() =>
                    setPage((current) => Math.max(0, current - 1))
                  }
                  className="inline-flex items-center gap-1 rounded-lg border border-brand-border px-3 py-2 text-sm font-medium text-brand-dark hover:bg-brand-surface disabled:cursor-not-allowed disabled:opacity-40"
                >
                  <ChevronLeft size={16} />
                  Previous
                </button>

                <button
                  type="button"
                  disabled={page + 1 >= totalPages}
                  onClick={() => setPage((current) => current + 1)}
                  className="inline-flex items-center gap-1 rounded-lg border border-brand-border px-3 py-2 text-sm font-medium text-brand-dark hover:bg-brand-surface disabled:cursor-not-allowed disabled:opacity-40"
                >
                  Next
                  <ChevronRight size={16} />
                </button>
              </div>
            </div>
          )}
      </section>

      {selectedUserId !== null && (
        <div className="fixed inset-0 z-50 flex justify-end bg-black/40">
          <button
            type="button"
            aria-label="Close user details"
            onClick={closeUserDetails}
            className="absolute inset-0 cursor-default"
          />

          <aside className="relative z-10 flex h-full w-full max-w-2xl flex-col overflow-hidden bg-white shadow-xl">
            <div className="flex items-center justify-between border-b border-brand-border px-5 py-4">
              <div>
                <h2 className="text-lg font-bold text-brand-dark">
                  User details
                </h2>
                <p className="mt-1 text-xs text-brand-muted">
                  Account information and activity history
                </p>
              </div>

              <button
                type="button"
                onClick={closeUserDetails}
                aria-label="Close"
                className="rounded-lg p-2 text-brand-muted transition hover:bg-brand-surface hover:text-brand-dark"
              >
                <X size={20} />
              </button>
            </div>

            <div className="flex-1 space-y-6 overflow-y-auto p-5">
              {detailsQuery.isLoading ? (
                <div className="flex items-center justify-center py-16">
                  <LoaderCircle
                    size={28}
                    className="animate-spin text-brand-orange"
                  />
                </div>
              ) : detailsQuery.isError ? (
                <div className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-700">
                  {getErrorMessage(detailsQuery.error)}
                </div>
              ) : selectedUser ? (
                <>
                  <section className="rounded-xl border border-brand-border p-4">
                    <div className="flex items-start gap-3">
                      <div className="flex size-11 shrink-0 items-center justify-center rounded-full bg-brand-surface text-brand-dark">
                        <UserRound size={22} />
                      </div>

                      <div className="min-w-0 flex-1">
                        <h3 className="font-bold text-brand-dark">
                          {selectedUser.name || 'Unnamed user'}
                        </h3>
                        <p className="mt-1 break-all text-sm text-brand-muted">
                          {selectedUser.email}
                        </p>
                        <p className="mt-1 text-xs text-brand-muted">
                          User ID: {selectedUser.id}
                        </p>
                      </div>
                    </div>

                    <div className="mt-5 grid grid-cols-1 gap-4 sm:grid-cols-2">
                      <div>
                        <p className="text-xs text-brand-muted">Phone</p>
                        <p className="mt-1 text-sm font-medium text-brand-dark">
                          {selectedUser.phone || 'Not provided'}
                        </p>
                      </div>

                      <div>
                        <p className="text-xs text-brand-muted">
                          Account status
                        </p>
                        <span
                          className={`mt-1 inline-flex rounded-full px-2.5 py-1 text-[11px] font-semibold ${getStatusStyle(selectedUser.accountStatus)}`}
                        >
                          {selectedUser.accountStatus?.replaceAll('_', ' ')}
                        </span>
                      </div>

                      <div>
                        <p className="text-xs text-brand-muted">
                          Email verified
                        </p>
                        <p className="mt-1 text-sm font-medium text-brand-dark">
                          {selectedUser.emailVerifiedAt
                            ? formatDate(selectedUser.emailVerifiedAt)
                            : 'Not verified'}
                        </p>
                      </div>

                      <div>
                        <p className="text-xs text-brand-muted">
                          Account created
                        </p>
                        <p className="mt-1 text-sm font-medium text-brand-dark">
                          {formatDate(selectedUser.createdAt)}
                        </p>
                      </div>

                      <div>
                        <p className="text-xs text-brand-muted">
                          Last updated
                        </p>
                        <p className="mt-1 text-sm font-medium text-brand-dark">
                          {formatDate(selectedUser.updatedAt)}
                        </p>
                      </div>
                    </div>
                  </section>

                  <section className="rounded-xl border border-brand-border p-4">
                    <div className="flex items-center justify-between gap-3">
                      <h3 className="font-bold text-brand-dark">
                        Roles and permissions
                      </h3>
                      <Shield
                        size={18}
                        className="text-brand-muted"
                      />
                    </div>

                    <div className="mt-3 flex flex-wrap gap-2">
                      {detailRoles.map((role) => (
                        <div
                          key={role}
                          className={`inline-flex items-center gap-2 rounded-full px-3 py-1.5 text-xs font-semibold ${getRoleStyle(role)}`}
                        >
                          {role}

                          {role !== 'CUSTOMER' &&
                            !isOwnAccount && (
                              <button
                                type="button"
                                disabled={actionMutation.isPending}
                                onClick={() =>
                                  openActionModal('REVOKE_ROLE', role)
                                }
                                className="font-bold hover:opacity-60"
                                title={`Revoke ${role}`}
                              >
                                ×
                              </button>
                            )}
                        </div>
                      ))}
                    </div>

                    {!isOwnAccount && (
                      <div className="mt-4 space-y-2">
                        <label
                          htmlFor="grant-role"
                          className="block text-xs font-semibold text-brand-muted"
                        >
                          Grant role
                        </label>

                        <div className="flex flex-col gap-2 sm:flex-row">
                          <CustomSelect
                            id="grant-role"
                            value={actionRole ?? ''}
                            onChange={(event) =>
                              setActionRole(event.target.value)
                            }
                            className="min-w-0 flex-1 rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark"
                          >
                            <option value="ADMIN">ADMIN</option>
                            <option value="TECHNICIAN">TECHNICIAN</option>
                          </CustomSelect>

                          <button
                            type="button"
                            disabled={
                              !canGrantRole ||
                              detailRoles.includes(actionRole)
                            }
                            onClick={() =>
                              openActionModal('GRANT_ROLE', actionRole)
                            }
                            className="rounded-lg bg-brand-dark px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-dark/90 disabled:cursor-not-allowed disabled:opacity-40"
                          >
                            Grant role
                          </button>
                        </div>

                        {!canGrantRole && (
                          <p className="text-xs text-amber-700">
                            Role grants require an active account with a verified email.
                          </p>
                        )}
                      </div>
                    )}

                    {isOwnAccount && (
                      <p className="mt-3 text-xs text-brand-muted">
                        You cannot change your own roles.
                      </p>
                    )}
                  </section>

                  <section className="rounded-xl border border-brand-border p-4">
                    <h3 className="font-bold text-brand-dark">
                      Account status
                    </h3>

                    {!isOwnAccount ? (
                      <div className="mt-3 flex flex-col gap-2 sm:flex-row">
                        <CustomSelect id="adminuserspage-actionstatus-2" name="adminuserspage_actionstatus_2"
                          value={actionStatus ?? ''}
                          onChange={(event) =>
                            setActionStatus(event.target.value)
                          }
                          className="min-w-0 flex-1 rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark"
                        >
                          {STATUS_OPTIONS.map((status) => {
                            const requiresVerifiedEmail =
                                status.value === 'ACTIVE' &&
                                !selectedUser.emailVerifiedAt;

                            return (
                                <option
                                key={status.value}
                                value={status.value}
                                disabled={requiresVerifiedEmail}
                                >
                                {status.label}
                                {requiresVerifiedEmail ? ' (Email verification required)' : ''}
                                </option>
                            );
                            })}
                        </CustomSelect>

                        <button
                          type="button"
                          disabled={
                            actionStatus === selectedUser.accountStatus
                          }
                          onClick={() =>
                            openActionModal('CHANGE_STATUS')
                          }
                          className="rounded-lg border border-brand-border px-4 py-2.5 text-sm font-semibold text-brand-dark transition hover:bg-brand-surface disabled:cursor-not-allowed disabled:opacity-40"
                        >
                          Update status
                        </button>
                      </div>
                    ) : (
                      <p className="mt-2 text-xs text-brand-muted">
                        You cannot change your own account status.
                      </p>
                    )}

                    {selectedUser.accountStatus ===
                      'PENDING_VERIFICATION' && (
                      <p className="mt-3 text-xs text-amber-700">
                        Pending verification is managed through the email verification process.
                      </p>
                    )}

                    {!selectedUser.emailVerifiedAt &&
                        selectedUser.accountStatus !== 'PENDING_VERIFICATION' && (
                            <p className="mt-2 text-xs text-amber-700">
                            This account cannot be activated until its email address is verified.
                            </p>
                        )}
                  </section>

                  <section className="rounded-xl border border-brand-border p-4">
                    <div className="flex items-center justify-between gap-3">
                      <h3 className="font-bold text-brand-dark">
                        Audit history
                      </h3>
                      <Clock size={17} className="text-brand-muted" />
                    </div>

                    {auditQuery.isLoading ? (
                      <div className="flex justify-center py-8">
                        <LoaderCircle
                          size={22}
                          className="animate-spin text-brand-orange"
                        />
                      </div>
                    ) : auditQuery.isError ? (
                      <p className="mt-4 text-sm text-red-600">
                        {getErrorMessage(auditQuery.error)}
                      </p>
                    ) : (auditQuery.data?.content ?? []).length === 0 ? (
                      <p className="mt-4 text-sm text-brand-muted">
                        No audit activity found.
                      </p>
                    ) : (
                      <div className="mt-4 divide-y divide-brand-border">
                        {auditQuery.data.content.map((log) => (
                          <div key={log.id} className="py-3">
                            <p className="text-sm font-semibold text-brand-dark">
                              {getAuditActionLabel(log.action)}
                            </p>

                            <p className="mt-1 text-xs text-brand-muted">
                              By {log.actorName || log.actorEmail || 'System'}
                              {' · '}
                              {formatDate(log.createdAt)}
                            </p>

                            {(log.oldValue || log.newValue) && (
                              <p className="mt-2 wrap-break-word text-xs text-brand-muted">
                                {log.oldValue || '—'}
                                {' → '}
                                {log.newValue || '—'}
                              </p>
                            )}

                            {log.reason && (
                              <p className="mt-2 wrap-break-word rounded-lg bg-brand-surface p-2 text-xs text-brand-muted">
                                Reason: {log.reason}
                              </p>
                            )}
                          </div>
                        ))}
                      </div>
                    )}

                    {(auditQuery.data?.totalPages ?? 0) > 1 && (
                      <div className="mt-3 flex items-center justify-between border-t border-brand-border pt-3">
                        <span className="text-xs text-brand-muted">
                          Page {auditPage + 1} of {auditQuery.data.totalPages}
                        </span>

                        <div className="flex gap-2">
                          <button
                            type="button"
                            disabled={auditPage === 0}
                            onClick={() =>
                              setAuditPage((current) =>
                                Math.max(0, current - 1),
                              )
                            }
                            className="rounded-lg border border-brand-border p-2 text-brand-dark disabled:opacity-40"
                          >
                            <ChevronLeft size={16} />
                          </button>

                          <button
                            type="button"
                            disabled={
                              auditPage + 1 >= auditQuery.data.totalPages
                            }
                            onClick={() =>
                              setAuditPage((current) => current + 1)
                            }
                            className="rounded-lg border border-brand-border p-2 text-brand-dark disabled:opacity-40"
                          >
                            <ChevronRight size={16} />
                          </button>
                        </div>
                      </div>
                    )}
                  </section>
                </>
              ) : null}
            </div>
          </aside>
        </div>
      )}

      {actionModal && (
        <div className="fixed inset-0 z-60 flex items-center justify-center bg-black/50 p-4">
          <div className="w-full max-w-md rounded-xl bg-white p-5 shadow-xl">
            <div className="flex items-start justify-between gap-3">
              <div>
                <h2 className="text-lg font-bold text-brand-dark">
                  {actionModal.type === 'GRANT_ROLE'
                    ? 'Grant role'
                    : actionModal.type === 'REVOKE_ROLE'
                      ? 'Revoke role'
                      : 'Change account status'}
                </h2>
                <p className="mt-1 text-sm text-brand-muted">
                  This action will be recorded in the audit history.
                </p>
              </div>

              <button
                type="button"
                disabled={actionMutation.isPending}
                onClick={() => setActionModal(null)}
                className="rounded-lg p-1 text-brand-muted hover:bg-brand-surface"
              >
                <X size={19} />
              </button>
            </div>

            <form onSubmit={handleActionSubmit} className="mt-5 space-y-4">
              {actionModal.type !== 'CHANGE_STATUS' ? (
                <div>
                  <label className="mb-1.5 block text-xs font-semibold text-brand-muted">
                    Role
                  </label>
                  <p className="rounded-lg bg-brand-surface px-3 py-2.5 text-sm font-semibold text-brand-dark">
                    {actionRole}
                  </p>
                </div>
              ) : (
                <div>
                  <label className="mb-1.5 block text-xs font-semibold text-brand-muted">
                    New account status
                  </label>
                  <p className="rounded-lg bg-brand-surface px-3 py-2.5 text-sm font-semibold text-brand-dark">
                    {actionStatus}
                  </p>
                </div>
              )}

              <div>
                <label
                  htmlFor="user-action-reason"
                  className="mb-1.5 block text-xs font-semibold text-brand-muted"
                >
                  Reason <span className="text-red-500">*</span>
                </label>
                <textarea
                  id="user-action-reason"
                  required
                  maxLength={500}
                  rows={4}
                  value={actionReason ?? ''}
                  onChange={(event) =>
                    setActionReason(event.target.value)
                  }
                  placeholder="Explain why this change is necessary..."
                  className="w-full resize-y rounded-lg border border-brand-border px-3 py-2.5 text-sm text-brand-dark outline-none focus:border-brand-orange"
                />
                <p className="mt-1 text-right text-xs text-brand-muted">
                  {actionReason.length}/500
                </p>
              </div>

              {actionMutation.isError && (
                <div className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
                  {getErrorMessage(actionMutation.error)}
                </div>
              )}

              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  disabled={actionMutation.isPending}
                  onClick={() => setActionModal(null)}
                  className="rounded-lg border border-brand-border px-4 py-2.5 text-sm font-semibold text-brand-dark hover:bg-brand-surface disabled:opacity-50"
                >
                  Cancel
                </button>

                <button
                  type="submit"
                  disabled={
                    actionMutation.isPending ||
                    !actionReason.trim()
                  }
                  className="inline-flex items-center gap-2 rounded-lg bg-brand-dark px-4 py-2.5 text-sm font-semibold text-white hover:bg-brand-dark/90 disabled:cursor-not-allowed disabled:opacity-50"
                >
                  {actionMutation.isPending && (
                    <LoaderCircle size={16} className="animate-spin" />
                  )}
                  Confirm
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}

export default AdminUsersPage;
