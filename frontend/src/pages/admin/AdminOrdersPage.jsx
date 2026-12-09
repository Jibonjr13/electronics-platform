import CustomSelect from '../../components/ui/CustomSelect';
import { useQuery } from '@tanstack/react-query';
import {
  AlertCircle,
  CalendarDays,
  ChevronLeft,
  ChevronRight,
  Eye,
  Filter,
  RefreshCw,
  Search,
  X,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { useState } from 'react';

import { getAdminOrders } from '../../api/adminOrderApi';

const PAGE_SIZE = 20;

const ORDER_STATUSES = [
  'PENDING',
  'CONFIRMED',
  'PROCESSING',
  'SHIPPED',
  'DELIVERED',
  'CANCELLED',
];

const EMPTY_FILTERS = {
  search: '',
  status: '',
  fromDate: '',
  toDate: '',
  sort: 'newest',
};

const currencyFormatter = new Intl.NumberFormat('en-BD', {
  style: 'currency',
  currency: 'BDT',
  maximumFractionDigits: 2,
});

function formatCurrency(value) {
  return currencyFormatter.format(Number(value ?? 0));
}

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
    PENDING: 'bg-amber-50 text-amber-700',
    CONFIRMED: 'bg-blue-50 text-blue-700',
    PROCESSING: 'bg-violet-50 text-violet-700',
    SHIPPED: 'bg-indigo-50 text-indigo-700',
    DELIVERED: 'bg-emerald-50 text-emerald-700',
    CANCELLED: 'bg-red-50 text-red-700',
  };

  return styles[status] || 'bg-gray-100 text-gray-600';
}

function AdminOrdersPage() {
  const [page, setPage] = useState(0);

  const [formFilters, setFormFilters] = useState(EMPTY_FILTERS);
  const [appliedFilters, setAppliedFilters] = useState(EMPTY_FILTERS);

  const ordersQuery = useQuery({
    queryKey: ['admin-orders', page, appliedFilters],
    queryFn: () => getAdminOrders(page, PAGE_SIZE, appliedFilters),
  });

  const orders = ordersQuery.data?.content ?? [];
  const totalPages = ordersQuery.data?.totalPages ?? 0;
  const totalElements = ordersQuery.data?.totalElements ?? 0;

  const hasActiveFilters = Object.entries(appliedFilters).some(
    ([key, value]) => value !== EMPTY_FILTERS[key],
  );

  function handleFilterChange(field, value) {
    setFormFilters((current) => ({
      ...current,
      [field]: value,
    }));
  }

  function handleApplyFilters(event) {
    event.preventDefault();

    if (
      formFilters.fromDate &&
      formFilters.toDate &&
      formFilters.fromDate > formFilters.toDate
    ) {
      return;
    }

    setPage(0);
    setAppliedFilters({
      ...formFilters,
      search: formFilters.search.trim(),
    });
  }

  function handleClearFilters() {
    setFormFilters({ ...EMPTY_FILTERS });
    setAppliedFilters({ ...EMPTY_FILTERS });
    setPage(0);
  }

  return (
    <div className="space-y-6">
      {/* Page heading */}
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <p className="text-sm font-medium text-brand-orange">
            Store management
          </p>

          <h1 className="mt-1 text-2xl font-bold tracking-tight text-brand-dark sm:text-3xl">
            Orders
          </h1>

          <p className="mt-2 text-sm text-brand-muted">
            Review customer orders and manage their progress.
          </p>
        </div>

        <button
          type="button"
          onClick={() => ordersQuery.refetch()}
          disabled={ordersQuery.isFetching}
          className="inline-flex items-center justify-center gap-2 self-start rounded-lg border border-brand-border bg-white px-4 py-2.5 text-sm font-semibold text-brand-dark transition hover:bg-brand-surface disabled:opacity-60"
        >
          <RefreshCw
            size={16}
            className={ordersQuery.isFetching ? 'animate-spin' : ''}
          />
          Refresh
        </button>
      </div>

      {/* Filters */}
      <section className="rounded-xl border border-brand-border bg-white p-5">
        <div className="mb-4 flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <div className="flex items-center gap-2">
              <Filter size={17} className="text-brand-orange" />
              <h2 className="font-bold text-brand-dark">
                Filter orders
              </h2>
            </div>

            <p className="mt-1 text-xs text-brand-muted">
              Search and narrow down orders using the available filters.
            </p>
          </div>

          {hasActiveFilters && (
            <button
              type="button"
              onClick={handleClearFilters}
              className="inline-flex items-center gap-1.5 self-start text-sm font-semibold text-brand-orange transition hover:text-brand-orange-dark"
            >
              <X size={15} />
              Clear filters
            </button>
          )}
        </div>

        <form onSubmit={handleApplyFilters} className="space-y-4">
          {/* Search */}
          <div>
            <label
              htmlFor="order-search"
              className="mb-1.5 block text-xs font-semibold text-brand-dark"
            >
              Search orders
            </label>

            <div className="relative">
              <Search
                size={17}
                className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-brand-muted"
              />

              <input
                id="order-search"
                type="search"
                maxLength={100}
                value={formFilters.search ?? ''}
                onChange={(event) =>
                  handleFilterChange('search', event.target.value)
                }
                placeholder="Order number, customer name or email"
                className="w-full rounded-lg border border-brand-border bg-white py-2.5 pl-10 pr-4 text-sm text-brand-dark outline-none transition placeholder:text-brand-muted focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/10"
              />
            </div>
          </div>

          {/* Status, date and sort */}
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <div>
              <label
                htmlFor="order-status"
                className="mb-1.5 block text-xs font-semibold text-brand-dark"
              >
                Order status
              </label>

              <CustomSelect
                id="order-status"
                value={formFilters.status ?? ''}
                onChange={(event) =>
                  handleFilterChange('status', event.target.value)
                }
                className="w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none transition focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/10"
              >
                <option value="">All statuses</option>

                {ORDER_STATUSES.map((status) => (
                  <option key={status} value={status}>
                    {status.replaceAll('_', ' ')}
                  </option>
                ))}
              </CustomSelect>
            </div>

            <div>
              <label
                htmlFor="order-from-date"
                className="mb-1.5 block text-xs font-semibold text-brand-dark"
              >
                From date
              </label>

              <div className="relative">
                <CalendarDays
                  size={16}
                  className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-brand-muted"
                />

                <input
                  id="order-from-date"
                  type="date"
                  value={formFilters.fromDate ?? ''}
                  max={formFilters.toDate || undefined}
                  onChange={(event) =>
                    handleFilterChange('fromDate', event.target.value)
                  }
                  className="w-full rounded-lg border border-brand-border bg-white py-2.5 pl-9 pr-3 text-sm text-brand-dark outline-none transition focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/10"
                />
              </div>
            </div>

            <div>
              <label
                htmlFor="order-to-date"
                className="mb-1.5 block text-xs font-semibold text-brand-dark"
              >
                To date
              </label>

              <div className="relative">
                <CalendarDays
                  size={16}
                  className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-brand-muted"
                />

                <input
                  id="order-to-date"
                  type="date"
                  value={formFilters.toDate ?? ''}
                  min={formFilters.fromDate || undefined}
                  onChange={(event) =>
                    handleFilterChange('toDate', event.target.value)
                  }
                  className="w-full rounded-lg border border-brand-border bg-white py-2.5 pl-9 pr-3 text-sm text-brand-dark outline-none transition focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/10"
                />
              </div>
            </div>

            <div>
              <label
                htmlFor="order-sort"
                className="mb-1.5 block text-xs font-semibold text-brand-dark"
              >
                Sort by date
              </label>

              <CustomSelect
                id="order-sort"
                value={formFilters.sort ?? ''}
                onChange={(event) =>
                  handleFilterChange('sort', event.target.value)
                }
                className="w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none transition focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/10"
              >
                <option value="newest">Newest first</option>
                <option value="oldest">Oldest first</option>
              </CustomSelect>
            </div>
          </div>

          {formFilters.fromDate &&
            formFilters.toDate &&
            formFilters.fromDate > formFilters.toDate && (
              <p className="text-xs font-medium text-red-600">
                From date cannot be later than To date.
              </p>
            )}

          <div className="flex flex-col gap-2 border-t border-brand-border pt-4 sm:flex-row sm:items-center sm:justify-between">
            <p className="text-xs text-brand-muted">
              Filters are applied across all orders, not just the current page.
            </p>

            <button
              type="submit"
              disabled={
                ordersQuery.isFetching ||
                (formFilters.fromDate &&
                  formFilters.toDate &&
                  formFilters.fromDate > formFilters.toDate)
              }
              className="inline-flex items-center justify-center gap-2 rounded-lg bg-brand-orange px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-60"
            >
              <Search size={16} />
              Apply filters
            </button>
          </div>
        </form>
      </section>

      {/* Orders table */}
      <section className="overflow-hidden rounded-xl border border-brand-border bg-white">
        <div className="flex flex-col gap-1 border-b border-brand-border px-5 py-4 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h2 className="font-bold text-brand-dark">
              {hasActiveFilters ? 'Filtered orders' : 'All orders'}
            </h2>

            <p className="mt-1 text-xs text-brand-muted">
              {totalElements.toLocaleString('en-BD')} orders found
            </p>
          </div>

          <p className="text-xs text-brand-muted">
            Showing up to {PAGE_SIZE} orders per page
          </p>
        </div>

        {ordersQuery.isLoading ? (
          <div className="space-y-4 p-5">
            {Array.from({ length: 6 }).map((_, index) => (
              <div
                key={index}
                className="h-12 animate-pulse rounded-lg bg-brand-surface"
              />
            ))}
          </div>
        ) : ordersQuery.isError ? (
          <div className="flex flex-col items-center gap-3 px-5 py-14 text-center">
            <AlertCircle size={26} className="text-red-500" />

            <p className="text-sm text-brand-muted">
              Unable to load orders. Please try again.
            </p>

            <button
              type="button"
              onClick={() => ordersQuery.refetch()}
              className="text-sm font-semibold text-brand-orange hover:text-brand-orange-dark"
            >
              Try again
            </button>
          </div>
        ) : orders.length === 0 ? (
          <div className="px-5 py-14 text-center">
            <p className="font-semibold text-brand-dark">
              No orders found
            </p>

            <p className="mt-1 text-sm text-brand-muted">
              {hasActiveFilters
                ? 'Try changing or clearing your filters.'
                : 'Customer orders will appear here.'}
            </p>

            {hasActiveFilters && (
              <button
                type="button"
                onClick={handleClearFilters}
                className="mt-3 text-sm font-semibold text-brand-orange hover:text-brand-orange-dark"
              >
                Clear filters
              </button>
            )}
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-220 text-left text-sm">
              <thead className="bg-brand-surface text-xs text-brand-muted">
                <tr>
                  <th className="px-5 py-3 font-semibold">Order</th>
                  <th className="px-5 py-3 font-semibold">Customer</th>
                  <th className="px-5 py-3 font-semibold">Date</th>
                  <th className="px-5 py-3 font-semibold">Total</th>
                  <th className="px-5 py-3 font-semibold">Status</th>
                  <th className="px-5 py-3 text-right font-semibold">
                    Action
                  </th>
                </tr>
              </thead>

              <tbody className="divide-y divide-brand-border">
                {orders.map((order) => (
                  <tr
                    key={order.id}
                    className="transition hover:bg-brand-surface/50"
                  >
                    <td className="whitespace-nowrap px-5 py-4 font-semibold text-brand-dark">
                      {order.orderNumber}
                    </td>

                    <td className="px-5 py-4">
                      <p className="font-medium text-brand-dark">
                        {order.customerName || 'Customer'}
                      </p>

                      <p className="mt-1 text-xs text-brand-muted">
                        {order.customerEmail}
                      </p>
                    </td>

                    <td className="whitespace-nowrap px-5 py-4 text-brand-muted">
                      {formatDate(order.createdAt)}
                    </td>

                    <td className="whitespace-nowrap px-5 py-4 font-semibold text-brand-dark">
                      {formatCurrency(order.totalAmount)}
                    </td>

                    <td className="whitespace-nowrap px-5 py-4">
                      <span
                        className={`inline-flex rounded-full px-2.5 py-1 text-[11px] font-semibold ${getStatusStyle(order.status)}`}
                      >
                        {order.status?.replaceAll('_', ' ')}
                      </span>
                    </td>

                    <td className="whitespace-nowrap px-5 py-4 text-right">
                      <Link
                        to={`/admin/orders/${order.id}`}
                        className="inline-flex items-center gap-2 rounded-lg border border-brand-border px-3 py-2 text-xs font-semibold text-brand-dark transition hover:border-brand-orange hover:text-brand-orange"
                      >
                        <Eye size={15} />
                        Details
                      </Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {/* Pagination */}
        {!ordersQuery.isLoading &&
          !ordersQuery.isError &&
          totalPages > 0 && (
            <div className="flex flex-col gap-3 border-t border-brand-border px-5 py-4 sm:flex-row sm:items-center sm:justify-between">
              <p className="text-xs text-brand-muted">
                Page {page + 1} of {totalPages}
              </p>

              <div className="flex items-center gap-2">
                <button
                  type="button"
                  disabled={page === 0 || ordersQuery.isFetching}
                  onClick={() =>
                    setPage((current) => Math.max(0, current - 1))
                  }
                  className="inline-flex items-center gap-1 rounded-lg border border-brand-border px-3 py-2 text-sm font-medium text-brand-dark transition hover:bg-brand-surface disabled:cursor-not-allowed disabled:opacity-40"
                >
                  <ChevronLeft size={16} />
                  Previous
                </button>

                <button
                  type="button"
                  disabled={
                    page + 1 >= totalPages || ordersQuery.isFetching
                  }
                  onClick={() => setPage((current) => current + 1)}
                  className="inline-flex items-center gap-1 rounded-lg border border-brand-border px-3 py-2 text-sm font-medium text-brand-dark transition hover:bg-brand-surface disabled:cursor-not-allowed disabled:opacity-40"
                >
                  Next
                  <ChevronRight size={16} />
                </button>
              </div>
            </div>
          )}
      </section>
    </div>
  );
}

export default AdminOrdersPage;
