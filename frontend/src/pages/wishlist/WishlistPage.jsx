
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { Heart, ShoppingBag, Trash2, Package } from 'lucide-react';

import { getWishlist, removeFromWishlist } from '../../api/wishlistApi';

const formatPrice = (price) => {
  if (price === null || price === undefined) {
    return 'Price unavailable';
  }

  const amount = Number(price);

  if (!Number.isFinite(amount)) {
    return 'Price unavailable';
  }

  return new Intl.NumberFormat('en-BD', {
    style: 'currency',
    currency: 'BDT',
    maximumFractionDigits: 0,
  }).format(amount);
};

function WishlistPage() {
  const queryClient = useQueryClient();

  const wishlistQuery = useQuery({
    queryKey: ['wishlist'],
    queryFn: getWishlist,
  });

  const removeMutation = useMutation({
    mutationFn: removeFromWishlist,

    onSuccess: (_, productId) => {
      queryClient.setQueryData(['wishlist'], (previous = []) =>
        previous.filter((item) => item.productId !== productId),
      );
    },
  });

  const wishlist = wishlistQuery.data ?? [];

  return (
    <div className="flex min-h-screen flex-col bg-brand-surface">
      <main className="flex-1 px-4 py-8 sm:px-6 lg:py-10">
        <div className="mx-auto w-full max-w-5xl">

          {/* Main White Container */}
          <section className="rounded-2xl border border-brand-border bg-white p-4 shadow-sm sm:p-6 lg:p-8">

            {/* Page Header */}
            <div className="flex flex-wrap items-center justify-between gap-4 border-b border-brand-border pb-5 sm:pb-6">
              <div className="flex min-w-0 items-center gap-3 sm:gap-5">
                <div className="flex size-12 shrink-0 items-center justify-center rounded-xl bg-brand-orange/10 text-brand-orange sm:size-16">
                  <Heart size={28} className="sm:hidden" />
                  <Heart size={34} className="hidden sm:block" />
                </div>

                <div className="min-w-0">
                  <h1 className="text-xl font-bold tracking-tight text-brand-dark sm:text-3xl">
                    My Wishlist
                  </h1>

                  <p className="mt-1 text-xs text-brand-muted sm:text-sm">
                    {wishlist.length}{' '}
                    {wishlist.length === 1 ? 'product' : 'products'} saved
                  </p>
                </div>
              </div>

              {/* Header Actions */}
              <Link
                to="/products"
                className="inline-flex shrink-0 items-center gap-1.5 rounded-lg border border-brand-border px-3 py-2 text-xs font-semibold text-brand-dark transition hover:border-brand-orange hover:text-brand-orange sm:gap-2 sm:px-4 sm:py-2.5 sm:text-sm"
              >
                <ShoppingBag size={16} />
                <span className="hidden sm:inline">Continue Shopping</span>
                <span className="sm:hidden">Shop</span>
              </Link>
            </div>

            {/* Wishlist Content */}
            <div className="mt-5 sm:mt-6">

              {/* Loading State */}
              {wishlistQuery.isLoading ? (
                <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 sm:gap-4 lg:grid-cols-4 lg:gap-5">
                  {Array.from({ length: 4 }).map((_, index) => (
                    <div
                      key={index}
                      className="animate-pulse overflow-hidden rounded-xl border border-brand-border"
                    >
                      <div className="aspect-4/3 bg-brand-surface" />

                      <div className="space-y-3 p-4">
                        <div className="h-3 w-3/4 rounded bg-brand-surface" />
                        <div className="h-3 w-1/2 rounded bg-brand-surface" />
                      </div>
                    </div>
                  ))}
                </div>

              ) : wishlistQuery.isError ? (

                /* Error State */
                <div className="rounded-xl border border-brand-border bg-brand-surface/40 px-5 py-14 text-center">
                  <div className="mx-auto flex size-14 items-center justify-center rounded-full bg-white text-brand-muted">
                    <Heart size={28} />
                  </div>

                  <h2 className="mt-4 text-lg font-semibold text-brand-dark">
                    Unable to load your wishlist
                  </h2>

                  <p className="mt-2 text-sm text-brand-muted">
                    Could not load your wishlist. Please try again.
                  </p>

                  <button
                    type="button"
                    onClick={() => wishlistQuery.refetch()}
                    className="mt-5 rounded-lg bg-brand-orange px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-orange-dark"
                  >
                    Try Again
                  </button>
                </div>

              ) : wishlist.length === 0 ? (

                /* Empty Wishlist State */
                <div className="rounded-xl border border-dashed border-brand-border bg-brand-surface/40 px-5 py-14 text-center">
                  <div className="mx-auto flex size-16 items-center justify-center rounded-full bg-white text-brand-muted">
                    <Heart size={30} />
                  </div>

                  <h2 className="mt-5 text-xl font-semibold text-brand-dark">
                    Your wishlist is empty
                  </h2>

                  <p className="mx-auto mt-2 max-w-md text-sm leading-6 text-brand-muted">
                    Save products you like and find them here whenever you need them.
                  </p>

                  <Link
                    to="/products"
                    className="mt-6 inline-flex items-center gap-2 rounded-lg bg-brand-orange px-6 py-3 text-sm font-semibold text-white transition hover:bg-brand-orange-dark"
                  >
                    Explore Products
                    <ShoppingBag size={17} />
                  </Link>
                </div>

              ) : (

                /* Wishlist Products */
                <>
                  {/* Mutation Error */}
                  {removeMutation.isError && (
                    <div
                      role="alert"
                      className="mb-5 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"
                    >
                      Could not remove the product. Please try again.
                    </div>
                  )}

                  <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 sm:gap-4 lg:grid-cols-4 lg:gap-5">
                    {wishlist.map((item) => (
                      <article
                        key={item.id}
                        className="group relative min-w-0 overflow-hidden rounded-xl border border-brand-border bg-white transition duration-300 hover:-translate-y-1 hover:shadow-lg"
                      >
                        {/* Product Image */}
                        <Link
                          to={`/products/${item.productId}`}
                          className="relative flex aspect-4/3 items-center justify-center overflow-hidden bg-brand-surface p-4"
                        >
                          {item.imageUrl ? (
                            <img
                              width={600}
                              height={450}
                              src={item.imageUrl}
                              alt={item.productName}
                              loading="lazy"
                              decoding="async"
                              className="h-full w-full object-contain transition duration-500 group-hover:scale-105"
                            />
                          ) : (
                            <Package
                              size={42}
                              className="text-brand-muted/40"
                            />
                          )}

                          {!item.isActive && (
                            <span className="absolute bottom-3 left-3 rounded bg-white px-2 py-1 text-[10px] font-semibold text-red-600 shadow-sm">
                              Unavailable
                            </span>
                          )}

                          {item.isActive && item.stockQuantity <= 0 && (
                            <span className="absolute bottom-3 left-3 rounded bg-white px-2 py-1 text-[10px] font-semibold text-red-600 shadow-sm">
                              Out of stock
                            </span>
                          )}
                        </Link>

                        {/* Product Details */}
                        <div className="p-3 sm:p-4">
                          {item.brandName && (
                            <p className="mb-1 text-[10px] font-bold uppercase tracking-wider text-brand-muted">
                              {item.brandName}
                            </p>
                          )}

                          <Link
                            to={`/products/${item.productId}`}
                            className="line-clamp-2 min-h-10 text-sm font-semibold leading-5 text-brand-dark transition-colors hover:text-brand-orange"
                          >
                            {item.productName}
                          </Link>

                          <p className="mt-3 text-base font-extrabold text-brand-dark">
                            {formatPrice(item.price)}
                          </p>

                          {/* Product Actions */}
                          <div className="mt-4 flex items-center gap-2">
                            <Link
                              to={`/products/${item.productId}`}
                              className="flex min-w-0 flex-1 items-center justify-center gap-1.5 rounded-lg bg-brand-orange px-2 py-2.5 text-xs font-bold text-white transition hover:bg-brand-orange-dark"
                            >
                              <ShoppingBag size={14} />
                              View Product
                            </Link>

                            <button
                              type="button"
                              onClick={() => removeMutation.mutate(item.productId)}
                              disabled={
                                removeMutation.isPending &&
                                removeMutation.variables === item.productId
                              }
                              aria-label={`Remove ${item.productName} from wishlist`}
                              title="Remove from wishlist"
                              className="flex size-10 shrink-0 items-center justify-center rounded-lg border border-brand-border text-brand-muted transition hover:border-red-200 hover:bg-red-50 hover:text-red-600 disabled:cursor-not-allowed disabled:opacity-50"
                            >
                              <Trash2 size={16} />
                            </button>
                          </div>
                        </div>
                      </article>
                    ))}
                  </div>
                </>
              )}
            </div>
          </section>
        </div>
      </main>
    </div>
  );
}

export default WishlistPage;
