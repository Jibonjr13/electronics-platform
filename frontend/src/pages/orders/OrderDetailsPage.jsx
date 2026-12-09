import { useFeedback } from '../../components/feedback/FeedbackProvider';

import {
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query';

import {
  ArrowLeft,
  CheckCircle2,
  Clock3,
  LoaderCircle,
  MapPin,
  Package,
  RefreshCw,
  XCircle,
} from 'lucide-react';

import { Link, useNavigate, useParams } from 'react-router-dom';

import {
  cancelOrder,
  getOrderDetails,
} from '../../api/orderApi';

import ShipmentTrackingSection from '../../components/shipment/ShipmentTrackingSection';

function formatPrice(amount, currency = 'BDT') {
  return new Intl.NumberFormat('en-BD', {
    style: 'currency',
    currency: currency || 'BDT',
    maximumFractionDigits: 2,
  }).format(Number(amount || 0));
}

function formatDate(value) {
  if (!value) return 'Not available';

  const date = new Date(value);

  if (Number.isNaN(date.getTime())) return 'Not available';

  return new Intl.DateTimeFormat('en-BD', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date);
}

function getErrorMessage(error) {
  return getApiErrorMessage(error, 'We could not complete that action. Please try again.');
}

function getStatusClass(status) {
  switch (status) {
    case 'DELIVERED':
      return 'bg-green-50 text-green-700';

    case 'CANCELLED':
    case 'FAILED':
      return 'bg-red-50 text-red-700';

    case 'SHIPPED':
      return 'bg-blue-50 text-blue-700';

    case 'PROCESSING':
    case 'CONFIRMED':
      return 'bg-orange-50 text-orange-700';

    default:
      return 'bg-brand-surface text-brand-muted';
  }
}

function StatusBadge({ status }) {
  return (
    <span
      className={`inline-flex rounded-full px-3 py-1 text-xs font-semibold ${getStatusClass(status)}`}
    >
      {(status || 'UNKNOWN').replaceAll('_', ' ')}
    </span>
  );
}

function DetailRow({ label, value, emphasized = false }) {
  return (
    <div className="flex items-start justify-between gap-4 text-sm">
      <span className="text-brand-muted">{label}</span>

      <span
        className={`text-right ${
          emphasized
            ? 'text-base font-bold text-brand-orange'
            : 'font-medium text-brand-dark'
        }`}
      >
        {value ?? '—'}
      </span>
    </div>
  );
}

function OrderDetailsPage() {
  const { confirm } = useFeedback();
  const { orderId } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const {
    data: order,
    isLoading,
    isError,
    error,
    refetch,
    isRefetching,
  } = useQuery({
    queryKey: ['order', orderId],
    queryFn: () => getOrderDetails(orderId),
    enabled: Boolean(orderId),
  });

  const cancelMutation = useMutation({
    mutationFn: () => cancelOrder(orderId),

    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['orders'] }),
        queryClient.invalidateQueries({ queryKey: ['order', orderId] }),
      ]);
    },
  });

  const handleCancel = () => {
    confirm({
      title: 'Cancel this order?',
      message: 'This action cannot be undone.',
      confirmLabel: 'Cancel order',
      destructive: true,
    }).then((confirmed) => {
      if (confirmed) cancelMutation.mutate();
    });
  };

  if (isLoading) {
    return (
      <div className="flex min-h-[60vh] items-center justify-center">
        <LoaderCircle
          size={32}
          className="animate-spin text-brand-orange"
        />
      </div>
    );
  }

  if (isError) {
    return (
      <div className="mx-auto max-w-360 px-4 py-20 text-center">
        <h1 className="text-2xl font-bold text-brand-dark">
          Unable to load order details
        </h1>

        <p className="mt-2 text-sm text-brand-muted">
          {getErrorMessage(error)}
        </p>

        <div className="mt-6 flex flex-wrap justify-center gap-3">
          <button
            type="button"
            onClick={() => refetch()}
            className="rounded-lg bg-brand-orange px-5 py-3 text-sm font-semibold text-white hover:bg-brand-orange-dark"
          >
            Try Again
          </button>

          <button
            type="button"
            onClick={() => navigate('/account/orders')}
            className="rounded-lg border border-brand-border bg-white px-5 py-3 text-sm font-semibold text-brand-dark hover:bg-brand-surface"
          >
            Back to Orders
          </button>
        </div>
      </div>
    );
  }

  if (!order) return null;

  const payment = order.payment || order.paymentDetails || null;
  const address = order.shippingAddress || null;
  const items = order.items || [];
  const statusHistory = order.statusHistory || [];

  const currency = order.currency || payment?.currency || 'BDT';

  return (
    <div className="min-h-screen bg-brand-surface">
      <div className="mx-auto max-w-360 px-4 py-8 sm:px-6 lg:px-8 lg:py-12">
        <Link
          to="/account/orders"
          className="inline-flex items-center gap-2 text-sm font-medium text-brand-muted transition hover:text-brand-orange"
        >
          <ArrowLeft size={16} />
          Back to My Orders
        </Link>

        <div className="mt-6 flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
          <div>
            <p className="text-sm font-medium text-brand-orange">
              Order details
            </p>

            <h1 className="mt-1 break-all text-2xl font-bold tracking-tight text-brand-dark sm:text-3xl">
              {order.orderNumber}
            </h1>

            <p className="mt-2 text-sm text-brand-muted">
              Placed on {formatDate(order.createdAt)}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <StatusBadge status={order.status} />

            <button
              type="button"
              onClick={() => refetch()}
              disabled={isRefetching}
              aria-label="Refresh order details"
              className="inline-flex items-center gap-2 rounded-lg border border-brand-border bg-white px-3 py-2 text-sm font-semibold text-brand-dark hover:border-brand-orange disabled:opacity-50"
            >
              <RefreshCw
                size={15}
                className={isRefetching ? 'animate-spin' : ''}
              />
              Refresh
            </button>
          </div>
        </div>

        {cancelMutation.isError && (
          <div
            role="alert"
            className="mt-6 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"
          >
            {getErrorMessage(cancelMutation.error)}
          </div>
        )}

        {cancelMutation.isSuccess && (
          <div
            role="status"
            className="mt-6 rounded-lg border border-green-200 bg-green-50 px-4 py-3 text-sm text-green-700"
          >
            Your order cancellation request was completed.
          </div>
        )}

        <div className="mt-8 grid grid-cols-1 items-start gap-6 lg:grid-cols-3">
          <div className="space-y-6 lg:col-span-2">
            {/* Ordered Products */}
            <section className="rounded-xl border border-brand-border bg-white p-5 sm:p-6">
              <div className="flex items-center gap-2">
                <Package size={19} className="text-brand-orange" />

                <h2 className="text-lg font-semibold text-brand-dark">
                  Ordered Products
                </h2>
              </div>

              {items.length === 0 ? (
                <p className="mt-5 text-sm text-brand-muted">
                  No product information is available for this order.
                </p>
              ) : (
                <div className="mt-5 divide-y divide-brand-border">
                  {items.map((item, index) => (
                    <div
                      key={item.orderItemId || `${item.productId}-${index}`}
                      className="flex flex-col gap-4 py-4 first:pt-0 last:pb-0 sm:flex-row"
                    >
                      <div className="flex size-20 shrink-0 items-center justify-center overflow-hidden rounded-lg bg-brand-surface">
                        {item.productImageUrl ? (
                          <img width={240} height={240}
                            src={item.productImageUrl}
                            alt={item.productName || 'Ordered product'}
                            className="size-full object-contain"
                          />
                        ) : (
                          <Package
                            size={26}
                            className="text-brand-muted"
                          />
                        )}
                      </div>

                      <div className="min-w-0 flex-1">
                        <p className="font-semibold text-brand-dark">
                          {item.productName}
                        </p>

                        <p className="mt-1 text-xs text-brand-muted">
                          SKU: {item.sku || '—'}
                        </p>

                        <p className="mt-2 text-sm text-brand-muted">
                          {formatPrice(item.unitPrice, currency)} ×{' '}
                          {item.quantity}
                        </p>
                      </div>

                      <div className="flex items-center justify-between gap-4 sm:block sm:text-right">
                        <span className="text-xs text-brand-muted sm:hidden">
                          Item total
                        </span>

                        <p className="shrink-0 text-sm font-bold text-brand-dark">
                          {formatPrice(item.lineTotal, currency)}
                        </p>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </section>

            {/* Shipping Address */}
            <section className="rounded-xl border border-brand-border bg-white p-5 sm:p-6">
              <div className="flex items-center gap-2">
                <MapPin size={19} className="text-brand-orange" />

                <h2 className="text-lg font-semibold text-brand-dark">
                  Shipping Address
                </h2>
              </div>

              {address ? (
                <div className="mt-5 space-y-1 text-sm leading-6 text-brand-muted">
                  <p className="font-semibold text-brand-dark">
                    {address.fullName}
                  </p>

                  <p>{address.phone}</p>
                  <p>{address.addressLine}</p>

                  {[address.area, address.city, address.district]
                    .filter(Boolean)
                    .join(', ')}

                  <p>
                    {[address.division, address.postalCode]
                      .filter(Boolean)
                      .join(' - ')}
                  </p>

                  <p>{address.country}</p>
                </div>
              ) : (
                <p className="mt-4 text-sm text-brand-muted">
                  Shipping address information is unavailable.
                </p>
              )}

              {order.shippingMethodName && (
                <div className="mt-5 border-t border-brand-border pt-4">
                  <p className="text-xs text-brand-muted">
                    Shipping method
                  </p>

                  <p className="mt-1 text-sm font-semibold text-brand-dark">
                    {order.shippingMethodName}
                  </p>
                </div>
              )}
            </section>

            {/* Shipment Tracking */}
            <ShipmentTrackingSection orderId={orderId} />

            {/* Order Status History */}
            <section className="rounded-xl border border-brand-border bg-white p-5 sm:p-6">
              <div className="flex items-center gap-2">
                <Clock3 size={19} className="text-brand-orange" />

                <h2 className="text-lg font-semibold text-brand-dark">
                  Order Status History
                </h2>
              </div>

              {statusHistory.length === 0 ? (
                <p className="mt-4 text-sm text-brand-muted">
                  No status history is available.
                </p>
              ) : (
                <div className="mt-6 space-y-5">
                  {statusHistory.map((entry, index) => (
                    <div
                      key={`${entry.createdAt}-${index}`}
                      className="flex gap-3"
                    >
                      <div className="mt-0.5 shrink-0">
                        {entry.newStatus === 'CANCELLED' ? (
                          <XCircle
                            size={19}
                            className="text-red-500"
                          />
                        ) : (
                          <CheckCircle2
                            size={19}
                            className="text-brand-orange"
                          />
                        )}
                      </div>

                      <div className="min-w-0 flex-1">
                        <p className="text-sm font-semibold text-brand-dark">
                          {entry.newStatus?.replaceAll('_', ' ') ||
                            'Status updated'}
                        </p>

                        {entry.previousStatus && (
                          <p className="mt-1 text-xs text-brand-muted">
                            Previous status:{' '}
                            {entry.previousStatus.replaceAll('_', ' ')}
                          </p>
                        )}

                        {entry.reason && (
                          <p className="mt-1 text-sm text-brand-muted">
                            {entry.reason}
                          </p>
                        )}

                        <p className="mt-1 text-xs text-brand-muted">
                          {formatDate(entry.createdAt)}
                          {entry.actorType ? ` · ${entry.actorType}` : ''}
                        </p>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </section>
          </div>

          {/* Order Sidebar */}
          <aside className="space-y-6">
            <section className="rounded-xl border border-brand-border bg-white p-5 sm:p-6">
              <h2 className="text-lg font-semibold text-brand-dark">
                Order Summary
              </h2>

              <div className="mt-5 space-y-4 border-b border-brand-border pb-5">
                <DetailRow
                  label="Subtotal"
                  value={formatPrice(order.subtotal, currency)}
                />

                <DetailRow
                  label="Shipping"
                  value={formatPrice(order.shippingCost, currency)}
                />

                <DetailRow
                  label="Discount"
                  value={formatPrice(order.discountAmount, currency)}
                />
              </div>

              <div className="pt-5">
                <DetailRow
                  label="Total"
                  value={formatPrice(order.totalAmount, currency)}
                  emphasized
                />
              </div>
            </section>

            {/* Payment Information */}
            <section className="rounded-xl border border-brand-border bg-white p-5 sm:p-6">
              <h2 className="text-lg font-semibold text-brand-dark">
                Payment Information
              </h2>

              {payment ? (
                <div className="mt-5 space-y-4">
                  <DetailRow
                    label="Method"
                    value={payment.method || order.paymentMethod}
                  />

                  <DetailRow
                    label="Gateway"
                    value={payment.gateway || '—'}
                  />

                  <DetailRow
                    label="Payment status"
                    value={
                      payment.status?.replaceAll('_', ' ') ||
                      order.paymentStatus ||
                      '—'
                    }
                  />

                  <DetailRow
                    label="Amount paid"
                    value={formatPrice(payment.amountPaid, currency)}
                  />

                  <DetailRow
                    label="Amount refunded"
                    value={formatPrice(payment.amountRefunded, currency)}
                  />

                  {payment.paidAt && (
                    <DetailRow
                      label="Paid at"
                      value={formatDate(payment.paidAt)}
                    />
                  )}
                </div>
              ) : (
                <p className="mt-4 text-sm text-brand-muted">
                  Payment information is unavailable.
                </p>
              )}
            </section>

            {/* Cancel Order */}
            {order.canCancel && (
              <section className="rounded-xl border border-red-200 bg-white p-5 sm:p-6">
                <h2 className="font-semibold text-brand-dark">
                  Cancel Order
                </h2>

                <p className="mt-2 text-sm leading-6 text-brand-muted">
                  If you no longer want this order, you can cancel it while
                  it is eligible for cancellation.
                </p>

                <button
                  type="button"
                  onClick={handleCancel}
                  disabled={cancelMutation.isPending}
                  className="mt-5 flex w-full items-center justify-center gap-2 rounded-lg border border-red-200 px-4 py-3 text-sm font-semibold text-red-600 transition hover:bg-red-50 disabled:cursor-not-allowed disabled:opacity-50"
                >
                  {cancelMutation.isPending && (
                    <LoaderCircle
                      size={17}
                      className="animate-spin"
                    />
                  )}

                  {cancelMutation.isPending
                    ? 'Cancelling order...'
                    : 'Cancel Order'}
                </button>
              </section>
            )}
          </aside>
        </div>
      </div>
    </div>
  );
}

export default OrderDetailsPage;
