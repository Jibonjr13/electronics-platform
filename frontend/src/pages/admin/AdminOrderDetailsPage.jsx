
import { useRef, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  AlertCircle,
  ArrowLeft,
  CheckCircle2,
  Clock3,
  MapPin,
  Package,
  RefreshCw,
  Truck,
} from 'lucide-react';
import { Link, useParams } from 'react-router-dom';

import {
  getAdminOrderDetails,
  updateAdminOrderStatus,
} from '../../api/adminOrderApi';

import {
  createOrderShipment,
  getAdminOrderShipment,
  updateOrderShipmentStatus,
} from '../../api/shipmentApi';

import {
  createOrderRefund,
  reconcileRefund,
} from '../../api/adminRefundApi';

import {
  createRefundInvestigation,
} from '../../api/adminRefundInvestigationApi';

const currencyFormatter = new Intl.NumberFormat('en-BD', {
  style: 'currency',
  currency: 'BDT',
  maximumFractionDigits: 2,
});

const orderTransitions = {
  PENDING: ['CONFIRMED', 'CANCELLED'],
  CONFIRMED: ['PROCESSING', 'CANCELLED'],
  PROCESSING: ['SHIPPED', 'CANCELLED'],
  SHIPPED: ['DELIVERED'],
  DELIVERED: [],
  CANCELLED: [],
};

const shipmentTransitions = {
  PENDING: ['PREPARING', 'CANCELLED'],
  PREPARING: ['SHIPPED', 'FAILED', 'CANCELLED'],
  SHIPPED: ['IN_TRANSIT', 'OUT_FOR_DELIVERY', 'FAILED', 'RETURNED'],
  IN_TRANSIT: ['OUT_FOR_DELIVERY', 'FAILED', 'RETURNED'],
  OUT_FOR_DELIVERY: ['DELIVERED', 'FAILED', 'RETURNED'],
  FAILED: ['PREPARING', 'RETURNED'],
  DELIVERED: [],
  RETURNED: [],
  CANCELLED: [],
};

const orderStatusLabels = {
  CONFIRMED: 'Confirm order',
  PROCESSING: 'Start processing',
  SHIPPED: 'Mark as shipped',
  DELIVERED: 'Mark as delivered',
  CANCELLED: 'Cancel order',
};

const shipmentStatusLabels = {
  PENDING: 'Pending',
  PREPARING: 'Preparing',
  SHIPPED: 'Shipped',
  IN_TRANSIT: 'In transit',
  OUT_FOR_DELIVERY: 'Out for delivery',
  DELIVERED: 'Delivered',
  FAILED: 'Failed',
  RETURNED: 'Returned',
  CANCELLED: 'Cancelled',
};

const shipmentStatusStyles = {
  PENDING: 'bg-amber-50 text-amber-700',
  PREPARING: 'bg-blue-50 text-blue-700',
  SHIPPED: 'bg-indigo-50 text-indigo-700',
  IN_TRANSIT: 'bg-violet-50 text-violet-700',
  OUT_FOR_DELIVERY: 'bg-orange-50 text-orange-700',
  DELIVERED: 'bg-emerald-50 text-emerald-700',
  FAILED: 'bg-red-50 text-red-700',
  RETURNED: 'bg-gray-100 text-gray-700',
  CANCELLED: 'bg-gray-100 text-gray-600',
};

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

function getOrderStatusStyle(status) {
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

function getRefundStatusStyle(status) {
  const styles = {
    INITIATED: 'bg-amber-50 text-amber-700',
    PENDING: 'bg-blue-50 text-blue-700',
    SUCCESS: 'bg-emerald-50 text-emerald-700',
    FAILED: 'bg-red-50 text-red-700',
    CANCELLED: 'bg-gray-100 text-gray-600',
  };

  return styles[status] || 'bg-gray-100 text-gray-600';
}

function DetailCard({ title, children }) {
  return (
    <section className="rounded-xl border border-brand-border bg-white">
      <div className="border-b border-brand-border px-5 py-4">
        <h2 className="font-bold text-brand-dark">{title}</h2>
      </div>

      <div className="p-5">{children}</div>
    </section>
  );
}

function InfoRow({ label, value }) {
  return (
    <div className="flex flex-col gap-1 py-2 sm:flex-row sm:justify-between sm:gap-4">
      <span className="text-sm text-brand-muted">{label}</span>

      <span className="text-sm font-medium text-brand-dark sm:text-right">
        {value ?? '—'}
      </span>
    </div>
  );
}

function FormField({
  label,
  id,
  value,
  onChange,
  type = 'text',
  placeholder,
  required = false,
  maxLength,
}) {
  return (
    <div>
      <label
        htmlFor={id}
        className="mb-1.5 block text-sm font-medium text-brand-dark"
      >
        {label}
        {required && <span className="ml-1 text-red-500">*</span>}
      </label>

      <input
        id={id}
        type={type}
        value={value ?? ''}
        onChange={(event) => onChange(event.target.value)}
        placeholder={placeholder}
        required={required}
        maxLength={maxLength}
        className="w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none transition focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/15"
      />
    </div>
  );
}

function getErrorMessage(error, fallback) {
  return getApiErrorMessage(error, fallback || 'We could not complete that action. Please try again.');
}

function getIdempotencyKey() {
  if (!globalThis.crypto?.randomUUID) {
    throw new Error(
      'Secure request identification is unavailable in this browser.',
    );
  }

  return globalThis.crypto.randomUUID();
}

function AdminOrderDetailsPage() {
  const { orderId } = useParams();
  const queryClient = useQueryClient();

  // Order status
  const [selectedStatus, setSelectedStatus] = useState('');
  const [reason, setReason] = useState('');
  const [showStatusForm, setShowStatusForm] = useState(false);
  const [actionError, setActionError] = useState('');

  // Shipment creation
  const [showShipmentForm, setShowShipmentForm] = useState(false);

  const [shipmentForm, setShipmentForm] = useState({
    carrierName: '',
    trackingNumber: '',
    trackingUrl: '',
    estimatedDeliveryAt: '',
    notes: '',
  });

  const [shipmentFormError, setShipmentFormError] = useState('');

  // Shipment status
  const [selectedShipmentStatus, setSelectedShipmentStatus] = useState('');
  const [shipmentDescription, setShipmentDescription] = useState('');
  const [shipmentLocation, setShipmentLocation] = useState('');
  const [shipmentActionError, setShipmentActionError] = useState('');

  // Refund
  const [refundAmount, setRefundAmount] = useState('');
  const [refundReason, setRefundReason] = useState('');
  const [refundError, setRefundError] = useState('');
  const [refundNotice, setRefundNotice] = useState('');
  const [latestRefund, setLatestRefund] = useState(null);

  // Investigation
  const [investigationReason, setInvestigationReason] = useState('');
  const [investigationError, setInvestigationError] = useState('');
  const [investigationNotice, setInvestigationNotice] = useState('');

  // Retain an idempotency key for each exact refund payload.
  const refundIdempotencyRef = useRef(new Map());

  // Order details
  const orderQuery = useQuery({
    queryKey: ['admin-order', orderId],
    queryFn: () => getAdminOrderDetails(orderId),
    enabled: Boolean(orderId),
  });

  // Shipment details
  const shipmentQuery = useQuery({
    queryKey: ['admin-order-shipment', orderId],
    queryFn: async () => {
      try {
        return await getAdminOrderShipment(orderId);
      } catch (error) {
        if (error.response?.status === 404) {
          return null;
        }

        throw error;
      }
    },
    enabled: Boolean(orderId) && Boolean(orderQuery.data),
    retry: false,
  });

  const refreshShipment = async () => {
    await queryClient.invalidateQueries({
      queryKey: ['admin-order-shipment', orderId],
    });
  };

  const refreshOrderData = async () => {
    await Promise.all([
      queryClient.invalidateQueries({
        queryKey: ['admin-order', orderId],
      }),
      queryClient.invalidateQueries({
        queryKey: ['admin-orders'],
      }),
      queryClient.invalidateQueries({
        queryKey: ['admin-dashboard'],
      }),
    ]);
  };

  // Order status mutation
  const statusMutation = useMutation({
    mutationFn: () =>
      updateAdminOrderStatus(orderId, {
        status: selectedStatus,
        reason: reason.trim() || null,
      }),

    onSuccess: async () => {
      setShowStatusForm(false);
      setSelectedStatus('');
      setReason('');
      setActionError('');

      await refreshOrderData();
    },

    onError: (error) => {
      setActionError(
        getErrorMessage(
          error,
          'Unable to update order status. Please try again.',
        ),
      );
    },
  });

  // Create shipment
  const createShipmentMutation = useMutation({
    mutationFn: () => {
      const payload = {
        carrierName: shipmentForm.carrierName.trim(),
        trackingNumber: shipmentForm.trackingNumber.trim(),
        trackingUrl: shipmentForm.trackingUrl.trim() || null,
        estimatedDeliveryAt: shipmentForm.estimatedDeliveryAt || null,
        notes: shipmentForm.notes.trim() || null,
      };

      return createOrderShipment(orderId, payload);
    },

    onSuccess: async (shipment) => {
      queryClient.setQueryData(
        ['admin-order-shipment', orderId],
        shipment,
      );

      setShowShipmentForm(false);
      setShipmentFormError('');

      setShipmentForm({
        carrierName: '',
        trackingNumber: '',
        trackingUrl: '',
        estimatedDeliveryAt: '',
        notes: '',
      });

      await refreshShipment();
    },

    onError: (error) => {
      setShipmentFormError(
        getErrorMessage(
          error,
          'Unable to create shipment. Please try again.',
        ),
      );
    },
  });

  // Shipment status mutation
  const shipmentStatusMutation = useMutation({
    mutationFn: () =>
      updateOrderShipmentStatus(orderId, {
        status: selectedShipmentStatus,
        description: shipmentDescription.trim(),
        location: shipmentLocation.trim() || null,
      }),

    onSuccess: async (shipment) => {
      queryClient.setQueryData(
        ['admin-order-shipment', orderId],
        shipment,
      );

      setSelectedShipmentStatus('');
      setShipmentDescription('');
      setShipmentLocation('');
      setShipmentActionError('');

      await refreshShipment();
    },

    onError: (error) => {
      setShipmentActionError(
        getErrorMessage(
          error,
          'Unable to update shipment status. Please try again.',
        ),
      );
    },
  });

  // Create refund
  const refundMutation = useMutation({
    mutationFn: () => {
      const amount = Number(refundAmount);
      const reasonText = refundReason.trim();
      const signature = `${amount.toFixed(2)}|${reasonText}`;

      let idempotencyKey =
        refundIdempotencyRef.current.get(signature);

      if (!idempotencyKey) {
        idempotencyKey = getIdempotencyKey();
        refundIdempotencyRef.current.set(
          signature,
          idempotencyKey,
        );
      }

      return createOrderRefund(
        orderId,
        {
          amount: amount.toFixed(2),
          reason: reasonText,
        },
        idempotencyKey,
      );
    },

    onSuccess: async (refund) => {
      const signature =
        `${Number(refund.amount).toFixed(2)}|${refundReason.trim()}`;

      refundIdempotencyRef.current.delete(signature);

      setLatestRefund({
        ...refund,
        investigationOpened: false,
      });

      setRefundAmount('');
      setRefundReason('');
      setRefundError('');
      setRefundNotice('Refund request created successfully.');

      setInvestigationReason('');
      setInvestigationError('');
      setInvestigationNotice('');

      await refreshOrderData();
    },

    onError: (error) => {
      setRefundError(
        getErrorMessage(
          error,
          'Unable to create refund. Please try again.',
        ),
      );
    },
  });

  // Reconcile latest refund
  const reconcileRefundMutation = useMutation({
    mutationFn: () => {
      if (!latestRefund?.refundTranId) {
        throw new Error('Refund transaction information is unavailable.');
      }

      return reconcileRefund(latestRefund.refundTranId);
    },

    onSuccess: async () => {
      setRefundError('');
      setRefundNotice(
        'Reconciliation request completed. Order payment information is being refreshed.',
      );

      setLatestRefund((current) =>
        current
          ? {
              ...current,
              reconciliationRequested: true,
            }
          : current,
      );

      await refreshOrderData();
    },

    onError: (error) => {
      setRefundError(
        getErrorMessage(
          error,
          'Unable to reconcile refund. Please try again.',
        ),
      );
    },
  });

  // Open refund investigation
  const investigationMutation = useMutation({
    mutationFn: () => {
      if (!latestRefund?.refundTranId) {
        throw new Error('Refund transaction information is unavailable.');
      }

      return createRefundInvestigation(
        latestRefund.refundTranId,
        investigationReason.trim(),
      );
    },

    onSuccess: async () => {
      setInvestigationReason('');
      setInvestigationError('');
      setInvestigationNotice(
        'Refund investigation opened successfully.',
      );

      setLatestRefund((current) =>
        current
          ? {
              ...current,
              investigationOpened: true,
            }
          : current,
      );

      await queryClient.invalidateQueries({
        queryKey: ['admin-refund-investigations'],
      });
    },

    onError: (error) => {
      setInvestigationError(
        getErrorMessage(
          error,
          'Unable to open refund investigation. Please try again.',
        ),
      );
    },
  });

  // Loading
  if (orderQuery.isLoading) {
    return (
      <div className="space-y-5">
        <div className="h-8 w-48 animate-pulse rounded bg-brand-surface" />
        <div className="h-64 animate-pulse rounded-xl bg-white" />
        <div className="h-64 animate-pulse rounded-xl bg-white" />
      </div>
    );
  }

  // Error
  if (orderQuery.isError || !orderQuery.data) {
    return (
      <div className="rounded-xl border border-brand-border bg-white px-5 py-14 text-center">
        <AlertCircle size={28} className="mx-auto text-red-500" />

        <h1 className="mt-3 font-bold text-brand-dark">
          Unable to load order
        </h1>

        <p className="mt-1 text-sm text-brand-muted">
          The order may not exist, or you may not have permission to view it.
        </p>

        <button
          type="button"
          onClick={() => orderQuery.refetch()}
          className="mt-4 inline-flex items-center gap-2 text-sm font-semibold text-brand-orange"
        >
          <RefreshCw size={15} />
          Try again
        </button>

        <div>
          <Link
            to="/admin/orders"
            className="mt-4 inline-block text-sm font-semibold text-brand-dark underline"
          >
            Back to orders
          </Link>
        </div>
      </div>
    );
  }

  const order = orderQuery.data;
  const address = order.shippingAddress;
  const payment = order.payment;

  const availableOrderTransitions =
    orderTransitions[order.status] ?? [];

  const shipment = shipmentQuery.data;

  const availableShipmentTransitions = shipment
    ? shipmentTransitions[shipment.status] ?? []
    : [];

  const canCreateShipment =
    ['CONFIRMED', 'PROCESSING'].includes(order.status) &&
    !shipment;

  // Refund eligibility based on the actual order payment DTO.
  const amountPaid = Number(payment?.amountPaid ?? 0);
  const amountRefunded = Number(payment?.amountRefunded ?? 0);

  const refundableAmount = Math.max(
    0,
    amountPaid - amountRefunded,
  );

  const canRequestRefund =
    payment?.method === 'ONLINE' &&
    payment?.gateway === 'SSLCOMMERZ' &&
    ['PAID', 'PARTIALLY_REFUNDED'].includes(payment?.status) &&
    !['PENDING', 'CANCELLED'].includes(order.status) &&
    refundableAmount > 0;

  const refundAmountValue = Number(refundAmount);

  const isRefundAmountValid =
    /^\d+(\.\d{1,2})?$/.test(refundAmount.trim()) &&
    Number.isFinite(refundAmountValue) &&
    refundAmountValue >= 0.01 &&
    refundAmountValue <= refundableAmount;

  const canSubmitRefund =
    canRequestRefund &&
    isRefundAmountValid &&
    refundReason.trim().length >= 5 &&
    refundReason.trim().length <= 250;

  const canReconcileLatestRefund =
    Boolean(latestRefund?.refundTranId) &&
    Boolean(latestRefund?.refundRefId) &&
    ['INITIATED', 'PENDING'].includes(latestRefund.status) &&
    !latestRefund.reconciliationRequested;

  const canOpenLatestInvestigation =
    Boolean(latestRefund?.refundTranId) &&
    latestRefund.status === 'INITIATED' &&
    !latestRefund.refundRefId &&
    !latestRefund.investigationOpened;

  const startOrderStatusUpdate = (status) => {
    setSelectedStatus(status);
    setReason('');
    setActionError('');
    setShowStatusForm(true);
  };

  const updateShipmentForm = (field, value) => {
    setShipmentForm((current) => ({
      ...current,
      [field]: value,
    }));
  };

  return (
    <div className="space-y-6">
      {/* Header */}
      <div>
        <Link
          to="/admin/orders"
          className="inline-flex items-center gap-2 text-sm font-semibold text-brand-muted transition hover:text-brand-orange"
        >
          <ArrowLeft size={16} />
          Back to orders
        </Link>

        <div className="mt-4 flex flex-col justify-between gap-4 sm:flex-row sm:items-start">
          <div>
            <p className="text-sm font-medium text-brand-orange">
              Order management
            </p>

            <h1 className="mt-1 text-2xl font-bold tracking-tight text-brand-dark sm:text-3xl">
              {order.orderNumber}
            </h1>

            <p className="mt-2 text-sm text-brand-muted">
              Placed {formatDate(order.createdAt)}
            </p>
          </div>

          <span
            className={`inline-flex w-fit rounded-full px-3 py-1.5 text-xs font-semibold ${getOrderStatusStyle(order.status)}`}
          >
            {order.status?.replaceAll('_', ' ')}
          </span>
        </div>
      </div>

      {/* Order status */}
      <section className="rounded-xl border border-brand-border bg-white p-5">
        <div className="flex flex-col justify-between gap-4 lg:flex-row lg:items-center">
          <div>
            <h2 className="font-bold text-brand-dark">
              Order status
            </h2>

            <p className="mt-1 text-sm text-brand-muted">
              Current status: {order.status?.replaceAll('_', ' ')}
            </p>
          </div>

          {availableOrderTransitions.length > 0 && (
            <div className="flex flex-wrap gap-2">
              {availableOrderTransitions.map((status) => (
                <button
                  key={status}
                  type="button"
                  onClick={() => startOrderStatusUpdate(status)}
                  className={`rounded-lg px-4 py-2.5 text-sm font-semibold transition ${
                    status === 'CANCELLED'
                      ? 'border border-red-200 text-red-600 hover:bg-red-50'
                      : 'bg-brand-orange text-white hover:bg-brand-orange-dark'
                  }`}
                >
                  {orderStatusLabels[status]}
                </button>
              ))}
            </div>
          )}
        </div>

        {availableOrderTransitions.length === 0 && (
          <p className="mt-3 text-sm text-brand-muted">
            This order has reached a final status. No further status changes are available.
          </p>
        )}

        {showStatusForm && (
          <div className="mt-5 rounded-lg border border-brand-border bg-brand-surface p-4">
            <h3 className="font-semibold text-brand-dark">
              {orderStatusLabels[selectedStatus]}
            </h3>

            <p className="mt-1 text-sm text-brand-muted">
              {selectedStatus === 'CANCELLED'
                ? 'Confirm cancellation. The backend will verify payment and stock rules before applying it.'
                : 'Confirm that you want to change this order status.'}
            </p>

            <label
              htmlFor="status-reason"
              className="mt-4 block text-sm font-medium text-brand-dark"
            >
              Reason / note (optional)
            </label>

            <textarea
              id="status-reason"
              value={reason ?? ''}
              onChange={(event) => setReason(event.target.value)}
              maxLength={500}
              rows={3}
              placeholder="Add an optional note..."
              className="mt-2 w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none transition focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/15"
            />

            <p className="mt-1 text-right text-xs text-brand-muted">
              {reason.length}/500
            </p>

            {actionError && (
              <p className="mt-3 text-sm text-red-600">
                {actionError}
              </p>
            )}

            <div className="mt-4 flex flex-wrap justify-end gap-2">
              <button
                type="button"
                disabled={statusMutation.isPending}
                onClick={() => {
                  setShowStatusForm(false);
                  setActionError('');
                }}
                className="rounded-lg border border-brand-border bg-white px-4 py-2.5 text-sm font-semibold text-brand-dark hover:bg-brand-surface disabled:opacity-50"
              >
                Keep current status
              </button>

              <button
                type="button"
                disabled={statusMutation.isPending}
                onClick={() => statusMutation.mutate()}
                className={`rounded-lg px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-60 ${
                  selectedStatus === 'CANCELLED'
                    ? 'bg-red-600 hover:bg-red-700'
                    : 'bg-brand-orange hover:bg-brand-orange-dark'
                }`}
              >
                {statusMutation.isPending
                  ? 'Updating...'
                  : 'Confirm update'}
              </button>
            </div>
          </div>
        )}
      </section>

      {/* Shipment management */}
      <DetailCard title="Shipment management">
        {shipmentQuery.isLoading ? (
          <div className="space-y-3">
            <div className="h-5 w-40 animate-pulse rounded bg-brand-surface" />
            <div className="h-24 animate-pulse rounded-lg bg-brand-surface" />
          </div>
        ) : shipmentQuery.isError ? (
          <div className="rounded-lg border border-red-200 bg-red-50 p-4">
            <p className="text-sm text-red-700">
              Unable to load shipment information.
            </p>

            <button
              type="button"
              onClick={() => shipmentQuery.refetch()}
              className="mt-2 text-sm font-semibold text-red-700 underline"
            >
              Try again
            </button>
          </div>
        ) : shipment ? (
          <div className="space-y-5">
            <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-start">
              <div className="flex items-start gap-3">
                <div className="flex size-11 shrink-0 items-center justify-center rounded-lg bg-brand-surface">
                  <Truck size={22} className="text-brand-orange" />
                </div>

                <div>
                  <h3 className="font-bold text-brand-dark">
                    {shipment.carrierName}
                  </h3>

                  <p className="mt-1 text-sm text-brand-muted">
                    Tracking number: {shipment.trackingNumber}
                  </p>
                </div>
              </div>

              <span
                className={`inline-flex w-fit rounded-full px-3 py-1.5 text-xs font-semibold ${
                  shipmentStatusStyles[shipment.status] ||
                  'bg-gray-100 text-gray-600'
                }`}
              >
                {shipmentStatusLabels[shipment.status] ||
                  shipment.status}
              </span>
            </div>

            <div className="grid gap-x-8 sm:grid-cols-2">
              <InfoRow
                label="Estimated delivery"
                value={formatDate(shipment.estimatedDeliveryAt)}
              />

              <InfoRow
                label="Delivered at"
                value={formatDate(shipment.deliveredAt)}
              />

              <InfoRow
                label="Created"
                value={formatDate(shipment.createdAt)}
              />

              <InfoRow
                label="Last updated"
                value={formatDate(shipment.updatedAt)}
              />
            </div>

            {shipment.trackingUrl && (
              <a
                href={shipment.trackingUrl}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex items-center gap-2 text-sm font-semibold text-brand-orange hover:underline"
              >
                Open carrier tracking page
              </a>
            )}

            {shipment.notes && (
              <div className="rounded-lg bg-brand-surface p-3">
                <p className="text-xs font-semibold uppercase tracking-wide text-brand-muted">
                  Shipment notes
                </p>

                <p className="mt-1 whitespace-pre-wrap text-sm text-brand-dark">
                  {shipment.notes}
                </p>
              </div>
            )}

            {/* Shipment status update */}
            {availableShipmentTransitions.length > 0 && (
              <div className="border-t border-brand-border pt-5">
                <h3 className="font-semibold text-brand-dark">
                  Update shipment status
                </h3>

                <div className="mt-3 grid gap-3 sm:grid-cols-2">
                  <div>
                    <label
                      htmlFor="shipment-status"
                      className="mb-1.5 block text-sm font-medium text-brand-dark"
                    >
                      New status
                    </label>

                    <select
                      id="shipment-status"
                      value={selectedShipmentStatus ?? ''}
                      onChange={(event) => {
                        setSelectedShipmentStatus(event.target.value);
                        setShipmentActionError('');
                      }}
                      className="w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/15"
                    >
                      <option value="">Select a status</option>

                      {availableShipmentTransitions.map((status) => (
                        <option key={status} value={status}>
                          {shipmentStatusLabels[status]}
                        </option>
                      ))}
                    </select>
                  </div>

                  <FormField
                    id="shipment-location"
                    label="Current location"
                    value={shipmentLocation}
                    onChange={setShipmentLocation}
                    placeholder="e.g. Dhaka sorting center"
                    maxLength={200}
                  />
                </div>

                <div className="mt-3">
                  <label
                    htmlFor="shipment-description"
                    className="mb-1.5 block text-sm font-medium text-brand-dark"
                  >
                    Tracking update description
                    <span className="ml-1 text-red-500">*</span>
                  </label>

                  <textarea
                    id="shipment-description"
                    value={shipmentDescription ?? ''}
                    onChange={(event) =>
                      setShipmentDescription(event.target.value)
                    }
                    rows={3}
                    maxLength={500}
                    placeholder="Describe the shipment status update..."
                    className="w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/15"
                  />
                </div>

                {shipmentActionError && (
                  <p className="mt-3 text-sm text-red-600">
                    {shipmentActionError}
                  </p>
                )}

                <div className="mt-3 flex justify-end">
                  <button
                    type="button"
                    disabled={
                      shipmentStatusMutation.isPending ||
                      !selectedShipmentStatus ||
                      !shipmentDescription.trim()
                    }
                    onClick={() => shipmentStatusMutation.mutate()}
                    className="rounded-lg bg-brand-orange px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-50"
                  >
                    {shipmentStatusMutation.isPending
                      ? 'Updating shipment...'
                      : 'Update shipment'}
                  </button>
                </div>
              </div>
            )}

            {availableShipmentTransitions.length === 0 && (
              <p className="border-t border-brand-border pt-4 text-sm text-brand-muted">
                This shipment has reached a final status. No further status changes are available.
              </p>
            )}

            {/* Tracking history */}
            <div className="border-t border-brand-border pt-5">
              <h3 className="font-semibold text-brand-dark">
                Shipment tracking history
              </h3>

              {shipment.trackingHistory?.length ? (
                <div className="mt-4 space-y-5">
                  {shipment.trackingHistory.map((event, index) => (
                    <div
                      key={event.id ?? `${event.createdAt}-${index}`}
                      className="flex gap-3"
                    >
                      <div className="flex size-9 shrink-0 items-center justify-center rounded-full bg-brand-surface">
                        {event.status === 'DELIVERED' ? (
                          <CheckCircle2
                            size={17}
                            className="text-emerald-600"
                          />
                        ) : (
                          <Clock3
                            size={17}
                            className="text-brand-muted"
                          />
                        )}
                      </div>

                      <div className="min-w-0 flex-1">
                        <p className="font-semibold text-brand-dark">
                          {shipmentStatusLabels[event.status] ||
                            event.status?.replaceAll('_', ' ')}
                        </p>

                        {event.description && (
                          <p className="mt-1 text-sm text-brand-muted">
                            {event.description}
                          </p>
                        )}

                        {event.location && (
                          <p className="mt-1 flex items-center gap-1 text-xs text-brand-muted">
                            <MapPin size={13} />
                            {event.location}
                          </p>
                        )}

                        <p className="mt-1 text-xs text-brand-muted">
                          {formatDate(event.createdAt)}
                          {event.createdByName
                            ? ` · ${event.createdByName}`
                            : ''}
                        </p>
                      </div>
                    </div>
                  ))}
                </div>
              ) : (
                <p className="mt-3 text-sm text-brand-muted">
                  No tracking events are available yet.
                </p>
              )}
            </div>
          </div>
        ) : (
          <div>
            <div className="flex items-start gap-3">
              <div className="flex size-10 shrink-0 items-center justify-center rounded-lg bg-brand-surface">
                <Truck size={20} className="text-brand-muted" />
              </div>

              <div>
                <h3 className="font-semibold text-brand-dark">
                  No shipment created
                </h3>

                <p className="mt-1 text-sm text-brand-muted">
                  Create a shipment after confirming the order or starting its processing.
                </p>
              </div>
            </div>

            {canCreateShipment ? (
              <button
                type="button"
                onClick={() => {
                  setShipmentFormError('');
                  setShowShipmentForm((current) => !current);
                }}
                className="mt-4 rounded-lg bg-brand-orange px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-orange-dark"
              >
                {showShipmentForm ? 'Close form' : 'Create shipment'}
              </button>
            ) : (
              <p className="mt-4 text-sm text-brand-muted">
                Shipment creation is available when the order status is CONFIRMED or PROCESSING.
              </p>
            )}

            {showShipmentForm && canCreateShipment && (
              <form
                className="mt-5 space-y-4 rounded-lg border border-brand-border bg-brand-surface p-4"
                onSubmit={(event) => {
                  event.preventDefault();
                  setShipmentFormError('');
                  createShipmentMutation.mutate();
                }}
              >
                <h3 className="font-semibold text-brand-dark">
                  Shipment details
                </h3>

                <div className="grid gap-4 sm:grid-cols-2">
                  <FormField
                    id="carrier-name"
                    label="Carrier name"
                    value={shipmentForm.carrierName}
                    onChange={(value) =>
                      updateShipmentForm('carrierName', value)
                    }
                    placeholder="e.g. Sundarban Courier"
                    required
                    maxLength={100}
                  />

                  <FormField
                    id="tracking-number"
                    label="Tracking number"
                    value={shipmentForm.trackingNumber}
                    onChange={(value) =>
                      updateShipmentForm('trackingNumber', value)
                    }
                    placeholder="Enter tracking number"
                    required
                    maxLength={150}
                  />

                  <FormField
                    id="tracking-url"
                    label="Tracking URL"
                    value={shipmentForm.trackingUrl}
                    onChange={(value) =>
                      updateShipmentForm('trackingUrl', value)
                    }
                    placeholder="https://carrier.example/track"
                    maxLength={500}
                  />

                  <FormField
                    id="estimated-delivery"
                    label="Estimated delivery"
                    type="datetime-local"
                    value={shipmentForm.estimatedDeliveryAt}
                    onChange={(value) =>
                      updateShipmentForm('estimatedDeliveryAt', value)
                    }
                  />
                </div>

                <div>
                  <label
                    htmlFor="shipment-notes"
                    className="mb-1.5 block text-sm font-medium text-brand-dark"
                  >
                    Notes
                  </label>

                  <textarea
                    id="shipment-notes"
                    value={shipmentForm.notes ?? ''}
                    onChange={(event) =>
                      updateShipmentForm('notes', event.target.value)
                    }
                    rows={3}
                    maxLength={1000}
                    placeholder="Optional shipment notes..."
                    className="w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/15"
                  />
                </div>

                {shipmentFormError && (
                  <p className="text-sm text-red-600">
                    {shipmentFormError}
                  </p>
                )}

                <div className="flex justify-end gap-2">
                  <button
                    type="button"
                    disabled={createShipmentMutation.isPending}
                    onClick={() => {
                      setShowShipmentForm(false);
                      setShipmentFormError('');
                    }}
                    className="rounded-lg border border-brand-border bg-white px-4 py-2.5 text-sm font-semibold text-brand-dark hover:bg-brand-surface disabled:opacity-50"
                  >
                    Cancel
                  </button>

                  <button
                    type="submit"
                    disabled={
                      createShipmentMutation.isPending ||
                      !shipmentForm.carrierName.trim() ||
                      !shipmentForm.trackingNumber.trim()
                    }
                    className="rounded-lg bg-brand-orange px-4 py-2.5 text-sm font-semibold text-white hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-50"
                  >
                    {createShipmentMutation.isPending
                      ? 'Creating...'
                      : 'Create shipment'}
                  </button>
                </div>
              </form>
            )}
          </div>
        )}
      </DetailCard>

      {/* Customer and address */}
      <div className="grid gap-5 xl:grid-cols-2">
        <DetailCard title="Customer information">
          <InfoRow label="Name" value={order.customerName} />
          <InfoRow label="Email" value={order.customerEmail} />
          <InfoRow label="Order number" value={order.orderNumber} />
          <InfoRow
            label="Last updated"
            value={formatDate(order.updatedAt)}
          />
        </DetailCard>

        <DetailCard title="Shipping address">
          {address ? (
            <div className="flex gap-3">
              <MapPin
                size={19}
                className="mt-0.5 shrink-0 text-brand-orange"
              />

              <div className="space-y-1 text-sm text-brand-dark">
                <p className="font-semibold">{address.fullName}</p>
                <p>{address.phone}</p>
                <p>{address.addressLine}</p>

                <p>
                  {[address.area, address.city, address.district]
                    .filter(Boolean)
                    .join(', ')}
                </p>

                <p>
                  {[address.division, address.postalCode, address.country]
                    .filter(Boolean)
                    .join(', ')}
                </p>

                {order.shippingMethodName && (
                  <p className="pt-2 font-medium">
                    Shipping: {order.shippingMethodName}
                  </p>
                )}
              </div>
            </div>
          ) : (
            <p className="text-sm text-brand-muted">
              No shipping address information available.
            </p>
          )}
        </DetailCard>
      </div>

      {/* Order items */}
      <DetailCard title="Order items">
        <div className="divide-y divide-brand-border">
          {(order.items ?? []).map((item) => (
            <div
              key={`${item.productId}-${item.sku}`}
              className="flex flex-col gap-3 py-4 sm:flex-row sm:items-center"
            >
              <div className="flex size-14 shrink-0 items-center justify-center overflow-hidden rounded-lg bg-brand-surface">
                {item.productImageUrl ? (
                  <img width={240} height={240}
                    src={item.productImageUrl}
                    alt={item.productName}
                    className="size-full object-contain"
                  />
                ) : (
                  <Package
                    size={23}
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

                <p className="mt-1 text-xs text-brand-muted">
                  {formatCurrency(item.unitPrice)} × {item.quantity}
                </p>
              </div>

              <p className="font-bold text-brand-dark sm:text-right">
                {formatCurrency(item.lineTotal)}
              </p>
            </div>
          ))}
        </div>
      </DetailCard>

      {/* Refund management */}
      <DetailCard title="Refund management">
        <div className="space-y-5">
          <div className="grid gap-3 sm:grid-cols-3">
            <div className="rounded-lg bg-brand-surface p-4">
              <p className="text-xs font-medium text-brand-muted">
                Amount paid
              </p>

              <p className="mt-1 text-lg font-bold text-brand-dark">
                {formatCurrency(amountPaid)}
              </p>
            </div>

            <div className="rounded-lg bg-brand-surface p-4">
              <p className="text-xs font-medium text-brand-muted">
                Amount refunded
              </p>

              <p className="mt-1 text-lg font-bold text-brand-dark">
                {formatCurrency(amountRefunded)}
              </p>
            </div>

            <div className="rounded-lg bg-brand-surface p-4">
              <p className="text-xs font-medium text-brand-muted">
                Remaining refundable
              </p>

              <p className="mt-1 text-lg font-bold text-brand-orange">
                {formatCurrency(refundableAmount)}
              </p>
            </div>
          </div>

          {!payment ? (
            <p className="text-sm text-brand-muted">
              No payment record is available for this order.
            </p>
          ) : !canRequestRefund ? (
            <div className="rounded-lg border border-brand-border bg-brand-surface p-4">
              <p className="font-semibold text-brand-dark">
                Refund unavailable
              </p>

              <p className="mt-1 text-sm text-brand-muted">
                Refunds are available only for eligible paid SSLCOMMERZ online orders with a refundable balance.
              </p>
            </div>
          ) : (
            <form
              onSubmit={(event) => {
                event.preventDefault();
                setRefundError('');
                setRefundNotice('');
                refundMutation.mutate();
              }}
              className="space-y-4 rounded-lg border border-brand-border p-4"
            >
              <div>
                <h3 className="font-semibold text-brand-dark">
                  Create refund
                </h3>

                <p className="mt-1 text-sm text-brand-muted">
                  Enter the amount and a reason for this refund. The backend will verify the refundable balance before processing.
                </p>
              </div>

              <div className="grid gap-4 sm:grid-cols-2">
                <div>
                  <label
                    htmlFor="refund-amount"
                    className="mb-1.5 block text-sm font-medium text-brand-dark"
                  >
                    Refund amount ({payment.currency || 'BDT'})
                  </label>

                  <input
                    id="refund-amount"
                    type="number"
                    min="0.01"
                    max={refundableAmount}
                    step="0.01"
                    value={refundAmount ?? ''}
                    onChange={(event) => {
                      setRefundAmount(event.target.value);
                      setRefundError('');
                      setRefundNotice('');
                    }}
                    placeholder="Enter refund amount"
                    className="w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/15"
                    required
                  />

                  <p className="mt-1 text-xs text-brand-muted">
                    Maximum based on payment totals: {formatCurrency(refundableAmount)}
                  </p>
                </div>

                <div>
                  <label
                    htmlFor="refund-reason"
                    className="mb-1.5 block text-sm font-medium text-brand-dark"
                  >
                    Refund reason
                  </label>

                  <input
                    id="refund-reason"
                    type="text"
                    minLength={5}
                    maxLength={250}
                    value={refundReason ?? ''}
                    onChange={(event) => {
                      setRefundReason(event.target.value);
                      setRefundError('');
                      setRefundNotice('');
                    }}
                    placeholder="Enter the reason"
                    className="w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/15"
                    required
                  />

                  <p className="mt-1 text-xs text-brand-muted">
                    {refundReason.length}/250 characters
                  </p>
                </div>
              </div>

              {refundError && (
                <p role="alert" className="text-sm text-red-600">
                  {refundError}
                </p>
              )}

              {refundNotice && (
                <p role="status" className="text-sm text-emerald-700">
                  {refundNotice}
                </p>
              )}

              <div className="flex justify-end">
                <button
                  type="submit"
                  disabled={
                    !canSubmitRefund ||
                    refundMutation.isPending
                  }
                  className="rounded-lg bg-brand-orange px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-50"
                >
                  {refundMutation.isPending
                    ? 'Creating refund...'
                    : 'Create refund'}
                </button>
              </div>
            </form>
          )}

          {/* Latest refund created during this page session */}
          {latestRefund && (
            <div className="space-y-4 rounded-lg border border-brand-border p-4">
              <div className="flex flex-col justify-between gap-2 sm:flex-row sm:items-center">
                <div>
                  <h3 className="font-semibold text-brand-dark">
                    Latest refund request
                  </h3>

                  <p className="mt-1 text-xs text-brand-muted">
                    Created {formatDate(latestRefund.createdAt)}
                  </p>
                </div>

                <span
                  className={`inline-flex w-fit rounded-full px-3 py-1.5 text-xs font-semibold ${getRefundStatusStyle(latestRefund.status)}`}
                >
                  {latestRefund.status}
                </span>
              </div>

              <div className="grid gap-x-8 sm:grid-cols-2">
                <InfoRow
                  label="Refund transaction ID"
                  value={latestRefund.refundTranId}
                />

                <InfoRow
                  label="Gateway refund reference"
                  value={latestRefund.refundRefId || 'Not assigned yet'}
                />

                <InfoRow
                  label="Refund amount"
                  value={formatCurrency(latestRefund.amount)}
                />

                <InfoRow
                  label="Currency"
                  value={latestRefund.currency}
                />
              </div>

              {canReconcileLatestRefund && (
                <div>
                  <button
                    type="button"
                    disabled={reconcileRefundMutation.isPending}
                    onClick={() => {
                      setRefundError('');
                      setRefundNotice('');
                      reconcileRefundMutation.mutate();
                    }}
                    className="rounded-lg border border-brand-border px-4 py-2.5 text-sm font-semibold text-brand-dark transition hover:bg-brand-surface disabled:opacity-50"
                  >
                    {reconcileRefundMutation.isPending
                      ? 'Reconciling...'
                      : 'Reconcile refund'}
                  </button>
                </div>
              )}

              {canOpenLatestInvestigation && (
                <div className="space-y-3 border-t border-brand-border pt-4">
                  <div>
                    <h4 className="font-semibold text-brand-dark">
                      Refund investigation
                    </h4>

                    <p className="mt-1 text-sm text-brand-muted">
                      This refund has no gateway refund reference yet. You can open an investigation for this unresolved refund.
                    </p>
                  </div>

                  <div>
                    <label
                      htmlFor="investigation-reason"
                      className="mb-1.5 block text-sm font-medium text-brand-dark"
                    >
                      Investigation reason
                    </label>

                    <textarea
                      id="investigation-reason"
                      rows={3}
                      maxLength={500}
                      value={investigationReason ?? ''}
                      onChange={(event) => {
                        setInvestigationReason(event.target.value);
                        setInvestigationError('');
                      }}
                      placeholder="Explain why this refund needs investigation..."
                      className="w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/15"
                    />

                    <p className="mt-1 text-right text-xs text-brand-muted">
                      {investigationReason.length}/500
                    </p>
                  </div>

                  {investigationError && (
                    <p role="alert" className="text-sm text-red-600">
                      {investigationError}
                    </p>
                  )}

                  {investigationNotice && (
                    <p role="status" className="text-sm text-emerald-700">
                      {investigationNotice}
                    </p>
                  )}

                  <button
                    type="button"
                    disabled={
                      investigationMutation.isPending ||
                      investigationReason.trim().length < 1 ||
                      investigationReason.trim().length > 500
                    }
                    onClick={() => investigationMutation.mutate()}
                    className="rounded-lg border border-brand-border px-4 py-2.5 text-sm font-semibold text-brand-dark transition hover:bg-brand-surface disabled:cursor-not-allowed disabled:opacity-50"
                  >
                    {investigationMutation.isPending
                      ? 'Opening investigation...'
                      : 'Open investigation'}
                  </button>
                </div>
              )}

              {latestRefund.investigationOpened && (
                <p className="text-sm text-emerald-700">
                  Investigation opened. You can view it from the Refund Investigations page.
                  {' '}
                  <Link
                    to="/admin/refund-investigations"
                    className="font-semibold underline"
                  >
                    View investigations
                  </Link>
                </p>
              )}

              {latestRefund.reconciliationRequested && (
                <p className="text-sm text-brand-muted">
                  Reconciliation was requested. Refresh the order details to see the latest payment totals.
                </p>
              )}
            </div>
          )}

          <p className="text-xs text-brand-muted">
            Only the latest refund created during this page session is shown. Previous refund transactions are not included because the backend currently has no refund history endpoint.
          </p>
        </div>
      </DetailCard>

      {/* Payment and summary */}
      <div className="grid gap-5 xl:grid-cols-2">
        <DetailCard title="Payment information">
          {payment ? (
            <>
              <InfoRow label="Method" value={payment.method} />

              <InfoRow
                label="Gateway"
                value={payment.gateway || '—'}
              />

              <InfoRow
                label="Payment status"
                value={payment.status}
              />

              <InfoRow
                label="Amount"
                value={formatCurrency(payment.amount)}
              />

              <InfoRow
                label="Amount paid"
                value={formatCurrency(payment.amountPaid)}
              />

              <InfoRow
                label="Amount refunded"
                value={formatCurrency(payment.amountRefunded)}
              />

              <InfoRow
                label="Currency"
                value={payment.currency}
              />

              <InfoRow
                label="Paid at"
                value={formatDate(payment.paidAt)}
              />
            </>
          ) : (
            <p className="text-sm text-brand-muted">
              No payment record is available for this order.
            </p>
          )}
        </DetailCard>

        <DetailCard title="Order summary">
          <InfoRow
            label="Subtotal"
            value={formatCurrency(order.subtotal)}
          />

          <InfoRow
            label="Shipping"
            value={formatCurrency(order.shippingCost)}
          />

          <InfoRow
            label="Discount"
            value={formatCurrency(order.discountAmount)}
          />

          <div className="mt-2 border-t border-brand-border pt-3">
            <div className="flex items-center justify-between gap-4">
              <span className="font-semibold text-brand-dark">
                Total
              </span>

              <span className="text-lg font-bold text-brand-orange">
                {formatCurrency(order.totalAmount)}
              </span>
            </div>

            <p className="mt-1 text-right text-xs text-brand-muted">
              {order.currency || 'BDT'}
            </p>
          </div>
        </DetailCard>
      </div>

      {/* Order status history */}
      <DetailCard title="Status history">
        {order.statusHistory?.length ? (
          <div className="space-y-5">
            {order.statusHistory.map((history, index) => (
              <div
                key={`${history.createdAt}-${index}`}
                className="flex gap-3"
              >
                <div className="flex size-9 shrink-0 items-center justify-center rounded-full bg-brand-surface">
                  {history.newStatus === 'DELIVERED' ? (
                    <CheckCircle2
                      size={17}
                      className="text-emerald-600"
                    />
                  ) : history.newStatus === 'SHIPPED' ? (
                    <Truck
                      size={17}
                      className="text-indigo-600"
                    />
                  ) : (
                    <Clock3
                      size={17}
                      className="text-brand-muted"
                    />
                  )}
                </div>

                <div className="min-w-0 flex-1">
                  <p className="font-semibold text-brand-dark">
                    {history.previousStatus
                      ? `${history.previousStatus} → ${history.newStatus}`
                      : history.newStatus}
                  </p>

                  <p className="mt-1 text-xs text-brand-muted">
                    {formatDate(history.createdAt)}
                    {history.changedBy
                      ? ` · ${history.changedBy}`
                      : ''}
                    {history.actorType
                      ? ` · ${history.actorType}`
                      : ''}
                  </p>

                  {history.reason && (
                    <p className="mt-2 text-sm text-brand-muted">
                      {history.reason}
                    </p>
                  )}
                </div>
              </div>
            ))}
          </div>
        ) : (
          <p className="text-sm text-brand-muted">
            No status history is available.
          </p>
        )}
      </DetailCard>
    </div>
  );
}

export default AdminOrderDetailsPage;
