
import { useEffect, useMemo, useState } from 'react';
import {
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/useAuth';
import {
  getWishlist,
  addToWishlist,
  removeFromWishlist,
} from '../../api/wishlistApi';
import {
  ArrowRight,
  ArrowUpRight,
  Heart,
  Eye,
  ShoppingBag,
  Package,
  ShieldCheck,
  Headphones,
  ChevronLeft,
  ChevronRight,
} from 'lucide-react';
import axiosClient from '../../api/axiosClient';

const categoryFallbackImages = [
  'https://www.thachlong.com/upload/products/multi-images/202307180634_HP_Probook_455_G9_thachlong_%283%29.png',
  'https://buy.gazelle.com/cdn/shop/files/iPhone_13_-_Midnight_-_Flat_ffbebb51-2db1-4135-a1c4-7ef14ab4963a.jpg?v=1757019231&width=1946',
  'https://www.china-gadgets.de/app/uploads/2025/05/honor-pad-10-display.jpeg',
  'https://cdn.shopify.com/static/llm-brand-opt/electronics-and-accessories/products/electronics-and-accessories-products-4.jpg',
];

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

function SectionHeading({
  title,
  description,
  href = '#products',
}) {
  return (
    <div className="mb-6 flex items-end justify-between gap-4">
      <div>
        <h2 className="text-xl font-extrabold tracking-tight text-brand-dark sm:text-2xl">
          {title}
        </h2>

        {description && (
          <p className="mt-2 text-sm text-brand-muted">
            {description}
          </p>
        )}
      </div>

      <Link
        to={href}
        className="flex shrink-0 items-center gap-1 text-xs font-bold text-brand-orange transition hover:text-brand-orange-dark sm:text-sm"
      >
        View all <ArrowRight size={16} />
      </Link>
    </div>
  );
}

function LoadingMessage() {
  return (
    <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4">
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
  );
}

function ProductCard({ product }) {
  const queryClient = useQueryClient();

  const [cartMessage, setCartMessage] = useState('');
  const [wishlistMessage, setWishlistMessage] = useState('');

  const { isAuthenticated, user } = useAuth();

  const isCustomer =
    isAuthenticated && user?.roles?.includes('CUSTOMER');

  const wishlistQuery = useQuery({
    queryKey: ['wishlist'],
    queryFn: getWishlist,
    enabled: Boolean(isCustomer),
  });

  const wishlist = wishlistQuery.data ?? [];

  const isWishlisted = wishlist.some(
    (item) => Number(item.productId) === Number(product.id),
  );

  const image =
    product.imageUrl ||
    product.images?.find((item) => item.primary)?.imageUrl ||
    product.images?.[0]?.imageUrl;

  const isTba = product.priceStatus === 'TBA';

  const hasDiscount =
    Boolean(product.discountActive) &&
    !isTba &&
    product.effectivePrice !== null &&
    product.effectivePrice !== undefined;

  const addToCartMutation = useMutation({
    mutationFn: async () => {
      const response = await axiosClient.post('/cart/items', {
        productId: Number(product.id),
        quantity: 1,
      });

      return response.data;
    },

    onSuccess: (updatedCart) => {
      queryClient.setQueryData(['cart'], updatedCart);
      setCartMessage('Added to cart successfully.');
    },

    onError: (error) => {
      const status = error.response?.status;

      if (status === 401 || status === 403) {
        setCartMessage(
          'Please log in with your customer account to add items.',
        );
        return;
      }

      setCartMessage(
        error.response?.data?.message ||
          'Could not add this product. Please try again.',
      );
    },
  });

  const handleAddToCart = () => {
    setCartMessage('');
    addToCartMutation.mutate();
  };

  const wishlistMutation = useMutation({
    mutationFn: async (shouldRemove) => {
      if (shouldRemove) {
        return removeFromWishlist(Number(product.id));
      }

      return addToWishlist(Number(product.id));
    },

    onSuccess: (result, shouldRemove) => {
      queryClient.setQueryData(['wishlist'], (current = []) => {
        if (shouldRemove) {
          return current.filter(
            (item) => Number(item.productId) !== Number(product.id),
          );
        }

        const alreadyExists = current.some(
          (item) => Number(item.productId) === Number(product.id),
        );

        return alreadyExists ? current : [...current, result];
      });

      setWishlistMessage(
        shouldRemove
          ? 'Removed from wishlist.'
          : 'Added to wishlist.',
      );

      queryClient.invalidateQueries({
        queryKey: ['wishlist'],
      });
    },

    onError: (error) => {
      const status = error.response?.status;

      if (status === 401 || status === 403) {
        setWishlistMessage(
          'Please log in with your customer account to use wishlist.',
        );
        return;
      }

      setWishlistMessage(
        error.response?.data?.message ||
          'Could not update wishlist. Please try again.',
      );
    },
  });

  const handleWishlistToggle = () => {
    setWishlistMessage('');

    if (!isCustomer) {
      setWishlistMessage(
        'Please log in with your customer account to use wishlist.',
      );
      return;
    }

    if (wishlistQuery.isError) {
      setWishlistMessage(
        'Could not load your wishlist. Please try again.',
      );
      return;
    }

    wishlistMutation.mutate(isWishlisted);
  };

  return (
    <article className="group relative min-w-0 overflow-hidden rounded-xl border border-brand-border bg-white transition duration-300 hover:-translate-y-1 hover:shadow-lg">
      <div className="relative flex aspect-4/3 items-center justify-center overflow-hidden bg-brand-surface p-4">
        <Link
          to={`/products/${product.id}`}
          aria-label={`View ${product.name}`}
          className="flex h-full w-full items-center justify-center"
        >
          {image ? (
            <img
              src={image}
              alt={product.name || 'Product image'}
              width={640}
              height={480}
              loading="lazy"
              decoding="async"
              style={{ aspectRatio: '4 / 3' }}
              className="block h-full w-full object-contain transition duration-500 group-hover:scale-105"
            />
          ) : (
            <Package size={42} className="text-brand-muted/40" />
          )}
        </Link>

        {hasDiscount && (
          <span className="absolute left-3 top-3 rounded-md bg-red-50 px-2.5 py-1 text-xs font-semibold text-red-600">
            {product.flashSaleActive
              ? 'FLASH SALE'
              : `${Number(product.discountPercentage || 0).toFixed(0)}% OFF`}
          </span>
        )}

        <button
          type="button"
          onClick={handleWishlistToggle}
          disabled={wishlistMutation.isPending}
          aria-label={
            isWishlisted
              ? `Remove ${product.name} from wishlist`
              : `Add ${product.name} to wishlist`
          }
          aria-pressed={isWishlisted}
          title={
            isWishlisted
              ? 'Remove from wishlist'
              : 'Add to wishlist'
          }
          className={`absolute right-3 top-3 flex h-9 w-9 items-center justify-center rounded-full bg-white shadow-sm transition hover:text-brand-orange disabled:cursor-not-allowed disabled:opacity-50 ${
            isWishlisted ? 'text-brand-orange' : 'text-brand-dark'
          }`}
        >
          <Heart
            size={18}
            fill={isWishlisted ? 'currentColor' : 'none'}
          />
        </button>

        <Link
          to={`/products/${product.id}`}
          aria-label={`View details of ${product.name}`}
          title="View product details"
          className="absolute right-3 top-14 flex h-9 w-9 items-center justify-center rounded-full bg-white text-brand-dark shadow-sm transition hover:text-brand-orange"
        >
          <Eye size={18} />
        </Link>

        {product.stockQuantity > 0 ? (
          <span className="absolute bottom-3 left-3 rounded bg-white px-2 py-1 text-[10px] font-semibold text-green-700 shadow-sm">
            In stock
          </span>
        ) : (
          <span className="absolute bottom-3 left-3 rounded bg-white px-2 py-1 text-[10px] font-semibold text-red-600 shadow-sm">
            Out of stock
          </span>
        )}

        {isTba && (
          <span className="absolute bottom-3 right-3 rounded bg-amber-100 px-2 py-1 text-[10px] font-semibold text-amber-800">
            Price TBA
          </span>
        )}
      </div>

      <div className="p-3 sm:p-4">
        {product.brandName && (
          <p className="mb-1 text-[10px] font-bold uppercase tracking-wider text-brand-muted">
            {product.brandName}
          </p>
        )}

        <h3 className="line-clamp-2 min-h-10 text-sm font-semibold leading-5 text-brand-dark">
          <Link
            to={`/products/${product.id}`}
            className="transition-colors hover:text-brand-orange"
          >
            {product.name}
          </Link>
        </h3>

        <div className="mt-3">
          {isTba ? (
            <p className="text-base font-extrabold text-amber-700">
              To Be Announced
            </p>
          ) : hasDiscount ? (
            <>
              <p className="text-base font-extrabold text-brand-orange">
                {formatPrice(product.effectivePrice)}
              </p>

              <p className="text-xs text-brand-muted line-through">
                {formatPrice(product.price)}
              </p>
            </>
          ) : (
            <p className="text-base font-extrabold text-brand-dark">
              {formatPrice(product.price)}
            </p>
          )}
        </div>

        <p className="mt-1 text-xs text-brand-muted">
          {product.stockQuantity > 0
            ? `${product.stockQuantity} available`
            : 'Currently unavailable'}
        </p>

        <button
          type="button"
          onClick={handleAddToCart}
          disabled={
            !product.isActive ||
            product.stockQuantity <= 0 ||
            isTba ||
            addToCartMutation.isPending
          }
          className="mt-4 flex w-full items-center justify-center gap-2 rounded-lg bg-brand-orange px-3 py-2.5 text-xs font-bold text-white transition hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:bg-gray-300"
        >
          {isTba
            ? 'TBA'
            : addToCartMutation.isPending
              ? 'Adding...'
              : addToCartMutation.isSuccess
                ? 'Added to Cart'
                : (
                  <>
                    <ShoppingBag size={15} />
                    Add to Cart
                  </>
                )}
        </button>

        {wishlistMessage && (
          <p
            role="status"
            aria-live="polite"
            className={`mt-2 text-xs ${
              wishlistMutation.isError ||
              wishlistQuery.isError ||
              !isCustomer
                ? 'text-red-600'
                : 'text-brand-orange'
            }`}
          >
            {wishlistMessage}
          </p>
        )}

        {cartMessage && (
          <p
            role="status"
            aria-live="polite"
            className={`mt-2 text-xs ${
              addToCartMutation.isError
                ? 'text-red-600'
                : 'text-green-700'
            }`}
          >
            {cartMessage}
          </p>
        )}
      </div>
    </article>
  );
}

function FlashSaleSection({ campaign }) {
  const [now, setNow] = useState(Date.now());

  useEffect(() => {
    const timer = window.setInterval(
      () => setNow(Date.now()),
      1000,
    );

    return () => window.clearInterval(timer);
  }, []);

  const remainingMs = Math.max(
    0,
    new Date(campaign.endsAt).getTime() - now,
  );

  const days = Math.floor(remainingMs / 86400000);
  const hours = Math.floor((remainingMs % 86400000) / 3600000);
  const minutes = Math.floor((remainingMs % 3600000) / 60000);
  const seconds = Math.floor((remainingMs % 60000) / 1000);

  const availableItems = (campaign.items ?? []).filter(
    (item) =>
      item.active &&
      item.remainingQuantity > 0 &&
      item.stockQuantity > 0,
  );

  return (
    <section className="mx-auto max-w-360 px-4 pt-12 sm:px-6 lg:px-10 lg:pt-16">
      <div className="mb-6 flex flex-wrap items-end justify-between gap-3">
        <div>
          <p className="text-xs font-bold uppercase tracking-[0.15em] text-red-600">
            Limited-time offers
          </p>

          <h2 className="mt-1 text-xl font-extrabold tracking-tight text-brand-dark sm:text-2xl">
            {campaign.name}
          </h2>

          {campaign.description && (
            <p className="mt-1 text-sm text-brand-muted">
              {campaign.description}
            </p>
          )}
        </div>

        <div className="text-right">
          <p className="text-[10px] font-semibold uppercase tracking-wider text-brand-muted">
            Sale ends in
          </p>

          <p className="mt-1 font-mono text-sm font-extrabold tabular-nums text-red-600">
            {days > 0 ? `${days}d ` : ''}
            {String(hours).padStart(2, '0')}:
            {String(minutes).padStart(2, '0')}:
            {String(seconds).padStart(2, '0')}
          </p>
        </div>
      </div>

      {availableItems.length > 0 ? (
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 sm:gap-4 lg:grid-cols-4 lg:gap-5">
          {availableItems.slice(0, 8).map((item) => {
            const claimedQuantity = Math.max(
              0,
              item.quantityLimit - item.remainingQuantity,
            );

            const soldPercent =
              item.quantityLimit > 0
                ? Math.min(
                    100,
                    Math.round(
                      (claimedQuantity / item.quantityLimit) * 100,
                    ),
                  )
                : 0;

            return (
              <div key={`${campaign.id}-${item.id}`}>
                <ProductCard
                  product={{
                    id: item.productId,
                    name: item.productName,
                    imageUrl: item.imageUrl,
                    price: item.originalPrice,
                    effectivePrice:
                      item.effectivePrice ?? item.salePrice,
                    discountActive: true,
                    discountPercentage: item.discountPercentage,
                    flashSaleActive: true,
                    flashSaleRemainingQuantity:
                      item.remainingQuantity,
                    stockQuantity: Math.min(
                      item.stockQuantity,
                      item.remainingQuantity,
                    ),
                    isActive: item.active,
                    priceStatus: 'AVAILABLE',
                  }}
                />

                <div className="mt-2 px-1">
                  <div className="mb-1 flex justify-between text-[10px] text-brand-muted">
                    <span>{claimedQuantity} claimed</span>
                    <span>{item.remainingQuantity} left</span>
                  </div>

                  <div className="h-1.5 overflow-hidden rounded-full bg-brand-surface">
                    <div
                      className="h-full rounded-full bg-brand-orange"
                      style={{ width: `${soldPercent}%` }}
                    />
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      ) : (
        <p className="rounded-lg bg-brand-surface p-5 text-sm text-brand-muted">
          All flash-sale quantities have been claimed.
        </p>
      )}

      <div className="mt-10 flex justify-center">
        <Link
          to="/products"
          className="inline-flex items-center gap-2 rounded-lg border border-brand-orange px-8 py-3 text-sm font-bold text-brand-orange transition hover:bg-brand-orange hover:text-white"
        >
          View More <ArrowRight size={17} />
        </Link>
      </div>
    </section>
  );
}

function GooglePlayIcon() {
  return (
    <svg
      viewBox="0 0 512 512"
      className="h-7 w-7 shrink-0"
      aria-hidden="true"
    >
      <path fill="#00D7FE" d="M40 20L280 256 40 492C25 483 16 468 16 448V64C16 44 25 29 40 20Z" />
      <path fill="#00F076" d="M40 20L328 190 280 256 40 20Z" />
      <path fill="#FFCE00" d="M280 256L328 322 40 492 280 256Z" />
      <path fill="#FF3A44" d="M328 190L455 265C480 280 480 232 455 247L328 322 280 256 328 190Z" />
    </svg>
  );
}

function AppStoreIcon() {
  return (
    <svg
      viewBox="0 0 24 24"
      className="h-7 w-7 shrink-0"
      fill="currentColor"
      aria-hidden="true"
    >
      <path d="M16.37 12.52c.02 2.13 1.87 2.84 1.89 2.85-.02.05-.3 1.04-.98 2.06-.59.88-1.21 1.76-2.18 1.78-.95.02-1.26-.57-2.35-.57-1.09 0-1.43.55-2.32.59-.93.04-1.64-.95-2.23-1.82-1.21-1.75-2.13-4.95-.89-7.1.62-1.07 1.73-1.75 2.94-1.77.92-.02 1.79.62 2.35.62.56 0 1.61-.77 2.71-.66.46.02 1.76.19 2.6 1.43-.07.04-1.55.91-1.54 2.59ZM14.59 6.69c.49-.59.82-1.41.73-2.23-.71.03-1.57.47-2.08 1.06-.46.52-.86 1.36-.75 2.16.79.06 1.61-.4 2.1-.99Z" />
    </svg>
  );
}

function HomePage() {
  const { isAuthenticated, user } = useAuth();

  const isCustomer =
    isAuthenticated && user?.roles?.includes('CUSTOMER');

  const [bannerIndex, setBannerIndex] = useState(0);

  const homepageQuery = useQuery({
    queryKey: ['homepage-content'],
    queryFn: async () =>
      (await axiosClient.get('/homepage')).data,
    staleTime: 60 * 1000,
  });

  const categoriesQuery = useQuery({
    queryKey: ['home-categories'],
    queryFn: async () => {
      const response = await axiosClient.get('/categories');

      return Array.isArray(response.data)
        ? response.data
        : [];
    },
  });

  const productsQuery = useQuery({
    queryKey: ['home-products'],
    queryFn: async () => {
      const response = await axiosClient.get('/products/search', {
        params: {
          sortBy: 'newest',
          sortDirection: 'desc',
          page: 0,
          size: 24,
        },
      });

      return response.data?.content ?? [];
    },
  });

  const brandsQuery = useQuery({
    queryKey: ['home-brands'],
    queryFn: async () => {
      const response = await axiosClient.get('/brands');

      return Array.isArray(response.data)
        ? response.data
        : [];
    },
  });

  const wishlistQuery = useQuery({
    queryKey: ['wishlist'],
    queryFn: getWishlist,
    enabled: Boolean(isCustomer),
    retry: false,
  });

  const purchaseHistoryQuery = useQuery({
    queryKey: ['home-purchase-history'],
    queryFn: async () => {
      const orders = (await axiosClient.get('/orders')).data ?? [];
      const recentOrders = orders.slice(0, 5);

      const details = await Promise.allSettled(
        recentOrders.map((order) =>
          axiosClient.get(`/orders/${order.id}`),
        ),
      );

      return details.flatMap((result) =>
        result.status === 'fulfilled'
          ? result.value.data?.items ?? []
          : [],
      );
    },
    enabled: Boolean(isCustomer),
    retry: false,
  });

  const homepage = homepageQuery.data ?? {};
  const banners = homepage.banners ?? [];
  const announcement = homepage.announcement;
  const appDownload = homepage.appDownload;
  const flashSales = homepage.flashSales ?? [];

  const categories = categoriesQuery.data ?? [];
  const products = productsQuery.data ?? [];
  const brands = brandsQuery.data ?? [];
  const wishlist = wishlistQuery.data ?? [];

  const recentProductIds = useMemo(() => {
    try {
      const stored = JSON.parse(
        localStorage.getItem('recentlyViewedProducts') || '[]',
      );

      return Array.isArray(stored)
        ? stored.map(Number).filter(Number.isFinite).slice(0, 12)
        : [];
    } catch {
      return [];
    }
  }, []);

  const interestIds = useMemo(
    () =>
      [
        ...new Set(
          [
            ...recentProductIds,
            ...wishlist.map((item) => Number(item.productId)),
            ...(purchaseHistoryQuery.data ?? []).map(
              (item) => Number(item.productId),
            ),
          ].filter(Number.isFinite),
        ),
      ].slice(0, 15),
    [recentProductIds, wishlist, purchaseHistoryQuery.data],
  );

  const interestDetailsQuery = useQuery({
    queryKey: ['home-interest-products', interestIds],
    queryFn: async () => {
      const results = await Promise.allSettled(
        interestIds.map((productId) =>
          axiosClient.get(`/products/${productId}`),
        ),
      );

      return results.flatMap((result) =>
        result.status === 'fulfilled'
          ? [result.value.data]
          : [],
      );
    },
    enabled: interestIds.length > 0,
    staleTime: 5 * 60 * 1000,
  });

  useEffect(() => {
    if (banners.length < 2) return undefined;

    const timer = window.setInterval(
      () =>
        setBannerIndex(
          (index) => (index + 1) % banners.length,
        ),
      6000,
    );

    return () => window.clearInterval(timer);
  }, [banners.length]);

  useEffect(() => {
    if (bannerIndex >= banners.length) {
      setBannerIndex(0);
    }
  }, [bannerIndex, banners.length]);

  const recommendations = useMemo(() => {
    const interestProducts = interestDetailsQuery.data ?? [];

    const categoryIds = new Set(
      interestProducts
        .map((product) => Number(product.categoryId))
        .filter(Boolean),
    );

    const brandIds = new Set(
      interestProducts
        .map((product) => Number(product.brandId))
        .filter(Boolean),
    );

    const ranked = products
      .filter(
        (product) =>
          !interestIds.includes(Number(product.id)),
      )
      .map((product) => ({
        product,
        score:
          (categoryIds.has(Number(product.categoryId)) ? 3 : 0) +
          (brandIds.has(Number(product.brandId)) ? 1 : 0),
      }))
      .sort((a, b) => b.score - a.score);

    const chosen = ranked
      .slice(0, 8)
      .map((item) => item.product);

    return chosen.length ? chosen : products.slice(0, 8);
  }, [products, interestIds, interestDetailsQuery.data]);

  const activeBanner = banners[bannerIndex];

  const renderBannerLink = (banner, children) => {
    if (!banner?.targetUrl) return children;

    if (banner.targetUrl.startsWith('/')) {
      return (
        <Link to={banner.targetUrl} className="block h-full">
          {children}
        </Link>
      );
    }

    return (
      <a
        href={banner.targetUrl}
        target="_blank"
        rel="noreferrer"
        className="block h-full"
      >
        {children}
      </a>
    );
  };

  return (
    <div className="pb-8 md:pb-0">
      {/* Announcement bar */}
      {announcement && (
        <div className="relative overflow-hidden border-y border-brand-orange/40 bg-linear-to-r from-brand-text via-[#303044] to-brand-text px-4 py-2 sm:py-2.5">
          <div className="pointer-events-none absolute inset-y-0 left-0 w-1.5 bg-brand-orange" />
          <div className="pointer-events-none absolute inset-y-0 right-0 w-1.5 bg-brand-orange" />

          <div className="relative mx-auto flex max-w-360 items-center justify-center gap-2 text-center">
            <span className="shrink-0 rounded-md bg-brand-orange px-2 py-1 text-[9px] font-black uppercase tracking-[0.12em] text-white shadow-sm sm:text-[10px]">
              Special Offer
            </span>

            <div className="text-xs font-extrabold leading-5 tracking-wide text-white sm:text-sm">
              {announcement.targetUrl ? (
                announcement.targetUrl.startsWith('/') ? (
                  <Link
                    to={announcement.targetUrl}
                    className="transition-colors hover:text-orange-300"
                  >
                    {announcement.message}
                  </Link>
                ) : (
                  <a
                    href={announcement.targetUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="transition-colors hover:text-orange-300"
                  >
                    {announcement.message}
                  </a>
                )
              ) : (
                announcement.message
              )}
            </div>

            <span className="hidden shrink-0 text-brand-orange sm:inline">
              ✦
            </span>
          </div>
        </div>
      )}

      {/* Hero and App Download */}
      <section className="mx-auto grid max-w-360 items-stretch gap-3 px-4 pt-2 sm:gap-4 sm:px-6 sm:pt-3 lg:grid-cols-[minmax(0,1fr)_300px] lg:px-10 lg:pt-3">

        {/* Hero banner */}
        <div className="group relative h-64 min-h-64 overflow-hidden rounded-lg bg-brand-surface sm:h-90 sm:min-h-90 lg:h-105 lg:min-h-105">
          {activeBanner ? (
            renderBannerLink(
              activeBanner,
              <picture className="block h-full w-full">
                {activeBanner.mobileImageUrl && (
                  <source
                    media="(max-width: 639px)"
                    srcSet={activeBanner.mobileImageUrl}
                  />
                )}

                <img
                  width={1600}
                  height={900}
                  src={activeBanner.desktopImageUrl}
                  alt={activeBanner.title || 'Store promotion'}
                  decoding="async"
                  className="h-full w-full object-contain"
                />
              </picture>,
            )
          ) : (
            <div className="flex h-full items-center justify-center px-8 text-center text-sm text-brand-muted">
              Homepage banners will appear here after an administrator publishes them.
            </div>
          )}

          {banners.length > 1 && (
            <>
              <button
                type="button"
                aria-label="Previous banner"
                onClick={() =>
                  setBannerIndex(
                    (i) => (i - 1 + banners.length) % banners.length,
                  )
                }
                className="absolute left-3 top-1/2 flex h-9 w-9 -translate-y-1/2 items-center justify-center rounded-full bg-white/95 text-brand-dark opacity-100 shadow-md transition-all duration-200 hover:scale-105 md:pointer-events-none md:opacity-0 md:group-hover:pointer-events-auto md:group-hover:opacity-100 md:group-focus-within:pointer-events-auto md:group-focus-within:opacity-100"
              >
                <ChevronLeft size={20} />
              </button>

              <button
                type="button"
                aria-label="Next banner"
                onClick={() =>
                  setBannerIndex((i) => (i + 1) % banners.length)
                }
                className="absolute right-3 top-1/2 flex h-9 w-9 -translate-y-1/2 items-center justify-center rounded-full bg-white/95 text-brand-dark opacity-100 shadow-md transition-all duration-200 hover:scale-105 md:pointer-events-none md:opacity-0 md:group-hover:pointer-events-auto md:group-hover:opacity-100 md:group-focus-within:pointer-events-auto md:group-focus-within:opacity-100"
              >
                <ChevronRight size={20} />
              </button>

              <div className="absolute bottom-3 left-1/2 flex -translate-x-1/2 items-center gap-1.5 rounded-full bg-black/20 px-2 py-1.5 backdrop-blur-sm">
                {banners.map((banner, index) => (
                  <button
                    key={banner.id}
                    type="button"
                    aria-label={`Show banner ${index + 1}`}
                    aria-current={
                      index === bannerIndex ? 'true' : undefined
                    }
                    onClick={() => setBannerIndex(index)}
                    className={`h-1.5 rounded-full transition-all duration-300 ${
                      index === bannerIndex
                        ? 'w-6 bg-brand-orange'
                        : 'w-2 bg-white/90 hover:bg-white'
                    }`}
                  />
                ))}
              </div>
            </>
          )}
        </div>

        {/* App Download card */}
        {appDownload?.enabled && (
          <aside className="flex h-64 min-h-64 flex-col overflow-hidden rounded-lg border border-brand-border bg-white p-3 shadow-sm sm:h-90 sm:min-h-90 sm:p-4 lg:h-105 lg:min-h-105">

            {/* App image */}
            {appDownload.qrImageUrl && (
              <div className="min-h-0 w-full flex-1 overflow-hidden">
                <img
                  width={240}
                  height={240}
                  src={appDownload.qrImageUrl}
                  alt="Download our app"
                  loading="lazy"
                  decoding="async"
                  style={{ aspectRatio: '1 / 1' }}
                  className="h-full w-full object-contain"
                />
              </div>
            )}

            {/* Store links */}
            <div className="flex w-full shrink-0 items-center justify-center gap-5 pt-3 sm:gap-7">
              {appDownload.playStoreUrl && (
                <a
                  href={appDownload.playStoreUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  aria-label="Download on Google Play"
                  className="inline-flex cursor-pointer items-center gap-2 text-sm font-semibold text-brand-dark"
                >
                  <GooglePlayIcon />
                  <span>Google Play</span>
                </a>
              )}

              {appDownload.appStoreUrl && (
                <a
                  href={appDownload.appStoreUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  aria-label="Download on the App Store"
                  className="inline-flex cursor-pointer items-center gap-2 text-sm font-semibold text-brand-dark"
                >
                  <AppStoreIcon />
                  <span>App Store</span>
                </a>
              )}
            </div>
          </aside>
        )}
      </section>

      {flashSales.map((campaign) => (
        <FlashSaleSection
          key={campaign.id}
          campaign={campaign}
        />
      ))}

      {/* Popular Products */}
      <section
        id="products"
        className="mx-auto max-w-360 scroll-mt-36 px-4 pt-14 sm:px-6 lg:px-10 lg:pt-20"
      >
        <SectionHeading
          title="Popular Products"
          description="Explore the latest products from our collection."
          href="/products"
        />

        {productsQuery.isLoading ? (
          <LoadingMessage />
        ) : productsQuery.isError ? (
          <p className="rounded-lg bg-brand-surface p-5 text-sm text-brand-muted">
            Products could not be loaded. Please try again later.
          </p>
        ) : products.length === 0 ? (
          <p className="rounded-lg bg-brand-surface p-5 text-sm text-brand-muted">
            No products are available right now.
          </p>
        ) : (
          <>
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 sm:gap-4 lg:grid-cols-4 lg:gap-5">
              {products.slice(0, 8).map((product) => (
                <ProductCard
                  key={product.id}
                  product={product}
                />
              ))}
            </div>

            <div className="mt-10 flex justify-center">
              <Link
                to="/products"
                className="inline-flex items-center gap-2 rounded-lg border border-brand-orange px-8 py-3 text-sm font-bold text-brand-orange transition hover:bg-brand-orange hover:text-white"
              >
                View More <ArrowRight size={17} />
              </Link>
            </div>
          </>
        )}
      </section>

      {/* Personalized recommendations */}
      {recommendations.length > 0 && (
        <section className="mx-auto max-w-360 px-4 pt-14 sm:px-6 lg:px-10 lg:pt-20">
          <SectionHeading
            title="Just For You"
            description="Suggestions inspired by products you viewed, saved and purchased."
            href="/products"
          />

          <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 sm:gap-4 lg:grid-cols-4 lg:gap-5">
            {recommendations.map((product) => (
              <ProductCard
                key={`recommend-${product.id}`}
                product={product}
              />
            ))}
          </div>

          <div className="mt-10 flex justify-center">
            <Link
              to="/products"
              className="inline-flex items-center gap-2 rounded-lg border border-brand-orange px-8 py-3 text-sm font-bold text-brand-orange transition hover:bg-brand-orange hover:text-white"
            >
              View More <ArrowRight size={17} />
            </Link>
          </div>
        </section>
      )}

      {/* Featured Categories */}
      <section
        id="categories"
        className="mx-auto max-w-360 scroll-mt-36 px-4 pt-14 sm:px-6 lg:px-10 lg:pt-20"
      >
        <SectionHeading
          title="Featured Categories"
          description="Find the right technology for every part of your life."
          href="/products"
        />

        {categoriesQuery.isLoading ? (
          <LoadingMessage />
        ) : categoriesQuery.isError ? (
          <p className="rounded-lg bg-brand-surface p-5 text-sm text-brand-muted">
            Categories could not be loaded. Please try again later.
          </p>
        ) : categories.length === 0 ? (
          <p className="rounded-lg bg-brand-surface p-5 text-sm text-brand-muted">
            No categories are available right now.
          </p>
        ) : (
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 sm:gap-4 lg:grid-cols-4">
            {categories.slice(0, 8).map((category, index) => (
              <Link
                key={category.id}
                to={`/products?categoryId=${category.id}`}
                className="group relative flex min-h-36.25 overflow-hidden rounded-xl bg-brand-surface sm:min-h-47.5"
              >
                <img
                  src={
                    category.imageUrl ||
                    categoryFallbackImages[
                      index % categoryFallbackImages.length
                    ]
                  }
                  alt={category.name || 'Product category'}
                  width={320}
                  height={320}
                  loading="lazy"
                  decoding="async"
                  style={{ aspectRatio: '1 / 1' }}
                  className="absolute inset-0 h-full w-full object-cover transition duration-500 group-hover:scale-105"
                />

                <div className="absolute inset-0 bg-linear-to-t from-black/75 via-black/10 to-transparent" />

                <div className="relative mt-auto flex w-full items-end justify-between p-3 text-white sm:p-5">
                  <h3 className="text-sm font-bold sm:text-base">
                    {category.name}
                  </h3>

                  <ArrowUpRight size={18} />
                </div>
              </Link>
            ))}
          </div>
        )}
      </section>

      {/* Brands */}
      <section
        id="brands"
        className="mx-auto max-w-360 scroll-mt-36 px-4 pt-14 sm:px-6 lg:px-10 lg:pt-20"
      >
        <SectionHeading
          title="Explore Our Brands"
          description="Browse products from the brands you know."
          href="/products"
        />

        {brandsQuery.isLoading ? (
          <p className="text-sm text-brand-muted">
            Loading brands...
          </p>
        ) : brandsQuery.isError ? (
          <p className="text-sm text-brand-muted">
            Brands could not be loaded right now.
          </p>
        ) : brands.length === 0 ? (
          <p className="text-sm text-brand-muted">
            No brands are available right now.
          </p>
        ) : (
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
            {brands.slice(0, 12).map((brand) => (
              <Link
                key={brand.id}
                to={`/products?brandId=${brand.id}`}
                className="flex min-h-24 items-center justify-center rounded-xl border border-brand-border bg-white p-4 transition hover:border-brand-orange hover:shadow-sm"
              >
                {brand.logoUrl ? (
                  <img
                    src={brand.logoUrl}
                    alt={brand.name || 'Brand logo'}
                    width={240}
                    height={160}
                    loading="lazy"
                    decoding="async"
                    style={{ aspectRatio: '3 / 2' }}
                    className="max-h-12 max-w-full object-contain"
                  />
                ) : (
                  <span className="text-sm font-bold text-brand-dark">
                    {brand.name}
                  </span>
                )}
              </Link>
            ))}
          </div>
        )}
      </section>

      {/* Service highlights */}
      <section className="mx-auto max-w-360 px-4 pt-14 sm:px-6 lg:px-10 lg:pt-20">
        <div className="grid gap-4 rounded-2xl bg-brand-surface p-5 sm:grid-cols-3 sm:p-8">
          <div className="flex items-center gap-4">
            <Package
              size={27}
              className="shrink-0 text-brand-orange"
            />

            <div>
              <h3 className="text-sm font-bold text-brand-dark">
                Delivery Options
              </h3>

              <p className="mt-1 text-xs text-brand-muted">
                Choose your delivery method.
              </p>
            </div>
          </div>

          <div className="flex items-center gap-4">
            <ShieldCheck
              size={27}
              className="shrink-0 text-brand-orange"
            />

            <div>
              <h3 className="text-sm font-bold text-brand-dark">
                Secure Checkout
              </h3>

              <p className="mt-1 text-xs text-brand-muted">
                Secure payment options.
              </p>
            </div>
          </div>

          <div className="flex items-center gap-4">
            <Headphones
              size={27}
              className="shrink-0 text-brand-orange"
            />

            <div>
              <h3 className="text-sm font-bold text-brand-dark">
                Customer Support
              </h3>

              <p className="mt-1 text-xs text-brand-muted">
                Help when you need it.
              </p>
            </div>
          </div>
        </div>
      </section>
    </div>
  );
}

export default HomePage;
