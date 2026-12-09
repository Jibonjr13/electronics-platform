
import { useQuery } from '@tanstack/react-query';
import {
  ArrowRight,
  CalendarDays,
  ClipboardList,
  CreditCard,
  LoaderCircle,
  Package,
  RefreshCw,
  ShoppingBag,
  Truck,
} from 'lucide-react';
import { Link } from 'react-router-dom';

import { getMyOrders } from '../../api/orderApi';
import AuthFooter from '../../components/layout/AuthFooter';

function formatPrice(amount, currency = 'BDT') {
  return new Intl.NumberFormat('en-BD', {
    style: 'currency',
    currency: currency || 'BDT',
    maximumFractionDigits: 2,
  }).format(Number(amount || 0));
}

function formatDate(value) {
  if (!value) return 'Date unavailable';

  return new Intl.DateTimeFormat('en-BD', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(new Date(value));
}

function getErrorMessage(error) {
  return getApiErrorMessage(error, 'We could not complete that action. Please try again.');
}

function getStatusClass(status) {
  switch (status) {
    case 'DELIVERED':
      return 'bg-green-50 text-green-700 border-green-200';

    case 'CANCELLED':
    case 'FAILED':
      return 'bg-red-50 text-red-700 border-red-200';

    case 'SHIPPED':
      return 'bg-blue-50 text-blue-700 border-blue-200';

    case 'PROCESSING':
    case 'CONFIRMED':
      return 'bg-orange-50 text-orange-700 border-orange-200';

    default:
      return 'bg-brand-surface text-brand-muted border-brand-border';
  }
}

function StatusBadge({ status }) {
  return (
    <span
      className={`inline-flex shrink-0 items-center rounded-full border px-3 py-1.5 text-xs font-semibold ${getStatusClass(status)}`}
    >
      {(status || 'UNKNOWN').replaceAll('_', ' ')}
    </span>
  );
}

function MyOrdersPage() {
  const {
    data: orders = [],
    isLoading,
    isError,
    error,
    refetch,
    isRefetching,
  } = useQuery({
    queryKey: ['orders'],
    queryFn: getMyOrders,
  });

  return (
    <div className="flex min-h-screen flex-col bg-brand-surface">

      <main className="flex-1 px-4 py-8 sm:px-6 lg:py-10">

        <div className="mx-auto w-full max-w-5xl">

          {/* Main White Container */}
          <section className="rounded-2xl border border-brand-border bg-white p-4 shadow-sm sm:p-6 lg:p-8">

            {/* Page Header */}
            <div className="flex items-center justify-between gap-3 border-b border-brand-border pb-5 sm:gap-5 sm:pb-6">

              <div className="flex min-w-0 items-center gap-3 sm:gap-5">

                <div className="flex size-12 shrink-0 items-center justify-center rounded-xl bg-brand-orange/10 text-brand-orange sm:size-16">
                  <ShoppingBag size={28} className="sm:hidden" />
                  <ShoppingBag size={34} className="hidden sm:block" />
                </div>

                <h1 className="text-xl font-bold tracking-tight text-brand-dark sm:text-3xl">
                  My Orders
                </h1>

              </div>

              <span className="inline-flex shrink-0 items-center gap-1.5 rounded-full border border-green-200 bg-green-50 px-3 py-2 text-xs font-semibold text-green-700 sm:gap-2 sm:px-5 sm:py-2.5 sm:text-sm">
                <Package size={17} />
                {orders.length} {orders.length === 1 ? 'Order' : 'Orders'}
              </span>

            </div>

            {/* Orders Section */}
            <div className="mt-5 sm:mt-6">

              {/* Section Header */}
              <div className="mb-5 flex items-center justify-between gap-3">

                <h2 className="text-sm font-semibold text-brand-dark sm:text-lg">
                  Your recent purchases
                </h2>

                {!isLoading && !isError && orders.length > 0 && (
                  <button
                    type="button"
                    onClick={() => refetch()}
                    disabled={isRefetching}
                    className="inline-flex shrink-0 items-center gap-2 rounded-lg px-3 py-2 text-sm font-semibold text-brand-orange transition hover:bg-brand-orange/10 disabled:cursor-not-allowed disabled:opacity-50"
                  >
                    <RefreshCw
                      size={17}
                      className={isRefetching ? 'animate-spin' : ''}
                    />
                    Refresh
                  </button>
                )}

              </div>

              {/* Loading State */}
              {isLoading ? (

                <div className="flex min-h-60 items-center justify-center">
                  <LoaderCircle
                    size={34}
                    className="animate-spin text-brand-orange"
                  />
                </div>

              ) : isError ? (

                /* Error State */
                <section className="rounded-xl border border-brand-border bg-brand-surface px-5 py-12 text-center">

                  <div className="mx-auto flex size-14 items-center justify-center rounded-full bg-red-50 text-red-600">
                    <ClipboardList size={26} />
                  </div>

                  <h2 className="mt-4 text-lg font-semibold text-brand-dark">
                    Unable to load your orders
                  </h2>

                  <p className="mx-auto mt-2 max-w-md text-sm text-brand-muted">
                    {getErrorMessage(error)}
                  </p>

                  <button
                    type="button"
                    onClick={() => refetch()}
                    className="mt-5 rounded-lg bg-brand-orange px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-orange-dark"
                  >
                    Try Again
                  </button>

                </section>

              ) : orders.length === 0 ? (

                /* Empty State */
                <section className="rounded-xl border border-brand-border bg-brand-surface px-5 py-14 text-center">

                  <div className="mx-auto flex size-16 items-center justify-center rounded-full bg-white text-brand-muted">
                    <Package size={30} />
                  </div>

                  <h2 className="mt-4 text-xl font-semibold text-brand-dark">
                    No orders yet
                  </h2>

                  <p className="mx-auto mt-2 max-w-md text-sm leading-6 text-brand-muted">
                    Your orders will appear here after you complete a purchase.
                    Explore our products and find something you need.
                  </p>

                  <Link
                    to="/products"
                    className="mt-5 inline-flex items-center gap-2 rounded-lg bg-brand-orange px-6 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-orange-dark"
                  >
                    Explore Products
                    <ArrowRight size={16} />
                  </Link>

                </section>

              ) : (

                /* Orders List */
                <div className="space-y-4">

                  {orders.map((order) => (

                    <article
                      key={order.id}
                      className="rounded-xl border border-brand-border bg-white p-4 transition hover:border-brand-orange/40 sm:p-5"
                    >

                      {/* Order Header */}
                      <div className="flex flex-wrap items-start justify-between gap-3">

                        <div className="min-w-0">

                          <h3 className="break-all text-base font-bold text-brand-dark sm:text-lg">
                            {order.orderNumber}
                          </h3>

                          <p className="mt-1.5 flex flex-wrap items-center gap-2 text-xs text-brand-muted sm:text-sm">
                            <CalendarDays size={15} />
                            Placed on {formatDate(order.createdAt)}
                          </p>

                        </div>

                        <StatusBadge status={order.status} />

                      </div>

                      {/* Order Information */}
                      <div className="mt-5 grid grid-cols-2 gap-x-4 gap-y-4 border-t border-brand-border pt-4 sm:grid-cols-3 sm:gap-5">

                        {/* Total Amount */}
                        <div className="min-w-0">

                          <p className="text-xs text-brand-muted sm:text-sm">
                            Total amount
                          </p>

                          <p className="mt-1 wrap-break-word text-lg font-bold text-brand-orange sm:text-xl">
                            {formatPrice(order.totalAmount, order.currency)}
                          </p>

                        </div>

                        {/* Payment Information */}
                        <div className="min-w-0 border-l border-brand-border pl-4 sm:pl-5">

                          <p className="text-xs text-brand-muted sm:text-sm">
                            Payment method
                          </p>

                          <p className="mt-1 flex items-center gap-2 text-sm font-semibold text-brand-dark">

                            <CreditCard
                              size={17}
                              className="shrink-0 text-brand-muted"
                            />

                            <span className="wrap-break-word">
                              {order.paymentStatus || '—'}
                              {' · '}
                              {order.paymentMethod || '—'}
                            </span>

                          </p>

                        </div>

                        {/* Delivery Information */}
                        <div className="col-span-2 flex min-w-0 items-center gap-3 border-t border-brand-border pt-4 sm:col-span-1 sm:border-l sm:border-t-0 sm:pl-5 sm:pt-0">

                          <Truck
                            size={22}
                            className="shrink-0 text-brand-muted"
                          />

                          <div className="min-w-0">

                            <p className="text-xs text-brand-muted sm:text-sm">
                              Delivery method
                            </p>

                            <p className="mt-1 wrap-break-word text-sm font-semibold text-brand-dark">
                              {order.shippingMethodName || 'Standard delivery'}
                            </p>

                          </div>

                        </div>

                      </div>

                      {/* View Details */}
                      <div className="mt-4 flex justify-end border-t border-brand-border pt-4">

                        <Link
                          to={`/account/orders/${order.id}`}
                          className="inline-flex items-center gap-2 rounded-full border border-brand-orange px-4 py-2 text-sm font-semibold text-brand-orange transition hover:bg-brand-orange hover:text-white"
                        >
                          View Details
                          <ArrowRight size={16} />
                        </Link>

                      </div>

                    </article>

                  ))}

                </div>

              )}

            </div>

          </section>

        </div>

      </main>

      {/* Existing Compact Footer */}
      <AuthFooter />

    </div>
  );
}

export default MyOrdersPage;
