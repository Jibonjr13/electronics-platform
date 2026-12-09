import { useQuery } from '@tanstack/react-query';
import {
  AlertCircle,
  CheckCircle2,
  Clock3,
  LoaderCircle,
  MapPin,
  Package,
  Truck,
} from 'lucide-react';

import {
  getCustomerShipment,
  getShipmentTrackingHistory,
} from '../../api/shipmentApi';

function formatDate(value) {
  if (!value) return 'Not available';

  const date = new Date(value);

  if (Number.isNaN(date.getTime())) return 'Not available';

  return new Intl.DateTimeFormat('en-BD', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date);
}

function getStatusStyle(status) {
  const styles = {
    PENDING: 'bg-amber-50 text-amber-700',
    PREPARING: 'bg-blue-50 text-blue-700',
    SHIPPED: 'bg-indigo-50 text-indigo-700',
    IN_TRANSIT: 'bg-violet-50 text-violet-700',
    OUT_FOR_DELIVERY: 'bg-orange-50 text-orange-700',
    DELIVERED: 'bg-emerald-50 text-emerald-700',
    FAILED: 'bg-red-50 text-red-700',
    RETURNED: 'bg-red-50 text-red-700',
    CANCELLED: 'bg-gray-100 text-gray-600',
  };

  return styles[status] || 'bg-brand-surface text-brand-muted';
}

function ShipmentTrackingSection({ orderId }) {
  const shipmentQuery = useQuery({
    queryKey: ['customer-shipment', orderId],
    queryFn: () => getCustomerShipment(orderId),
    enabled: Boolean(orderId),
    retry: (failureCount, error) => {
      if (error.response?.status === 404) return false;
      return failureCount < 1;
    },
  });

  const shipment = shipmentQuery.data;

  const trackingQuery = useQuery({
    queryKey: ['shipment-tracking', orderId],
    queryFn: () => getShipmentTrackingHistory(orderId),
    enabled: Boolean(orderId) && Boolean(shipment),
  });

  if (shipmentQuery.isLoading) {
    return (
      <section className="rounded-xl border border-brand-border bg-white p-5 sm:p-6">
        <div className="flex items-center gap-2">
          <Truck size={19} className="text-brand-orange" />
          <h2 className="text-lg font-semibold text-brand-dark">
            Shipment Tracking
          </h2>
        </div>

        <div className="mt-6 flex items-center gap-3 text-sm text-brand-muted">
          <LoaderCircle size={19} className="animate-spin" />
          Loading shipment information...
        </div>
      </section>
    );
  }

  if (shipmentQuery.isError) {
    if (shipmentQuery.error.response?.status === 404) {
      return (
        <section className="rounded-xl border border-brand-border bg-white p-5 sm:p-6">
          <div className="flex items-center gap-2">
            <Truck size={19} className="text-brand-orange" />
            <h2 className="text-lg font-semibold text-brand-dark">
              Shipment Tracking
            </h2>
          </div>

          <div className="mt-5 rounded-lg bg-brand-surface p-4">
            <p className="text-sm font-semibold text-brand-dark">
              Shipment not created yet
            </p>
            <p className="mt-1 text-sm leading-6 text-brand-muted">
              Tracking information will appear here once your order has
              been prepared for delivery.
            </p>
          </div>
        </section>
      );
    }

    return (
      <section className="rounded-xl border border-brand-border bg-white p-5 sm:p-6">
        <div className="flex items-center gap-2">
          <AlertCircle size={19} className="text-red-500" />
          <h2 className="text-lg font-semibold text-brand-dark">
            Shipment Tracking
          </h2>
        </div>

        <p className="mt-4 text-sm text-red-600">
          Unable to load shipment information.
        </p>

        <button
          type="button"
          onClick={() => shipmentQuery.refetch()}
          className="mt-3 text-sm font-semibold text-brand-orange hover:underline"
        >
          Try again
        </button>
      </section>
    );
  }

  if (!shipment) return null;

  const history = Array.isArray(trackingQuery.data)
    ? trackingQuery.data
    : shipment.trackingHistory || [];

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
          className={`inline-flex rounded-full px-3 py-1 text-xs font-semibold ${getStatusStyle(shipment.status)}`}
        >
          {shipment.status?.replaceAll('_', ' ')}
        </span>
      </div>

      <div className="mt-5 grid gap-4 rounded-lg bg-brand-surface p-4 sm:grid-cols-2">
        <div>
          <p className="text-xs text-brand-muted">Carrier</p>
          <p className="mt-1 text-sm font-semibold text-brand-dark">
            {shipment.carrierName || 'Not available'}
          </p>
        </div>

        <div>
          <p className="text-xs text-brand-muted">Tracking number</p>
          <p className="mt-1 break-all text-sm font-semibold text-brand-dark">
            {shipment.trackingNumber || 'Not available'}
          </p>
        </div>

        <div>
          <p className="text-xs text-brand-muted">Estimated delivery</p>
          <p className="mt-1 text-sm font-semibold text-brand-dark">
            {formatDate(shipment.estimatedDeliveryAt)}
          </p>
        </div>

        {shipment.deliveredAt && (
          <div>
            <p className="text-xs text-brand-muted">Delivered at</p>
            <p className="mt-1 text-sm font-semibold text-brand-dark">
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
          className="mt-4 inline-flex items-center gap-2 text-sm font-semibold text-brand-orange hover:underline"
        >
          Track on carrier website
          <Truck size={16} />
        </a>
      )}

      {shipment.notes && (
        <p className="mt-4 text-sm leading-6 text-brand-muted">
          {shipment.notes}
        </p>
      )}

      <div className="mt-6 border-t border-brand-border pt-5">
        <h3 className="font-semibold text-brand-dark">
          Tracking history
        </h3>

        {trackingQuery.isLoading ? (
          <div className="mt-4 flex items-center gap-2 text-sm text-brand-muted">
            <LoaderCircle size={17} className="animate-spin" />
            Loading tracking history...
          </div>
        ) : trackingQuery.isError ? (
          <p className="mt-4 text-sm text-red-600">
            Unable to load tracking history.
          </p>
        ) : history.length === 0 ? (
          <p className="mt-4 text-sm text-brand-muted">
            No tracking events are available yet.
          </p>
        ) : (
          <div className="mt-5 space-y-5">
            {history.map((event, index) => (
              <div
                key={event.id ?? `${event.createdAt}-${index}`}
                className="flex gap-3"
              >
                <div className="mt-0.5 flex size-9 shrink-0 items-center justify-center rounded-full bg-brand-surface">
                  {event.status === 'DELIVERED' ? (
                    <CheckCircle2
                      size={18}
                      className="text-emerald-600"
                    />
                  ) : event.status === 'SHIPPED' ||
                    event.status === 'IN_TRANSIT' ||
                    event.status === 'OUT_FOR_DELIVERY' ? (
                    <Truck size={18} className="text-brand-orange" />
                  ) : (
                    <Package size={18} className="text-brand-muted" />
                  )}
                </div>

                <div className="min-w-0 flex-1">
                  <p className="text-sm font-semibold text-brand-dark">
                    {event.status?.replaceAll('_', ' ') || 'Shipment update'}
                  </p>

                  {event.description && (
                    <p className="mt-1 text-sm leading-6 text-brand-muted">
                      {event.description}
                    </p>
                  )}

                  {event.location && (
                    <p className="mt-2 flex items-center gap-1 text-xs text-brand-muted">
                      <MapPin size={13} />
                      {event.location}
                    </p>
                  )}

                  <p className="mt-2 flex items-center gap-1 text-xs text-brand-muted">
                    <Clock3 size={13} />
                    {formatDate(event.createdAt)}
                  </p>

                  {event.createdByName && (
                    <p className="mt-1 text-xs text-brand-muted">
                      Updated by {event.createdByName}
                    </p>
                  )}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </section>
  );
}

export default ShipmentTrackingSection;
