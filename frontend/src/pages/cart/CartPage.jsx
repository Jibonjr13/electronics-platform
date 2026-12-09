import { useFeedback } from '../../components/feedback/FeedbackProvider';

import {
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query';

import {
  ArrowLeft,
  ArrowRight,
  LoaderCircle,
  Package,
  ShoppingBag,
  Trash2,
} from 'lucide-react';

import { Link } from 'react-router-dom';

import {
  clearCart,
  getCart,
  removeCartItem,
  updateCartItemQuantity,
} from '../../api/cartApi';

import CartItem from '../../components/cart/CartItem';


function formatPrice(amount) {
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


function getErrorMessage(error) {
  return getApiErrorMessage(error, 'We could not complete that action. Please try again.');
}


function CartPage() {
  const { confirm } = useFeedback();
  const queryClient = useQueryClient();

  const {
    data: cart,
    isLoading,
    isError,
    error,
    refetch,
  } = useQuery({
    queryKey: ['cart'],
    queryFn: getCart,
  });


  // Update quantity
  const quantityMutation = useMutation({
    mutationFn: updateCartItemQuantity,

    onSuccess: (data) => {
      queryClient.setQueryData(['cart'], data);
    },

    onError: () => {
      queryClient.invalidateQueries({ queryKey: ['cart'] });
    },
  });


  // Remove item
  const removeMutation = useMutation({
    mutationFn: removeCartItem,

    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['cart'] });
    },
  });


  // Clear cart
  const clearMutation = useMutation({
    mutationFn: clearCart,

    onSuccess: () => {
      queryClient.setQueryData(['cart'], {
        cartId: cart?.cartId ?? null,
        items: [],
        totalQuantity: 0,
        subtotal: 0,
        containsTbaItems: false,
      });
    },
  });


  const items = cart?.items || [];
  const isEmpty = items.length === 0;

  const containsTbaItems =
    cart?.containsTbaItems === true ||
    items.some((item) => item.priceStatus === 'TBA');

  const isUpdating = quantityMutation.isPending;
  const isRemoving = removeMutation.isPending;
  const isClearing = clearMutation.isPending;


  const handleQuantityChange = (productId, quantity) => {
    quantityMutation.mutate({ productId, quantity });
  };


  const handleRemove = (productId) => {
    removeMutation.mutate(productId);
  };


  const handleClear = () => {
    confirm({
      title: 'Clear your cart?',
      message: 'All items will be removed from your cart.',
      confirmLabel: 'Clear cart',
      destructive: true,
    }).then((confirmed) => {
      if (confirmed) clearMutation.mutate();
    });
  };


  const mutationError =
    quantityMutation.error ||
    removeMutation.error ||
    clearMutation.error;


  const subtotalDisplay = containsTbaItems
    ? 'To Be Announced'
    : formatPrice(cart?.subtotal);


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
                  <ShoppingBag size={28} className="sm:hidden" />
                  <ShoppingBag size={34} className="hidden sm:block" />
                </div>

                <div className="min-w-0">

                  <h1 className="text-xl font-bold tracking-tight text-brand-dark sm:text-3xl">
                    Shopping Cart
                  </h1>

                  <p className="mt-1 text-xs text-brand-muted sm:text-sm">
                    {cart?.totalQuantity || 0} items in your cart
                  </p>

                </div>

              </div>

              {/* Cart Actions */}
              <div className="flex shrink-0 items-center gap-2 sm:gap-3">

                <Link
                  to="/products"
                  className="inline-flex items-center gap-1.5 rounded-lg border border-brand-border px-3 py-2 text-xs font-semibold text-brand-dark transition hover:border-brand-orange hover:text-brand-orange sm:gap-2 sm:px-4 sm:py-2.5 sm:text-sm"
                >
                  <ArrowLeft size={16} />
                  <span className="hidden sm:inline">
                    Continue Shopping
                  </span>
                  <span className="sm:hidden">
                    Shop
                  </span>
                </Link>

                {!isLoading && !isError && !isEmpty && (
                  <button
                    type="button"
                    onClick={handleClear}
                    disabled={isClearing}
                    className="inline-flex items-center gap-1.5 rounded-lg px-2 py-2 text-xs font-semibold text-red-600 transition hover:bg-red-50 disabled:opacity-50 sm:gap-2 sm:px-3 sm:py-2.5 sm:text-sm"
                  >
                    <Trash2 size={16} />
                    <span className="hidden sm:inline">
                      {isClearing ? 'Clearing...' : 'Clear Cart'}
                    </span>
                    <span className="sm:hidden">
                      Clear
                    </span>
                  </button>
                )}

              </div>

            </div>


            {/* Cart Content */}
            <div className="mt-5 sm:mt-6">

              {/* Loading State */}
              {isLoading ? (

                <div className="flex min-h-64 items-center justify-center">
                  <LoaderCircle
                    className="animate-spin text-brand-orange"
                    size={34}
                  />
                </div>

              ) : isError ? (

                /* Error State */
                <div className="rounded-xl border border-brand-border bg-brand-surface/40 px-5 py-14 text-center">

                  <div className="mx-auto flex size-14 items-center justify-center rounded-full bg-white text-brand-muted">
                    <ShoppingBag size={28} />
                  </div>

                  <h2 className="mt-4 text-lg font-semibold text-brand-dark">
                    Unable to load your cart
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

                </div>

              ) : isEmpty ? (

                /* Empty Cart State */
                <div className="rounded-xl border border-dashed border-brand-border bg-brand-surface/40 px-5 py-14 text-center">

                  <div className="mx-auto flex size-16 items-center justify-center rounded-full bg-white text-brand-muted">
                    <ShoppingBag size={30} />
                  </div>

                  <h2 className="mt-5 text-xl font-semibold text-brand-dark">
                    Your cart is empty
                  </h2>

                  <p className="mx-auto mt-2 max-w-md text-sm leading-6 text-brand-muted">
                    Looks like you haven't added anything to your cart yet.
                    Explore our collection and find something you like.
                  </p>

                  <Link
                    to="/products"
                    className="mt-6 inline-flex items-center gap-2 rounded-lg bg-brand-orange px-6 py-3 text-sm font-semibold text-white transition hover:bg-brand-orange-dark"
                  >
                    Explore Products
                    <ArrowRight size={16} />
                  </Link>

                </div>

              ) : (

                /* Cart Items and Order Summary */
                <>

                  {/* Mutation Error */}
                  {mutationError && (
                    <div
                      role="alert"
                      className="mb-5 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"
                    >
                      {getErrorMessage(mutationError)}
                    </div>
                  )}


                  <div className="grid grid-cols-1 items-start gap-5 lg:grid-cols-3 lg:gap-6">

                    {/* Cart Items */}
                    <section className="min-w-0 rounded-xl border border-brand-border bg-white px-3 sm:px-5 lg:col-span-2">

                      <div className="border-b border-brand-border py-4">
                        <h2 className="text-base font-semibold text-brand-dark">
                          Cart Items
                        </h2>
                      </div>

                      {items.map((item) => (
                        <CartItem
                          key={item.id}
                          item={item}
                          onQuantityChange={handleQuantityChange}
                          onRemove={handleRemove}
                          updating={isUpdating}
                          removing={isRemoving}
                        />
                      ))}

                    </section>


                    {/* Order Summary */}
                    <aside className="rounded-xl border border-brand-border bg-brand-surface/30 p-4 sm:p-5">

                      <div className="flex items-center gap-2 border-b border-brand-border pb-4">
                        <Package
                          size={20}
                          className="text-brand-orange"
                        />

                        <h2 className="text-base font-semibold text-brand-dark">
                          Order Summary
                        </h2>
                      </div>


                      {/* TBA Warning */}
                      {containsTbaItems && (
                        <div
                          role="status"
                          className="mt-5 rounded-lg border border-amber-200 bg-amber-50 p-3 text-sm leading-6 text-amber-800"
                        >
                          Your cart contains products whose prices have not
                          been announced yet. Remove those products to proceed
                          to checkout.
                        </div>
                      )}


                      {/* Price Details */}
                      <div className="mt-5 space-y-4 border-b border-brand-border pb-5">

                        <div className="flex justify-between gap-4 text-sm">

                          <span className="text-brand-muted">
                            Items ({cart?.totalQuantity || 0})
                          </span>

                          <span
                            className={`text-right font-medium ${
                              containsTbaItems
                                ? 'text-amber-700'
                                : 'text-brand-dark'
                            }`}
                          >
                            {subtotalDisplay}
                          </span>

                        </div>

                        <div className="flex justify-between gap-4 text-sm">

                          <span className="text-brand-muted">
                            Shipping
                          </span>

                          <span className="text-right text-brand-muted">
                            Calculated at checkout
                          </span>

                        </div>

                      </div>


                      {/* Subtotal */}
                      <div className="flex justify-between gap-4 py-5">

                        <span className="font-semibold text-brand-dark">
                          Subtotal
                        </span>

                        <span
                          className={`text-right text-lg font-bold ${
                            containsTbaItems
                              ? 'text-amber-700'
                              : 'text-brand-orange'
                          }`}
                        >
                          {subtotalDisplay}
                        </span>

                      </div>


                      {/* Checkout Button */}
                      {containsTbaItems ? (

                        <button
                          type="button"
                          disabled
                          className="flex w-full cursor-not-allowed items-center justify-center rounded-lg bg-gray-300 px-5 py-3.5 text-sm font-semibold text-gray-600"
                        >
                          Checkout Unavailable
                        </button>

                      ) : (

                        <Link
                          to="/checkout"
                          className="flex w-full items-center justify-center gap-2 rounded-lg bg-brand-orange px-5 py-3.5 text-sm font-semibold text-white transition hover:bg-brand-orange-dark"
                        >
                          Proceed to Checkout
                          <ArrowRight size={17} />
                        </Link>

                      )}


                      <p className="mt-4 text-center text-xs leading-5 text-brand-muted">
                        Shipping charges and final payable amount will be
                        calculated during checkout.
                      </p>

                    </aside>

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

export default CartPage;
