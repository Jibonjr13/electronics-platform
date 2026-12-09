
import { Link } from 'react-router-dom';
import { ShoppingBag } from 'lucide-react';

function formatPrice(price, priceStatus) {
  if (priceStatus === 'TBA') {
    return 'To Be Announced';
  }

  if (price === null || price === undefined) {
    return 'Price unavailable';
  }

  const amount = Number(price);

  if (!Number.isFinite(amount)) {
    return 'Price unavailable';
  }

  return `৳${amount.toLocaleString('en-BD')}`;
}

function ProductCard({ product }) {
  const image =
    product.imageUrl ||
    product.images?.[0]?.imageUrl ||
    'https://placehold.co/600x450/f5f5fa/707584?text=Product';

  const isTba = product.priceStatus === 'TBA';
  const displayPrice = product.discountActive
    ? product.effectivePrice
    : product.price;

  return (
    <article className="group overflow-hidden rounded-xl border border-brand-border bg-white transition-shadow hover:shadow-lg">
      <Link
        to={`/products/${product.id}`}
        className="relative block aspect-4/3 overflow-hidden bg-brand-surface"
      >
        <img
          width={600}
          height={450}
          src={image}
          alt={product.name}
          loading="lazy"
          decoding="async"
          className="h-full w-full object-contain p-4 transition-transform duration-300 group-hover:scale-105"
        />

        {product.discountActive && !isTba && (
          <span className="absolute right-3 top-3 rounded-md bg-red-50 px-2.5 py-1 text-xs font-semibold text-red-600">
            {Number(product.discountPercentage || 0).toFixed(0)}% OFF
          </span>
        )}

        {product.stockQuantity <= 0 && (
          <span className="absolute left-3 top-3 rounded-md bg-brand-dark px-2.5 py-1 text-xs font-semibold text-white">
            Out of stock
          </span>
        )}

        {isTba && (
          <span className="absolute right-3 top-3 rounded-md bg-amber-100 px-2.5 py-1 text-xs font-semibold text-amber-800">
            Price TBA
          </span>
        )}
      </Link>

      <div className="p-3 sm:p-4">
        <p className="mb-1 text-xs text-brand-muted">
          {product.brandName || product.categoryName || 'ELNIKOLA'}
        </p>

        <Link
          to={`/products/${product.id}`}
          className="line-clamp-2 min-h-10 text-sm font-semibold text-brand-dark transition-colors hover:text-brand-orange"
        >
          {product.name}
        </Link>

        <div className="mt-3 flex items-center justify-between gap-2">
          <div className="min-w-0">
            <span
              className={`text-base font-bold ${
                isTba ? 'text-amber-700' : 'text-brand-orange'
              }`}
            >
              {formatPrice(displayPrice, product.priceStatus)}
            </span>

            {product.discountActive && !isTba && (
              <p className="text-xs text-brand-muted line-through">
                {formatPrice(product.price)}
              </p>
            )}
          </div>

          {isTba ? (
            <span
              aria-label="Price to be announced"
              className="flex h-9 min-w-14 shrink-0 items-center justify-center rounded-lg bg-amber-100 px-3 text-xs font-bold text-amber-800"
            >
              TBA
            </span>
          ) : (
            <Link
              to={`/products/${product.id}`}
              aria-label={`View ${product.name}`}
              className="flex size-9 shrink-0 items-center justify-center rounded-lg bg-brand-surface text-brand-dark transition-colors hover:bg-brand-orange hover:text-white"
            >
              <ShoppingBag size={17} />
            </Link>
          )}
        </div>

        <p
          className={`mt-2 text-xs font-medium ${
            product.stockQuantity > 0
              ? 'text-emerald-600'
              : 'text-red-500'
          }`}
        >
          {product.stockQuantity > 0
            ? 'In stock'
            : 'Currently unavailable'}
        </p>
      </div>
    </article>
  );
}

export default ProductCard;
