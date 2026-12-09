import { Minus, Plus, Trash2 } from 'lucide-react';
import { Link } from 'react-router-dom';

function formatPrice(amount, priceStatus) {
  if (priceStatus === 'TBA') {
    return 'To Be Announced';
  }

  if (amount === null || amount === undefined) {
    return 'Price unavailable';
  }

  const value = Number(amount);

  if (!Number.isFinite(value)) {
    return 'Price unavailable';
  }

  return new Intl.NumberFormat('en-BD', {
    style: 'currency',
    currency: 'BDT',
    maximumFractionDigits: 2,
  }).format(value);
}

function CartItem({
  item,
  onQuantityChange,
  onRemove,
  updating,
  removing,
}) {
  const isTba = item.priceStatus === 'TBA';
  const isOutOfStock = item.availableStock < 1;
  const saleLimit = item.flashSaleActive && item.flashSaleRemainingQuantity != null
    ? item.flashSaleRemainingQuantity
    : item.availableStock;
  const quantityLimitReached = item.quantity >= Math.min(item.availableStock, saleLimit);

  return (
    <article className="flex flex-col gap-4 border-b border-brand-border py-5 last:border-b-0 sm:flex-row sm:items-center">
      <Link
        to={`/products/${item.productId}`}
        className="flex h-28 w-full shrink-0 items-center justify-center overflow-hidden rounded-lg bg-brand-surface sm:w-28"
      >
        {item.imageUrl ? (
          <img width={240} height={240}
            src={item.imageUrl}
            alt={item.productName}
            className="h-full w-full object-contain p-3"
            loading="lazy"
          />
        ) : (
          <span className="text-sm text-brand-muted">
            No image available
          </span>
        )}
      </Link>

      <div className="min-w-0 flex-1">
        <Link
          to={`/products/${item.productId}`}
          className="font-semibold text-brand-dark transition hover:text-brand-orange"
        >
          {item.productName}
        </Link>

        <p className="mt-1 text-xs text-brand-muted">
          SKU: {item.sku}
        </p>

        <p
          className={`mt-2 text-sm font-semibold ${
            isTba ? 'text-amber-700' : 'text-brand-dark'
          }`}
        >
          {formatPrice(item.price, item.priceStatus)}
        </p>
        {!isTba && item.discountActive && (
          <div className="mt-1 flex flex-wrap items-center gap-2">
            <span className="text-xs text-brand-muted line-through">{formatPrice(item.originalPrice)}</span>
            <span className="rounded bg-red-50 px-1.5 py-0.5 text-[10px] font-bold text-red-600">{item.flashSaleActive ? 'FLASH SALE' : `${Number(item.discountPercentage || 0).toFixed(0)}% OFF`}</span>
          </div>
        )}

        {isTba && (
          <p className="mt-1 text-xs text-amber-700">
            Price has not been announced yet.
          </p>
        )}

        <p
          className={`mt-2 text-xs font-medium ${
            isOutOfStock ? 'text-red-600' : 'text-green-700'
          }`}
        >
          {isOutOfStock ? 'Out of stock' : `${item.availableStock} available`}
        </p>
        {item.flashSaleActive && <p className="mt-1 text-[10px] font-semibold text-red-600">Flash sale quantity remaining: {item.flashSaleRemainingQuantity}</p>}
      </div>

      <div className="flex items-center justify-between gap-4 sm:flex-col sm:items-end">
        <div className="flex items-center rounded-lg border border-brand-border">
          <button
            type="button"
            aria-label="Decrease quantity"
            disabled={
              updating ||
              isTba ||
              item.quantity <= 1 ||
              isOutOfStock
            }
            onClick={() =>
              onQuantityChange(item.productId, item.quantity - 1)
            }
            className="p-2 text-brand-dark transition hover:bg-brand-surface disabled:cursor-not-allowed disabled:opacity-40"
          >
            <Minus size={15} />
          </button>

          <span className="min-w-9 text-center text-sm font-semibold tabular-nums">
            {item.quantity}
          </span>

          <button
            type="button"
            aria-label="Increase quantity"
            disabled={
              updating ||
              isTba ||
              quantityLimitReached ||
              isOutOfStock
            }
            onClick={() =>
              onQuantityChange(item.productId, item.quantity + 1)
            }
            className="p-2 text-brand-dark transition hover:bg-brand-surface disabled:cursor-not-allowed disabled:opacity-40"
          >
            <Plus size={15} />
          </button>
        </div>

        <div className="flex items-center gap-4 sm:gap-3">
          <p
            className={`text-sm font-bold ${
              isTba ? 'text-amber-700' : 'text-brand-dark'
            }`}
          >
            {formatPrice(item.lineTotal, item.priceStatus)}
          </p>

          <button
            type="button"
            aria-label={`Remove ${item.productName}`}
            title="Remove item"
            disabled={removing}
            onClick={() => onRemove(item.productId)}
            className="rounded-lg p-2 text-brand-muted transition hover:bg-red-50 hover:text-red-600 disabled:cursor-not-allowed disabled:opacity-50"
          >
            <Trash2 size={17} />
          </button>
        </div>
      </div>
    </article>
  );
}

export default CartItem;