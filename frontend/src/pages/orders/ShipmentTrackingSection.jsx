import { useQuery } from '@tanstack/react-query';

import {
  AlertCircle,
  CheckCircle2,
  Clock3,
  ExternalLink,
  LoaderCircle,
  MapPin,
  Package,
  Truck,
} from 'lucide-react';

import { getCustomerShipment } from '../../api/shipmentApi';

function formatDate(value) {
  if (!value) return 'Not available';

  const date = new Date(value);

  if (Number.isNaN(date.getTime())) return 'Not available';

  return new Intl.DateTimeFormat('en-BD', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date);
}

function formatStatus(status) {
  return (status || 'UNKNOWN').replaceAll('_', ' ');
}

function getStatusClass(status) {
  switch (status) {
    case 'DELIVERED':
      return 'bg-green-50 text-green-700';

    case 'FAILED':
    case 'RETURNED':
    case 'CANCELLED':
      return 'bg-red-50 text-red-700';

    case 'SHIPPED':
    case 'IN_TRANSIT':
    case 'OUT_FOR_DELIVERY':
      return 'bg-blue-50 text-blue-700';

    case 'PREPARING':
      return 'bg-orange-50 text-orange-700';

    default:
      return 'bg-brand-surface text-brand-muted';
  }
}

function getErrorMessage(error) {
  return getApiErrorMessage(error, 'We could not complete that action. Please try again.');
}

function TrackingEvent({ event, isLast }) {
  const isDelivered = event.status === 'DELIVERED';

  return (
    <div className="relative flex gap-4">
      <div className="relative flex shrink-0 flex-col items-center">
        <div
          className={`flex size-9 items-center justify-center rounded-full ${
            isDelivered
              ? 'bg-green-100 text-green-700'
              : 'bg-orange-50 text-brand-orange'
          }`}
        >
          {isDelivered ? (
            <CheckCircle2 size={18} />
          ) : (
            <Package size={18} />
          )}
        </div>

        {!isLast && (
          <div className="my-1 min-h-8 w-px flex-1 bg-brand-border" />
        )}
      </div>

      <div className={`min-w-0 flex-1 ${isLast ? 'pb-0' : 'pb-6'}`}>
        <div className="flex flex-wrap items-center gap-2">
          <span className="text-sm font-semibold text-brand-dark">
            {formatStatus(event.status)}
          </span>

          {isDelivered && (
            <span className="rounded-full bg-green-50 px-2 py-0.5 text-xs font-medium text-green-700">
              Completed
            </span>
          )}
        </div>

        {event.description && (
          <p className="mt-1 text-sm leading-6 text-brand-muted">
            {event.description}
          </p>
        )}

        {event.location && (
          <p className="mt-2 flex items-center gap-1.5 text-xs text-brand-muted">
            <MapPin size={13} />
            {event.location}
          </p>
        )}

        <p className="mt-2 text-xs text-brand-muted">
          {formatDate(event.createdAt)}
          {event.createdByName
            ? ` · Updated by ${event.createdByName}`
            : ''}
        </p>
      </div>
    </div>
  );
}

function ShipmentTrackingSection({ orderId }) {
  const {
    data: shipment,
    isLoading,
    isError,
    error,
    refetch,
    isRefetching,
  } = useQuery({
    queryKey: ['shipment', orderId],
    queryFn: () => getCustomerShipment(orderId),
    enabled: Boolean(orderId),
    retry: (failureCount, error) => {
      if (error.response?.status === 404) return false;
      return failureCount < 2;
    },
  });

  if (isLoading) {
    return (
      <section className="rounded-xl border border-brand-border bg-white p-5 sm:p-6">
        <div className="flex items-center gap-2">
          <Truck size={19} className="text-brand-orange" />

          <h2 className="text-lg font-semibold text-brand-dark">
            Shipment Tracking
          </h2>
        </div>

        <div className="flex items-center gap-3 py-8 text-sm text-brand-muted">
          <LoaderCircle
            size={19}
            className="animate-spin text-brand-orange"
          />
          Loading shipment information...
        </div>
      </section>
    );
  }

  if (isError && error.response?.status === 404) {
    return (
      <section className="rounded-xl border border-brand-border bg-white p-5 sm:p-6">
        <div className="flex items-center gap-2">
          <Truck size={19} className="text-brand-orange" />

          <h2 className="text-lg font-semibold text-brand-dark">
            Shipment Tracking
          </h2>
        </div>

        <div className="mt-5 flex gap-3 rounded-lg bg-brand-surface p-4">
          <Clock3
            size={20}
            className="mt-0.5 shrink-0 text-brand-muted"
          />

          <div>
            <p className="text-sm font-semibold text-brand-dark">
              Shipment not created yet
            </p>

            <p className="mt-1 text-sm leading-6 text-brand-muted">
              Your order has not been handed over for shipping yet.
              Tracking information will appear here once the shipment
              is created.
            </p>
          </div>
        </div>
      </section>
    );
  }

  if (isError) {
    return (
      <section className="rounded-xl border border-brand-border bg-white p-5 sm:p-6">
        <div className="flex items-center gap-2">
          <Truck size={19} className="text-brand-orange" />

          <h2 className="text-lg font-semibold text-brand-dark">
            Shipment Tracking
          </h2>
        </div>

        <div className="mt-5 rounded-lg border border-red-200 bg-red-50 p-4">
          <div className="flex gap-2 text-sm text-red-700">
            <AlertCircle size={18} className="shrink-0" />
            <p>{getErrorMessage(error)}</p>
          </div>

          <button
            type="button"
            onClick={() => refetch()}
            disabled={isRefetching}
            className="mt-3 text-sm font-semibold text-red-700 underline disabled:opacity-50"
          >
            Try again
          </button>
        </div>
      </section>
    );
  }

  if (!shipment) return null;

  const trackingHistory = shipment.trackingHistory || [];

  return (
    <section className="rounded-xl border border-brand-border bg-white p-5 sm:p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          <Truck size={19} className="text-brand-orange" />

          <h2 className="text-lg font-semibold text-brand-dark">
            Shipment Tracking
          </h2>
        </div>

        <span
          className={`rounded-full px-3 py-1 text-xs font-semibold ${getStatusClass(shipment.status)}`}
        >
          {formatStatus(shipment.status)}
        </span>
      </div>

      <div className="mt-5 grid gap-4 rounded-lg bg-brand-surface p-4 sm:grid-cols-2">
        <div>
          <p className="text-xs text-brand-muted">
            Delivery carrier
          </p>

          <p className="mt-1 text-sm font-semibold text-brand-dark">
            {shipment.carrierName}
          </p>
        </div>

        <div>
          <p className="text-xs text-brand-muted">
            Tracking number
          </p>

          <p className="mt-1 break-all text-sm font-semibold text-brand-dark">
            {shipment.trackingNumber}
          </p>
        </div>

        <div>
          <p className="text-xs text-brand-muted">
            Estimated delivery
          </p>

          <p className="mt-1 text-sm font-semibold text-brand-dark">
            {formatDate(shipment.estimatedDeliveryAt)}
          </p>
        </div>

        {shipment.deliveredAt && (
          <div>
            <p className="text-xs text-brand-muted">
              Delivered at
            </p>

            <p className="mt-1 text-sm font-semibold text-green-700">
              {formatDate(shipment.deliveredAt)}
            </p>
          </div>
        )}
      </div>

      {shipment.trackingUrl && (
        <a
          href={shipment.trackingUrl}
          target="_blank"
          rel="noopener noreferrer"
          className="mt-4 inline-flex items-center gap-2 text-sm font-semibold text-brand-orange transition hover:text-brand-orange-dark"
        >
          Track on carrier website
          <ExternalLink size={15} />
        </a>
      )}

      {shipment.notes && (
        <div className="mt-4 rounded-lg border border-brand-border p-4">
          <p className="text-xs font-semibold text-brand-muted">
            Shipment notes
          </p>

          <p className="mt-1 whitespace-pre-wrap text-sm leading-6 text-brand-dark">
            {shipment.notes}
          </p>
        </div>
      )}

      <div className="mt-6 border-t border-brand-border pt-5">
        <h3 className="mb-5 text-sm font-semibold text-brand-dark">
          Tracking History
        </h3>

        {trackingHistory.length === 0 ? (
          <p className="text-sm text-brand-muted">
            No tracking updates are available yet.
          </p>
        ) : (
          <div>
            {trackingHistory.map((event, index) => (
              <TrackingEvent
                key={event.id}
                event={event}
                isLast={index === trackingHistory.length - 1}
              />
            ))}
          </div>
        )}
      </div>
    </section>
  );
}

export default ShipmentTrackingSection;
