import { useEffect, useState } from 'react';
import {
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  ArrowRight,
  Minus,
  Plus,
  Package,
  ShieldCheck,
  ShoppingCart,
  Star,
  Truck,
  Heart,
} from 'lucide-react';

import axiosClient from '../../api/axiosClient';
import ProductGallery from '../../components/products/ProductGallery';
import { useAuth } from '../../context/useAuth';
import {
  getWishlist,
  addToWishlist,
  removeFromWishlist,
} from '../../api/wishlistApi';
import ReviewSection from '../../components/reviews/ReviewSection';
import ProductDiscussion from '../../components/discussion/ProductDiscussion';
import { getMyReviews } from '../../api/productReviewApi';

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

function getArray(data) {
  if (Array.isArray(data)) return data;
  if (Array.isArray(data?.content)) return data.content;
  if (Array.isArray(data?.items)) return data.items;
  if (Array.isArray(data?.data)) return data.data;

  return [];
}

function LoadingDetails() {
  return (
    <div className="mx-auto max-w-360 animate-pulse px-4 py-8 sm:px-6 lg:px-8">
      <div className="mb-6 h-4 w-48 rounded bg-brand-surface" />

      <div className="grid gap-8 lg:grid-cols-2">
        <div className="aspect-square rounded-2xl bg-brand-surface" />

        <div className="space-y-5 py-2">
          <div className="h-4 w-24 rounded bg-brand-surface" />
          <div className="h-8 w-4/5 rounded bg-brand-surface" />
          <div className="h-5 w-36 rounded bg-brand-surface" />
          <div className="h-10 w-48 rounded bg-brand-surface" />
          <div className="h-24 rounded bg-brand-surface" />
          <div className="h-12 rounded bg-brand-surface" />
          <div className="h-12 rounded bg-brand-surface" />
        </div>
      </div>
    </div>
  );
}

function ErrorState({ onRetry }) {
  return (
    <div className="mx-auto max-w-360 px-4 py-24 text-center">
      <Package className="mx-auto text-brand-muted" size={42} />

      <h1 className="mt-4 text-xl font-bold text-brand-dark">
        Could not load this product
      </h1>

      <p className="mt-2 text-sm text-brand-muted">
        The product may be unavailable, or there may be a connection problem.
      </p>

      <button
        type="button"
        onClick={onRetry}
        className="mt-6 rounded-lg bg-brand-orange px-5 py-3 text-sm font-semibold text-white transition-colors hover:bg-brand-orange-dark"
      >
        Try again
      </button>
    </div>
  );
}

function SpecificationList({ specifications }) {
  if (!specifications.length) {
    return (
      <p className="py-5 text-sm text-brand-muted">
        No specifications are available for this product yet.
      </p>
    );
  }

  return (
    <div className="mt-4">
      <h3 className="mb-3 text-sm font-semibold text-brand-dark">
        Product details
      </h3>

      <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
        {specifications.map((specification, index) => {
          const name =
            specification.attributeName ||
            specification.name ||
            specification.specificationName ||
            specification.key ||
            `Specification ${index + 1}`;

          const rawValue =
            specification.textValue ??
            specification.numberValue ??
            specification.booleanValue ??
            specification.optionValue ??
            specification.value ??
            specification.specificationValue ??
            specification.attributeValue ??
            specification.displayValue;

          let formattedValue = 'Not specified';

          if (
            rawValue !== null &&
            rawValue !== undefined &&
            rawValue !== ''
          ) {
            if (typeof rawValue === 'boolean') {
              formattedValue = rawValue ? 'Yes' : 'No';
            } else if (typeof rawValue === 'number') {
              formattedValue = rawValue.toLocaleString('en-US', {
                maximumFractionDigits: 2,
              });
            } else {
              formattedValue = String(rawValue);
            }

            if (specification.unit) {
              formattedValue += ` ${specification.unit}`;
            }
          }

          return (
            <div
              key={specification.id ?? `${name}-${index}`}
              className="rounded-xl border border-brand-border/70 bg-brand-surface/60 p-4 transition-colors hover:bg-brand-surface"
            >
              <p className="text-xs font-medium text-brand-muted">
                {name}
              </p>

              <p className="mt-2 wrap-break-word text-sm font-semibold text-brand-dark">
                {formattedValue}
              </p>
            </div>
          );
        })}
      </div>
    </div>
  );
}

function ProductDetailsPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const { isAuthenticated, user } = useAuth();

  const isCustomer =
    isAuthenticated && user?.roles?.includes('CUSTOMER');

  const [quantity, setQuantity] = useState(1);
  const [cartMessage, setCartMessage] = useState('');
  const [wishlistMessage, setWishlistMessage] = useState('');
  const [reviewPage, setReviewPage] = useState(0);

  // Product
  const {
    data: product,
    isLoading,
    isError,
    refetch,
  } = useQuery({
    queryKey: ['product', id],
    queryFn: async () => {
      const response = await axiosClient.get(`/products/${id}`);
      return response.data;
    },
    enabled: Boolean(id),
  });

  // Product images
  useEffect(() => {
    if (!product?.id) return;
    try {
      const current = JSON.parse(localStorage.getItem('recentlyViewedProducts') || '[]');
      const next = [Number(product.id), ...current.map(Number).filter((value) => value !== Number(product.id))].slice(0, 20);
      localStorage.setItem('recentlyViewedProducts', JSON.stringify(next));
    } catch {
      localStorage.setItem('recentlyViewedProducts', JSON.stringify([Number(product.id)]));
    }
  }, [product?.id]);

  const { data: imageData } = useQuery({
    queryKey: ['product-images', id],
    queryFn: async () => {
      const response = await axiosClient.get(`/products/${id}/images`);
      return response.data;
    },
    enabled: Boolean(id),
    retry: false,
  });

  // Public product reviews
  const { data: reviewData } = useQuery({
    queryKey: ['product-reviews', id, reviewPage],
    queryFn: async () => {
      const response = await axiosClient.get(
        `/products/${id}/reviews`,
        {
          params: {
            page: reviewPage,
            size: 10,
          },
        },
      );

      return response.data;
    },
    enabled: Boolean(id),
    retry: false,
  });

  // Public review summary
  const { data: reviewSummary } = useQuery({
    queryKey: ['product-review-summary', id],
    queryFn: async () => {
      const response = await axiosClient.get(
        `/products/${id}/reviews/summary`,
      );

      return response.data;
    },
    enabled: Boolean(id),
    retry: false,
  });

  // Customer's own reviews — fetch all pages
  const myReviewsQuery = useQuery({
    queryKey: ['my-product-reviews'],
    queryFn: async () => {
      const pageSize = 50;

      const firstResponse = await getMyReviews(0, pageSize);
      const firstPage = firstResponse.data;

      const allReviews = [...getArray(firstPage)];

      const totalPages = Math.max(
        1,
        Number(firstPage?.totalPages) || 1,
      );

      for (let page = 1; page < totalPages; page += 1) {
        const response = await getMyReviews(page, pageSize);
        allReviews.push(...getArray(response.data));
      }

      return allReviews;
    },
    enabled: Boolean(isCustomer),
    retry: false,
  });

  // Find delivered order items for review eligibility
  const deliveredOrderItemsQuery = useQuery({
    queryKey: ['customer-delivered-order-items'],
    queryFn: async () => {
      const ordersResponse = await axiosClient.get('/orders');

      const deliveredOrders = getArray(ordersResponse.data)
        .filter((order) => order.status === 'DELIVERED')
        .sort(
          (a, b) =>
            new Date(b.createdAt).getTime() -
            new Date(a.createdAt).getTime(),
        );

      const detailResults = await Promise.allSettled(
        deliveredOrders.map((order) =>
          axiosClient.get(`/orders/${order.id}`),
        ),
      );

      return detailResults.flatMap((result) => {
        if (result.status !== 'fulfilled') return [];
        return getArray(result.value.data?.items);
      });
    },
    enabled: Boolean(isCustomer),
    retry: false,
  });

  // Wishlist data
  const wishlistQuery = useQuery({
    queryKey: ['wishlist'],
    queryFn: getWishlist,
    enabled: Boolean(isCustomer),
  });

  const wishlist = wishlistQuery.data ?? [];

  const isWishlisted = wishlist.some(
    (item) => Number(item.productId) === Number(id),
  );

  // Add / Remove Wishlist
  const wishlistMutation = useMutation({
    mutationFn: async (shouldRemove) => {
      if (shouldRemove) {
        return removeFromWishlist(Number(id));
      }

      return addToWishlist(Number(id));
    },

    onSuccess: (result, shouldRemove) => {
      queryClient.setQueryData(['wishlist'], (current = []) => {
        if (shouldRemove) {
          return current.filter(
            (item) => Number(item.productId) !== Number(id),
          );
        }

        const alreadyExists = current.some(
          (item) => Number(item.productId) === Number(id),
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

  // Add to Cart
  const addToCartMutation = useMutation({
    mutationFn: async () => {
      const response = await axiosClient.post('/cart/items', {
        productId: Number(id),
        quantity,
      });

      return response.data;
    },

    onSuccess: (updatedCart) => {
      setCartMessage('Product added to your cart.');
      queryClient.setQueryData(['cart'], updatedCart);
    },

    onError: (error) => {
      const status = error.response?.status;

      if (status === 401 || status === 403) {
        setCartMessage(
          'Please log in with your customer account to add items to your cart.',
        );
        return;
      }

      setCartMessage(
        error.response?.data?.message ||
          'Could not add this product to your cart. Please try again.',
      );
    },
  });

  if (isLoading) return <LoadingDetails />;

  if (isError || !product) {
    return <ErrorState onRetry={() => refetch()} />;
  }

  // Product price and stock status
  const stockQuantity = Number(product.stockQuantity ?? 0);
  const isInStock = stockQuantity > 0;
  const isTba = product.priceStatus === 'TBA';
  const displayPrice = product.discountActive ? product.effectivePrice : product.price;

  const productImages = [
    ...(Array.isArray(product.images) ? product.images : []),
    ...getArray(imageData),
  ];

  // Specifications from the product API response
  const specifications = Array.isArray(product.specifications)
    ? product.specifications
    : [];

  const reviews = getArray(reviewData);

  // Find this customer's existing review for this product
  const myReviews = myReviewsQuery.data ?? [];

  const existingReview = myReviews.find(
    (review) => Number(review.productId) === Number(id),
  );

  // Find an eligible delivered order item for a new review
  const deliveredOrderItems = deliveredOrderItemsQuery.data ?? [];

  const eligibleOrderItem = deliveredOrderItems.find(
    (item) => Number(item.productId) === Number(id),
  );

  // Existing review must retain its original orderItemId
  const reviewOrderItemId =
    existingReview?.orderItemId ??
    eligibleOrderItem?.orderItemId;

  const flashSaleRemaining = product.flashSaleActive && product.flashSaleRemainingQuantity != null
    ? Number(product.flashSaleRemainingQuantity)
    : stockQuantity;
  const maximumQuantity = Math.max(1, Math.min(stockQuantity, flashSaleRemaining, 10));

  const handleQuantityChange = (nextQuantity) => {
    setQuantity(
      Math.max(1, Math.min(maximumQuantity, nextQuantity)),
    );

    setCartMessage('');
  };

  const averageRating = Number(
    reviewSummary?.averageRating ?? reviewSummary?.rating ?? 0,
  );

  const totalReviews = Number(
    reviewSummary?.totalReviews ??
      reviewSummary?.reviewCount ??
      reviews.length,
  );

  // Buy Now — add selected quantity and continue to checkout
  const handleBuyNow = async () => {
    setCartMessage('');

    if (!isCustomer) {
      setCartMessage(
        'Please log in with your customer account to purchase this product.',
      );
      return;
    }

    if (isTba || !isInStock || addToCartMutation.isPending) {
      return;
    }

    try {
      await addToCartMutation.mutateAsync();
      navigate('/checkout');
    } catch {
      // Error message is already handled by the mutation's onError.
    }
  };

  // Refresh review-related data after submission or update
  const handleReviewSaved = () => {
    queryClient.invalidateQueries({
      queryKey: ['product-reviews', id],
    });

    queryClient.invalidateQueries({
      queryKey: ['product-review-summary', id],
    });

    queryClient.invalidateQueries({
      queryKey: ['my-product-reviews'],
    });

    setReviewPage(0);
  };

  return (
    <div className="min-h-screen bg-white">
      <div className="border-b border-brand-border bg-brand-surface">
        <div className="mx-auto max-w-360 px-4 py-4 sm:px-6 lg:px-8">
          <div className="flex flex-wrap items-center gap-2 text-sm text-brand-muted">
            <Link
              to="/"
              className="transition-colors hover:text-brand-orange"
            >
              Home
            </Link>

            <span>/</span>

            <Link
              to="/products"
              className="transition-colors hover:text-brand-orange"
            >
              Products
            </Link>

            <span>/</span>

            <span className="max-w-56 truncate font-medium text-brand-dark">
              {product.name}
            </span>
          </div>
        </div>
      </div>

      <div className="mx-auto max-w-360 px-4 py-6 sm:px-6 sm:py-8 lg:px-8">
        <Link
          to="/products"
          className="mb-6 inline-flex items-center gap-2 text-sm font-semibold text-brand-muted transition-colors hover:text-brand-orange"
        >
          <ArrowLeft size={17} />
          Back to products
        </Link>

        {/* Main Product Details */}
        <div className="grid items-start gap-8 lg:grid-cols-2 lg:gap-12">
          <ProductGallery
            images={productImages}
            productName={product.name}
          />

          <div className="min-w-0">
            <div className="flex flex-wrap items-center gap-2">
              {product.brandName && (
                <span className="rounded-md bg-brand-surface px-3 py-1 text-xs font-semibold text-brand-muted">
                  {product.brandName}
                </span>
              )}

              {product.categoryName && (
                <span className="text-xs text-brand-muted">
                  {product.categoryName}
                </span>
              )}
            </div>

            <div className="mt-3 flex items-start justify-between gap-4">
              <h1 className="min-w-0 text-2xl font-bold leading-tight text-brand-dark sm:text-3xl">
                {product.name}
              </h1>

              <button
                type="button"
                onClick={handleWishlistToggle}
                disabled={wishlistMutation.isPending}
                aria-label={
                  isWishlisted
                    ? 'Remove product from wishlist'
                    : 'Add product to wishlist'
                }
                aria-pressed={isWishlisted}
                title={
                  isWishlisted
                    ? 'Remove from wishlist'
                    : 'Add to wishlist'
                }
                className={`flex size-11 shrink-0 items-center justify-center rounded-full border border-brand-border transition hover:border-brand-orange hover:text-brand-orange disabled:cursor-not-allowed disabled:opacity-50 ${
                  isWishlisted
                    ? 'text-brand-orange'
                    : 'text-brand-dark'
                }`}
              >
                <Heart
                  size={21}
                  fill={isWishlisted ? 'currentColor' : 'none'}
                />
              </button>
            </div>

            {wishlistMessage && (
              <p
                role="status"
                aria-live="polite"
                className={`mt-2 text-sm ${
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

            {product.sku && (
              <p className="mt-3 text-xs text-brand-muted">
                SKU: {product.sku}
              </p>
            )}

            <a
              href="#reviews"
              className="mt-4 inline-flex items-center gap-2 text-sm text-brand-muted transition-colors hover:text-brand-orange"
            >
              <Star
                size={17}
                className="fill-amber-400 text-amber-400"
              />

              <span>
                {averageRating > 0
                  ? averageRating.toFixed(1)
                  : 'No rating'}
              </span>

              <span>({totalReviews} reviews)</span>
            </a>

            {/* Price and Stock */}
            <div className="mt-6 border-y border-brand-border py-5">
              <p
                className={`text-3xl font-bold ${
                  isTba ? 'text-amber-700' : 'text-brand-orange'
                }`}
              >
                {formatPrice(displayPrice, product.priceStatus)}
              </p>

              {!isTba && product.discountActive && (
                <div className="mt-1 flex flex-wrap items-center gap-2">
                  <p className="text-sm text-brand-muted line-through">{formatPrice(product.price)}</p>
                  <span className="rounded-md bg-red-50 px-2 py-1 text-xs font-semibold text-red-600">{product.flashSaleActive ? 'FLASH SALE' : `${Number(product.discountPercentage || 0).toFixed(0)}% OFF`}</span>
                  <span className="text-xs text-emerald-700">Save {formatPrice(product.discountAmount)}</span>
                </div>
              )}

              {isTba && (
                <p className="mt-2 text-sm text-amber-700">
                  The price of this product has not been announced yet.
                </p>
              )}

              <p
                className={`mt-3 flex items-center gap-2 text-sm font-semibold ${
                  isInStock ? 'text-emerald-600' : 'text-red-500'
                }`}
              >
                <span
                  className={`size-2 rounded-full ${
                    isInStock ? 'bg-emerald-500' : 'bg-red-500'
                  }`}
                />

                {isInStock
                  ? `${stockQuantity} available in stock`
                  : 'Currently out of stock'}
              </p>
              {product.flashSaleActive && <p className="mt-2 text-xs font-semibold text-red-600">Limited flash-sale quantity: {product.flashSaleRemainingQuantity} remaining</p>}
            </div>

            {product.description && (
              <div className="mt-5">
                <h2 className="text-sm font-bold text-brand-dark">
                  Product description
                </h2>

                <p className="mt-2 whitespace-pre-line text-sm leading-7 text-brand-muted">
                  {product.description}
                </p>
              </div>
            )}

            {/* Quantity */}
            <div className="mt-6">
              <p className="mb-3 text-sm font-semibold text-brand-dark">
                Quantity
              </p>

              <div className="inline-flex h-11 items-center rounded-lg border border-brand-border">
                <button
                  type="button"
                  onClick={() => handleQuantityChange(quantity - 1)}
                  disabled={
                    quantity <= 1 || !isInStock || isTba
                  }
                  aria-label="Decrease quantity"
                  className="flex h-full w-11 items-center justify-center text-brand-dark transition-colors hover:text-brand-orange disabled:cursor-not-allowed disabled:opacity-40"
                >
                  <Minus size={16} />
                </button>

                <span className="w-10 text-center text-sm font-semibold text-brand-dark">
                  {quantity}
                </span>

                <button
                  type="button"
                  onClick={() => handleQuantityChange(quantity + 1)}
                  disabled={
                    quantity >= maximumQuantity ||
                    !isInStock ||
                    isTba
                  }
                  aria-label="Increase quantity"
                  className="flex h-full w-11 items-center justify-center text-brand-dark transition-colors hover:text-brand-orange disabled:cursor-not-allowed disabled:opacity-40"
                >
                  <Plus size={16} />
                </button>
              </div>

              {/* Add to Cart and Buy Now */}
              <div className="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-2">
                <button
                  type="button"
                  onClick={() => {
                    setCartMessage('');

                    if (isTba || !isInStock) return;

                    addToCartMutation.mutate();
                  }}
                  disabled={
                    isTba ||
                    !isInStock ||
                    addToCartMutation.isPending
                  }
                  className="flex w-full items-center justify-center gap-2 rounded-lg bg-brand-orange px-4 py-3.5 text-sm font-bold text-white transition-colors hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:bg-brand-muted"
                >
                  <ShoppingCart size={18} />

                  {addToCartMutation.isPending
                    ? 'Processing...'
                    : isTba
                      ? 'TBA'
                      : isInStock
                        ? 'Add to Cart'
                        : 'Out of Stock'}
                </button>

                <button
                  type="button"
                  onClick={handleBuyNow}
                  disabled={
                    isTba ||
                    !isInStock ||
                    addToCartMutation.isPending
                  }
                  className="flex w-full items-center justify-center gap-2 rounded-lg bg-brand-dark px-4 py-3.5 text-sm font-bold text-white transition-colors hover:bg-brand-dark/90 disabled:cursor-not-allowed disabled:opacity-50"
                >
                  {addToCartMutation.isPending ? (
                    'Processing...'
                  ) : (
                    <>
                      {isTba ? 'Price Not Announced' : 'Buy Now'}
                      {!isTba && <ArrowRight size={18} />}
                    </>
                  )}
                </button>
              </div>

              {cartMessage && (
                <p
                  role="status"
                  aria-live="polite"
                  className={`mt-3 text-sm ${
                    addToCartMutation.isError || !isCustomer
                      ? 'text-red-600'
                      : 'text-emerald-600'
                  }`}
                >
                  {cartMessage}
                </p>
              )}
            </div>

            {/* Product Benefits */}
            <div className="mt-6 grid grid-cols-1 gap-3 border-t border-brand-border pt-5 sm:grid-cols-3">
              <div className="flex items-center gap-3">
                <Truck
                  className="shrink-0 text-brand-orange"
                  size={21}
                />

                <span className="text-xs font-medium text-brand-muted">
                  Delivery available
                </span>
              </div>

              <div className="flex items-center gap-3">
                <ShieldCheck
                  className="shrink-0 text-brand-orange"
                  size={21}
                />

                <span className="text-xs font-medium text-brand-muted">
                  Secure checkout
                </span>
              </div>

              <div className="flex items-center gap-3">
                <Package
                  className="shrink-0 text-brand-orange"
                  size={21}
                />

                <span className="text-xs font-medium text-brand-muted">
                  Quality products
                </span>
              </div>
            </div>
          </div>
        </div>

        {/* Product Specifications */}
        <section
          id="specifications"
          className="mt-12 border-t border-brand-border pt-8"
        >
          <div>
            <h2 className="text-xl font-bold text-brand-dark sm:text-2xl">
              Specifications
            </h2>

            <p className="mt-1 text-sm text-brand-muted">
              Key technical details
            </p>
          </div>

          <SpecificationList specifications={specifications} />
        </section>

        {/* Customer Reviews */}
        <section
          id="reviews"
          className="mt-8 overflow-hidden rounded-2xl border-2 border-brand-orange bg-white shadow-sm"
        >
          <div className="h-1 bg-brand-orange" />

          <div className="p-4 sm:p-6 lg:p-7">
            <ReviewSection
              productId={id}
              reviews={reviews}
              summary={reviewSummary}
              pageData={reviewData}
              onPageChange={setReviewPage}
              isAuthenticated={isAuthenticated}
              user={user}
              isCustomer={isCustomer}
              orderItemId={reviewOrderItemId}
              existingReview={existingReview}
              onReviewSaved={handleReviewSaved}
            />
          </div>
        </section>

        {/* Product Discussion */}
        <section
          id="product-discussion-section"
          className="mt-8 overflow-hidden rounded-2xl border-2 border-brand-orange bg-white shadow-sm"
        >
          <div className="h-1 bg-brand-orange" />

          <div className="p-4 sm:p-6 lg:p-7">
            <ProductDiscussion
              productId={id}
              isAuthenticated={isAuthenticated}
              user={user}
            />
          </div>
        </section>
      </div>
    </div>
  );
}

export default ProductDetailsPage;