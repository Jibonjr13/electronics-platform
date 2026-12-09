import { useRef, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import {
  ArrowLeft,
  ArrowRight,
  CheckCircle2,
  CreditCard,
  LoaderCircle,
  MapPin,
  Package,
  Plus,
  ShieldCheck,
  Truck,
} from 'lucide-react';

import { getCart } from '../../api/cartApi';
import {
  createAddress,
  getAddresses,
} from '../../api/addressApi';
import { getShippingMethods } from '../../api/shippingApi';
import { createCheckout } from '../../api/checkoutApi';
import { initiatePayment } from '../../api/paymentApi';
import { collectVoucher, getMyVouchers } from '../../api/customerCouponApi';
import { previewCheckoutEmiOffers } from '../../api/emiOfferApi';

const initialAddress = {
  fullName: '',
  phone: '',
  addressLine: '',
  area: '',
  city: '',
  district: '',
  division: '',
  postalCode: '',
  country: 'Bangladesh',
  isDefault: false,
};

const formatPrice = (amount) =>
  `৳${Number(amount ?? 0).toLocaleString('en-BD', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })}`;

const getErrorMessage = (error) => {
  const data = error?.response?.data;

  if (typeof data?.message === 'string') return data.message;
  if (typeof data?.detail === 'string') return data.detail;

  if (Array.isArray(data?.errors) && data.errors.length > 0) {
    return data.errors
      .map((item) => item.defaultMessage || item.message)
      .filter(Boolean)
      .join(', ');
  }

  if (error?.code === 'ECONNABORTED' || !error?.response) {
    return 'Unable to connect to the server. Please check your internet connection and try again.';
  }

  return 'Something went wrong. Please try again.';
};

const createIdempotencyKey = () => {
  if (globalThis.crypto?.randomUUID) {
    return globalThis.crypto.randomUUID();
  }

  return `${Date.now()}-${Math.random().toString(36).slice(2)}-${Math.random()
    .toString(36)
    .slice(2)}`;
};

const isTrustedGatewayUrl = (value) => {
  try {
    const url = new URL(value);

    return (
      url.protocol === 'https:' &&
      (url.hostname === 'sslcommerz.com' ||
        url.hostname.endsWith('.sslcommerz.com'))
    );
  } catch {
    return false;
  }
};

function SectionTitle({ number, title, description }) {
  return (
    <div className="mb-5 flex items-start gap-3">
      <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-brand-orange text-sm font-semibold text-white">
        {number}
      </span>

      <div>
        <h2 className="text-lg font-semibold text-brand-text">{title}</h2>
        {description && (
          <p className="mt-1 text-sm text-brand-muted">{description}</p>
        )}
      </div>
    </div>
  );
}

function Field({ label, name, value, onChange, required = false, ...props }) {
  return (
    <label className="block">
      <span className="mb-1.5 block text-sm font-medium text-brand-text">
        {label}
        {required && <span className="ml-1 text-red-500">*</span>}
      </span>

      <input
        name={name}
        value={value ?? ''}
        onChange={onChange}
        required={required}
        className="w-full rounded-lg border border-brand-border bg-white px-3.5 py-3 text-sm text-brand-text outline-none transition placeholder:text-gray-400 focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/10"
        {...props}
      />
    </label>
  );
}

const EMPTY_ARRAY = Object.freeze([]);

function CheckoutPage() {
  const queryClient = useQueryClient();

  const [selectedAddressId, setSelectedAddressId] = useState('');
  const [selectedShippingId, setSelectedShippingId] = useState('');
  const [paymentMethod, setPaymentMethod] = useState('COD');
  const [showAddressForm, setShowAddressForm] = useState(false);
  const [addressForm, setAddressForm] = useState(initialAddress);
  const [pageError, setPageError] = useState('');
  const [successOrder, setSuccessOrder] = useState(null);
  const [pendingOnlineOrder, setPendingOnlineOrder] = useState(null);
  const [paymentError, setPaymentError] = useState('');
  const [couponCode, setCouponCode] = useState('');
  const [directCouponCode, setDirectCouponCode] = useState('');
  const [selectedVoucherId, setSelectedVoucherId] = useState('');
  const [emiSelection, setEmiSelection] = useState({ offerId: '', months: '', signature: '' });
  const [voucherMessage, setVoucherMessage] = useState('');

  const checkoutAttemptRef = useRef(null);
  const paymentAttemptRef = useRef({});

  const cartQuery = useQuery({
    queryKey: ['cart'],
    queryFn: getCart,
  });

  const addressesQuery = useQuery({
    queryKey: ['addresses'],
    queryFn: getAddresses,
  });

  const shippingQuery = useQuery({
    queryKey: ['shipping-methods'],
    queryFn: getShippingMethods,
  });

  const vouchersQuery = useQuery({
    queryKey: ['customer-vouchers', 'AVAILABLE'],
    queryFn: () => getMyVouchers('AVAILABLE'),
  });

  const collectVoucherMutation = useMutation({
    mutationFn: collectVoucher,
    onSuccess: async (voucher) => {
      setCouponCode('');
      setVoucherMessage('Voucher collected. Select it from your wallet below.');
      await queryClient.invalidateQueries({ queryKey: ['customer-vouchers'] });
      if (voucher?.voucherId) setSelectedVoucherId(String(voucher.voucherId));
    },
    onError: (error) => setVoucherMessage(getErrorMessage(error)),
  });

  const cart = cartQuery.data;
  const addresses = Array.isArray(addressesQuery.data)
    ? addressesQuery.data
    : EMPTY_ARRAY;

  const shippingMethods = Array.isArray(shippingQuery.data)
    ? shippingQuery.data
    : EMPTY_ARRAY;

  const activeSelectedAddressId =
    selectedAddressId ||
    String(
      (addresses.find((address) => address.isDefault) || addresses[0])
        ?.id ?? '',
    );

  const activeSelectedShippingId =
    selectedShippingId ||
    String(
      (
        shippingMethods.find((method) => method.defaultMethod) ||
        shippingMethods[0]
      )?.id ?? '',
    );

  const selectedAddress = addresses.find(
    (address) => String(address.id) === activeSelectedAddressId,
  );

  const selectedShipping = shippingMethods.find(
    (method) => String(method.id) === activeSelectedShippingId,
  );

  const emiPreviewRequest = {
    addressId: activeSelectedAddressId ? Number(activeSelectedAddressId) : null,
    paymentMethod,
    shippingMethodId: activeSelectedShippingId ? Number(activeSelectedShippingId) : null,
    ...(selectedVoucherId ? { voucherId: Number(selectedVoucherId) } : {}),
    ...(!selectedVoucherId && directCouponCode.trim()
      ? { couponCode: directCouponCode.trim() }
      : {}),
  };
  const emiPreviewSignature = JSON.stringify(emiPreviewRequest);

  const emiOffersQuery = useQuery({
    queryKey: ['checkout-emi-offers-preview', emiPreviewRequest],
    queryFn: () => previewCheckoutEmiOffers(emiPreviewRequest),
    enabled: paymentMethod === 'ONLINE'
      && Boolean(activeSelectedAddressId)
      && Boolean(activeSelectedShippingId)
      && Boolean(cart?.items?.length),
  });

  const activeEmiSelection = emiSelection.signature === emiPreviewSignature
    ? emiSelection
    : { offerId: '', months: '' };

  const subtotal = Number(cart?.subtotal ?? 0);
  const shippingCost = Number(selectedShipping?.deliveryCharge ?? 0);
  const estimatedTotal = subtotal + shippingCost;

  const addressMutation = useMutation({
    mutationFn: createAddress,
    onSuccess: async (createdAddress) => {
      await queryClient.invalidateQueries({ queryKey: ['addresses'] });

      if (createdAddress?.id) {
        setSelectedAddressId(String(createdAddress.id));
      }

      setAddressForm(initialAddress);
      setShowAddressForm(false);
      setPageError('');
    },
    onError: (error) => {
      setPageError(getErrorMessage(error));
    },
  });

  const checkoutMutation = useMutation({
    mutationFn: createCheckout,
  });

  const paymentMutation = useMutation({
    mutationFn: initiatePayment,
  });

  const handleAddressChange = (event) => {
    const { name, value, type, checked } = event.target;

    setAddressForm((current) => ({
      ...current,
      [name]: type === 'checkbox' ? checked : value,
    }));
  };

  const handleAddressSubmit = (event) => {
    event.preventDefault();
    setPageError('');

    addressMutation.mutate(addressForm);
  };

  const startOnlinePayment = async (order) => {
    setPaymentError('');

    const emiOfferId = order.emiOfferId ?? null;
    const emiSelectedInstallment = order.emiSelectedInstallment ?? null;
    const attemptSignature = `${emiOfferId || 'standard'}:${emiSelectedInstallment || 'standard'}`;
    if (!paymentAttemptRef.current[order.orderId]) {
      paymentAttemptRef.current[order.orderId] = {};
    }
    let paymentKey = paymentAttemptRef.current[order.orderId][attemptSignature];

    if (!paymentKey) {
      paymentKey = createIdempotencyKey();
      paymentAttemptRef.current[order.orderId][attemptSignature] = paymentKey;
    }

    try {
      const payment = await paymentMutation.mutateAsync({
        orderId: order.orderId,
        idempotencyKey: paymentKey,
        emiOfferId,
        emiSelectedInstallment,
      });

      if (!isTrustedGatewayUrl(payment.gatewayPageUrl)) {
        setPaymentError(
          'An invalid URL was received from the payment gateway. For security reasons, the redirect was blocked.',
        );
        return;
      }

      window.location.assign(payment.gatewayPageUrl);
    } catch (error) {
      setPaymentError(
        `${getErrorMessage(error)} Your checkout order has already been created. Please retry the same payment attempt instead of creating a new checkout.`,
      );
    }
  };

  const handleCheckout = async (event) => {
    event.preventDefault();
    setPageError('');

    if (!activeSelectedAddressId) {
      setPageError('Please select a delivery address before proceeding to checkout.');
      return;
    }

    if (!activeSelectedShippingId) {
      setPageError('Please select a shipping method.');
      return;
    }

    if (!cart?.items?.length) {
      setPageError('Your cart is empty. Please add products to your cart first.');
      return;
    }

    if (paymentMethod === 'ONLINE' && activeEmiSelection.offerId && !activeEmiSelection.months) {
      setPageError('Please select an installment tenure for the chosen bank EMI offer.');
      return;
    }

    if (paymentMethod === 'ONLINE' && activeEmiSelection.offerId) {
      const selectedOffer = (emiOffersQuery.data || []).find(
        (offer) => String(offer.id) === activeEmiSelection.offerId,
      );
      const tenureAvailable = selectedOffer?.installmentOptions?.includes(
        Number(activeEmiSelection.months),
      );
      if (!selectedOffer || !tenureAvailable) {
        setPageError('The selected EMI offer is no longer available. Please refresh the offer list and select again.');
        return;
      }
    }

    const request = {
      addressId: Number(activeSelectedAddressId),
      paymentMethod,
      shippingMethodId: Number(activeSelectedShippingId),
      ...(selectedVoucherId ? { voucherId: Number(selectedVoucherId) } : {}),
      ...(!selectedVoucherId && directCouponCode.trim() ? { couponCode: directCouponCode.trim() } : {}),
      ...(paymentMethod === 'ONLINE' && activeEmiSelection.offerId
        ? {
            emiOfferId: Number(activeEmiSelection.offerId),
            emiSelectedInstallment: Number(activeEmiSelection.months),
          }
        : {}),
    };

    const signature = JSON.stringify(request);

    if (
      !checkoutAttemptRef.current ||
      checkoutAttemptRef.current.signature !== signature
    ) {
      checkoutAttemptRef.current = {
        signature,
        key: createIdempotencyKey(),
      };
    }

    try {
      const order = await checkoutMutation.mutateAsync({
        ...request,
        idempotencyKey: checkoutAttemptRef.current.key,
      });

      await queryClient.invalidateQueries({ queryKey: ['cart'] });

      checkoutAttemptRef.current = null;

      if (paymentMethod === 'ONLINE') {
        setPendingOnlineOrder(order);
        return;
      }

      setSuccessOrder(order);
    } catch (error) {
      setPageError(getErrorMessage(error));
    }
  };

  const isInitialLoading =
    cartQuery.isLoading ||
    addressesQuery.isLoading ||
    shippingQuery.isLoading;

  const hasQueryError =
    cartQuery.isError ||
    addressesQuery.isError ||
    shippingQuery.isError;

  if (isInitialLoading) {
    return (
      <div className="flex min-h-[55vh] items-center justify-center">
        <LoaderCircle className="h-8 w-8 animate-spin text-brand-orange" />
      </div>
    );
  }

  if (hasQueryError) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-16 text-center">
        <h1 className="text-xl font-semibold text-brand-text">
          Unable to load checkout information
        </h1>
        <p className="mt-2 text-sm text-brand-muted">
          Something went wrong while loading your cart, addresses, or shipping information.
        </p>
        <button
          type="button"
          onClick={() => {
            cartQuery.refetch();
            addressesQuery.refetch();
            shippingQuery.refetch();
          }}
          className="mt-5 rounded-lg bg-brand-orange px-5 py-3 text-sm font-semibold text-white hover:bg-brand-orange-dark"
        >
          Try again
        </button>
      </div>
    );
  }

  if (successOrder) {
    return (
      <div className="mx-auto max-w-2xl px-4 py-16">
        <div className="rounded-2xl border border-brand-border bg-white p-7 text-center shadow-sm sm:p-10">
          <CheckCircle2 className="mx-auto h-16 w-16 text-green-600" />

          <h1 className="mt-5 text-2xl font-bold text-brand-text">
            Order placed successfully
          </h1>

          <p className="mt-2 text-sm text-brand-muted">
            Your order has been placed successfully.
          </p>

          <div className="mt-7 rounded-xl bg-brand-surface p-5 text-left">
            <div className="flex justify-between gap-4 text-sm">
              <span className="text-brand-muted">Order number</span>
              <span className="font-semibold text-brand-text">
                {successOrder.orderNumber}
              </span>
            </div>

            <div className="mt-3 flex justify-between gap-4 text-sm">
              <span className="text-brand-muted">Order status</span>
              <span className="font-semibold text-brand-text">
                {successOrder.status}
              </span>
            </div>

            <div className="mt-3 flex justify-between gap-4 text-sm">
              <span className="text-brand-muted">Payment method</span>
              <span className="font-semibold text-brand-text">
                {successOrder.paymentMethod}
              </span>
            </div>

            <div className="mt-4 space-y-2 border-t border-brand-border pt-4 text-sm">
              <div className="flex justify-between gap-4"><span className="text-brand-muted">Subtotal</span><span className="font-medium text-brand-text">{formatPrice(successOrder.subtotal)}</span></div>
              <div className="flex justify-between gap-4"><span className="text-brand-muted">Shipping</span><span className="font-medium text-brand-text">{formatPrice(successOrder.shippingCost)}</span></div>
              {Number(successOrder.productDiscountAmount) > 0 && <div className="flex justify-between gap-4"><span className="text-brand-muted">Product discounts</span><span className="font-medium text-emerald-700">−{formatPrice(successOrder.productDiscountAmount)}</span></div>}
              {Number(successOrder.couponDiscountAmount) > 0 && <div className="flex justify-between gap-4"><span className="text-brand-muted">Coupon discount</span><span className="font-medium text-emerald-700">−{formatPrice(successOrder.couponDiscountAmount)}</span></div>}
              <div className="flex justify-between gap-4 border-t border-brand-border pt-3"><span className="font-semibold text-brand-text">Total</span><span className="text-lg font-bold text-brand-orange">{formatPrice(successOrder.totalAmount)}</span></div>
            </div>
          </div>

          <div className="mt-7 flex flex-col justify-center gap-3 sm:flex-row">
            <Link
              to="/products"
              className="rounded-lg bg-brand-orange px-6 py-3 text-sm font-semibold text-white transition hover:bg-brand-orange-dark"
            >
              Continue shopping
            </Link>

            <Link
              to="/"
              className="rounded-lg border border-brand-border px-6 py-3 text-sm font-semibold text-brand-text transition hover:bg-brand-surface"
            >
              Back to home
            </Link>
          </div>
        </div>
      </div>
    );
  }

  if (pendingOnlineOrder) {
    return (
      <div className="mx-auto max-w-2xl px-4 py-16">
        <div className="rounded-2xl border border-brand-border bg-white p-7 shadow-sm sm:p-10">
          <div className="flex items-center gap-3">
            <CreditCard className="h-8 w-8 text-brand-orange" />
            <h1 className="text-xl font-bold text-brand-text">
              Online payment
            </h1>
          </div>

          <p className="mt-4 text-sm leading-6 text-brand-muted">
            Your order and payment preference have been saved. Continue to SSLCommerz to complete the payment.
          </p>

          <div className="mt-6 rounded-xl bg-brand-surface p-5">
            <div className="flex justify-between gap-3 text-sm">
              <span className="text-brand-muted">Order number</span>
              <span className="font-semibold text-brand-text">
                {pendingOnlineOrder.orderNumber}
              </span>
            </div>

            <div className="mt-3 flex justify-between gap-3 text-sm">
              <span className="text-brand-muted">Order total</span>
              <span className="font-bold text-brand-orange">
                {formatPrice(pendingOnlineOrder.totalAmount)}
              </span>
            </div>
          </div>

          {pendingOnlineOrder.emiOfferId && (
            <div className="mt-5 rounded-xl border border-brand-orange/30 bg-brand-orange/5 p-4">
              <p className="text-sm font-semibold text-brand-text">Bank EMI selected</p>
              <p className="mt-1 text-sm text-brand-muted">
                {pendingOnlineOrder.emiSelectedInstallment} monthly installments. This selection was saved with your order.
              </p>
            </div>
          )}

          {paymentError && (
            <p className="mt-5 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
              {paymentError}
            </p>
          )}

          <button
            type="button"
            onClick={() => startOnlinePayment(pendingOnlineOrder)}
            disabled={paymentMutation.isPending}
            className="mt-6 flex w-full items-center justify-center gap-2 rounded-lg bg-brand-orange px-5 py-3 font-semibold text-white transition hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-60"
          >
            {paymentMutation.isPending ? (
              <>
                <LoaderCircle className="h-5 w-5 animate-spin" />
                Connecting to payment gateway...
              </>
            ) : (
              <>
                {paymentError ? 'Retry payment connection' : 'Continue to SSLCommerz'}
                <ArrowRight className="h-4 w-4" />
              </>
            )}
          </button>

          <p className="mt-4 text-xs leading-5 text-brand-muted">
            The same payment attempt will be reused. Do not create a new order or payment attempt until the payment status has been confirmed.
          </p>

          <Link
            to="/"
            className="mt-5 block text-center text-sm font-medium text-brand-muted hover:text-brand-orange"
          >
            Back to home
          </Link>
        </div>
      </div>
    );
  }

  if (!cart?.items?.length) {
    return (
      <div className="mx-auto max-w-2xl px-4 py-20 text-center">
        <Package className="mx-auto h-14 w-14 text-brand-muted" />
        <h1 className="mt-5 text-2xl font-bold text-brand-text">
          Your cart is empty
        </h1>
        <p className="mt-2 text-sm text-brand-muted">
          Please add products to your cart before proceeding to checkout.
        </p>
        <Link
          to="/products"
          className="mt-6 inline-flex items-center gap-2 rounded-lg bg-brand-orange px-6 py-3 text-sm font-semibold text-white hover:bg-brand-orange-dark"
        >
          Browse products
          <ArrowRight className="h-4 w-4" />
        </Link>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-brand-surface/50">
      <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
        <Link
          to="/cart"
          className="mb-5 inline-flex items-center gap-2 text-sm font-medium text-brand-muted transition hover:text-brand-orange"
        >
          <ArrowLeft className="h-4 w-4" />
          Back to cart
        </Link>

        <div className="mb-8">
          <h1 className="text-2xl font-bold tracking-tight text-brand-text sm:text-3xl">
            Checkout
          </h1>
          <p className="mt-2 text-sm text-brand-muted">
            Provide your delivery information and choose a payment method.
          </p>
        </div>

        <form
          onSubmit={handleCheckout}
          className="grid grid-cols-1 items-start gap-6 lg:grid-cols-[minmax(0,1fr)_380px]"
        >
          <div className="space-y-6">
            <section className="rounded-xl border border-brand-border bg-white p-5 shadow-sm sm:p-6">
              <SectionTitle
                number="1"
                title="Delivery address"
                description="Where would you like your order to be delivered?"
              />

              {addresses.length > 0 ? (
                <div className="space-y-3">
                  {addresses.map((address) => {
                    const selected =
                      String(address.id) === activeSelectedAddressId;

                    return (
                      <label
                        key={address.id}
                        className={`flex cursor-pointer gap-3 rounded-xl border p-4 transition ${
                          selected
                            ? 'border-brand-orange bg-brand-orange/5 ring-1 ring-brand-orange'
                            : 'border-brand-border hover:border-gray-300'
                        }`}
                      >
                        <input
                          type="radio"
                          name="deliveryAddress"
                          value={address.id ?? ''}
                          checked={selected ?? false}
                          onChange={() =>
                            setSelectedAddressId(String(address.id))
                          }
                          className="mt-1 h-4 w-4 accent-brand-orange"
                        />

                        <div className="min-w-0 flex-1">
                          <div className="flex flex-wrap items-center gap-2">
                            <span className="font-semibold text-brand-text">
                              {address.fullName}
                            </span>

                            {address.isDefault && (
                              <span className="rounded-full bg-green-50 px-2.5 py-1 text-xs font-medium text-green-700">
                                Default
                              </span>
                            )}
                          </div>

                          <p className="mt-1 text-sm text-brand-muted">
                            {address.phone}
                          </p>

                          <p className="mt-1 text-sm leading-5 text-brand-muted">
                            {[
                              address.addressLine,
                              address.area,
                              address.city,
                              address.district,
                              address.division,
                              address.postalCode,
                              address.country,
                            ]
                              .filter(Boolean)
                              .join(', ')}
                          </p>
                        </div>

                        {selected && (
                          <CheckCircle2 className="h-5 w-5 shrink-0 text-brand-orange" />
                        )}
                      </label>
                    );
                  })}
                </div>
              ) : (
                <div className="rounded-lg border border-dashed border-brand-border p-5 text-center">
                  <MapPin className="mx-auto h-8 w-8 text-brand-muted" />
                  <p className="mt-2 text-sm text-brand-muted">
                    You don't have any saved addresses yet. Add a delivery address to continue checkout.
                  </p>
                </div>
              )}

              <button
                type="button"
                onClick={() => {
                  setShowAddressForm((current) => !current);
                  setPageError('');
                }}
                className="mt-4 inline-flex items-center gap-2 text-sm font-semibold text-brand-orange hover:text-brand-orange-dark"
              >
                <Plus className="h-4 w-4" />
                {showAddressForm ? 'Cancel adding address' : 'Add new address'}
              </button>

              {showAddressForm && (
                <div className="mt-5 border-t border-brand-border pt-5">
                  <h3 className="mb-4 font-semibold text-brand-text">
                    New delivery address
                  </h3>

                  <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                    <Field
                      label="Full name"
                      name="fullName"
                      value={addressForm.fullName}
                      onChange={handleAddressChange}
                      placeholder="Your full name"
                      required
                      maxLength={150}
                    />

                    <Field
                      label="Phone number"
                      name="phone"
                      value={addressForm.phone}
                      onChange={handleAddressChange}
                      placeholder="+8801XXXXXXXXX"
                      required
                      maxLength={20}
                    />

                    <div className="sm:col-span-2">
                      <Field
                        label="Address"
                        name="addressLine"
                        value={addressForm.addressLine}
                        onChange={handleAddressChange}
                        placeholder="House, road, street"
                        required
                        maxLength={255}
                      />
                    </div>

                    <Field
                      label="Area"
                      name="area"
                      value={addressForm.area}
                      onChange={handleAddressChange}
                      placeholder="Area / locality"
                      maxLength={100}
                    />

                    <Field
                      label="City"
                      name="city"
                      value={addressForm.city}
                      onChange={handleAddressChange}
                      placeholder="City"
                      required
                      maxLength={100}
                    />

                    <Field
                      label="District"
                      name="district"
                      value={addressForm.district}
                      onChange={handleAddressChange}
                      placeholder="District"
                      required
                      maxLength={100}
                    />

                    <Field
                      label="Division"
                      name="division"
                      value={addressForm.division}
                      onChange={handleAddressChange}
                      placeholder="Division"
                      maxLength={100}
                    />

                    <Field
                      label="Postal code"
                      name="postalCode"
                      value={addressForm.postalCode}
                      onChange={handleAddressChange}
                      placeholder="Postal code"
                      maxLength={20}
                    />

                    <Field
                      label="Country"
                      name="country"
                      value={addressForm.country}
                      onChange={handleAddressChange}
                      required
                      maxLength={100}
                    />
                  </div>

                  <label className="mt-4 flex cursor-pointer items-center gap-2 text-sm text-brand-text">
                    <input
                      type="checkbox"
                      name="isDefault"
                      checked={addressForm.isDefault ?? false}
                      onChange={handleAddressChange}
                      className="h-4 w-4 accent-brand-orange"
                    />
                    Set as default address
                  </label>

                  <button
                    type="button"
                    onClick={handleAddressSubmit}
                    disabled={addressMutation.isPending}
                    className="mt-5 inline-flex items-center justify-center gap-2 rounded-lg bg-brand-dark px-5 py-3 text-sm font-semibold text-white transition hover:bg-black disabled:cursor-not-allowed disabled:opacity-60"
                  >
                    {addressMutation.isPending && (
                      <LoaderCircle className="h-4 w-4 animate-spin" />
                    )}
                    Save address
                  </button>
                </div>
              )}
            </section>

            <section className="rounded-xl border border-brand-border bg-white p-5 shadow-sm sm:p-6">
              <SectionTitle
                number="2"
                title="Shipping method"
                description="Choose your preferred delivery option."
              />

              {shippingMethods.length === 0 ? (
                <p className="rounded-lg bg-brand-surface p-4 text-sm text-brand-muted">
                  No shipping methods are currently available.
                </p>
              ) : (
                <div className="space-y-3">
                  {shippingMethods.map((method) => {
                    const selected =
                      String(method.id) === activeSelectedShippingId;

                    return (
                      <label
                        key={method.id}
                        className={`flex cursor-pointer items-start gap-3 rounded-xl border p-4 transition ${
                          selected
                            ? 'border-brand-orange bg-brand-orange/5 ring-1 ring-brand-orange'
                            : 'border-brand-border hover:border-gray-300'
                        }`}
                      >
                        <input
                          type="radio"
                          name="shippingMethod"
                          value={method.id ?? ''}
                          checked={selected ?? false}
                          onChange={() =>
                            setSelectedShippingId(String(method.id))
                          }
                          className="mt-1 h-4 w-4 accent-brand-orange"
                        />

                        <Truck className="mt-0.5 h-5 w-5 shrink-0 text-brand-orange" />

                        <div className="min-w-0 flex-1">
                          <div className="flex flex-wrap justify-between gap-2">
                            <span className="font-semibold text-brand-text">
                              {method.name}
                            </span>
                            <span className="text-sm font-semibold text-brand-text">
                              {formatPrice(method.deliveryCharge)}
                            </span>
                          </div>

                          {method.description && (
                            <p className="mt-1 text-sm text-brand-muted">
                              {method.description}
                            </p>
                          )}

                          {method.estimatedMinDays != null &&
                            method.estimatedMaxDays != null && (
                              <p className="mt-1 text-xs text-brand-muted">
                                Estimated delivery: {method.estimatedMinDays}
                                {method.estimatedMinDays !==
                                  method.estimatedMaxDays &&
                                  `–${method.estimatedMaxDays}`}{' '}
                                days
                              </p>
                            )}
                        </div>
                      </label>
                    );
                  })}
                </div>
              )}
            </section>

            <section className="rounded-xl border border-brand-border bg-white p-5 shadow-sm sm:p-6">
              <SectionTitle number="3" title="Coupons & vouchers (optional)" description="Collect a coupon or use an available wallet voucher." />
              <div className="grid gap-3 sm:grid-cols-2">
                <div className="flex min-w-0 flex-col gap-2 sm:flex-row">
                <input id="checkoutpage-enter_coupon_code_to_collect-1" name="checkoutpage_enter_coupon_code_to_collect_1" value={couponCode ?? ''} onChange={(e) => { setCouponCode(e.target.value); setSelectedVoucherId(''); }} maxLength={60} placeholder="Enter coupon code to collect" className="min-w-0 flex-1 rounded-lg border border-brand-border px-3 py-2.5 text-sm outline-none focus:border-brand-orange" />
                <button type="button" disabled={!couponCode.trim() || collectVoucherMutation.isPending} onClick={() => collectVoucherMutation.mutate(couponCode.trim())} className="rounded-lg border border-brand-orange px-4 py-2.5 text-sm font-semibold text-brand-orange hover:bg-brand-orange/5 disabled:opacity-50">{collectVoucherMutation.isPending ? 'Collecting…' : 'Collect voucher'}</button>
                </div>
                <input id="checkoutpage-direct_coupon_code_non_collectible-2" name="checkoutpage_direct_coupon_code_non_collectible_2" value={directCouponCode ?? ''} onChange={(e) => { setDirectCouponCode(e.target.value); setSelectedVoucherId(''); }} maxLength={60} placeholder="Direct coupon code (non-collectible)" className="min-w-0 rounded-lg border border-brand-border px-3 py-2.5 text-sm outline-none focus:border-brand-orange" />
              </div>
              {voucherMessage && <p className="mt-2 text-xs text-brand-muted">{voucherMessage}</p>}
              <label className="mt-4 block text-sm font-medium text-brand-dark">Available wallet vouchers
                <select id="checkoutpage-selectedvoucherid-3" name="checkoutpage_selectedvoucherid_3" value={selectedVoucherId ?? ''} onChange={(e) => { setSelectedVoucherId(e.target.value); if (e.target.value) { setCouponCode(''); setDirectCouponCode(''); } }} className="mt-1.5 w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm">
                  <option value="">No voucher selected</option>
                  {(vouchersQuery.data || []).filter((voucher) => voucher.status === 'AVAILABLE').map((voucher) => <option key={voucher.voucherId} value={voucher.voucherId}>{voucher.code} — {voucher.name} ({voucher.discountType === 'PERCENTAGE' ? `${voucher.discountValue}%` : formatPrice(voucher.discountValue)})</option>)}
                </select>
              </label>
              <p className="mt-2 text-xs text-brand-muted">Collectible coupons must be collected into your wallet before checkout. Final eligibility and discount are calculated by the server.</p>
            </section>

            <section className="rounded-xl border border-brand-border bg-white p-5 shadow-sm sm:p-6">
              <SectionTitle
                number="4"
                title="Payment method"
                description="How would you like to pay?"
              />

              <div className="space-y-3">
                <label
                  className={`flex cursor-pointer items-center gap-3 rounded-xl border p-4 transition ${
                    paymentMethod === 'COD'
                      ? 'border-brand-orange bg-brand-orange/5 ring-1 ring-brand-orange'
                      : 'border-brand-border hover:border-gray-300'
                  }`}
                >
                  <input
                    type="radio"
                    name="paymentMethod"
                    value="COD"
                    checked={paymentMethod === 'COD' ?? false}
                    onChange={() => setPaymentMethod('COD')}
                    className="h-4 w-4 accent-brand-orange"
                  />

                  <Package className="h-5 w-5 text-brand-orange" />

                  <div>
                    <p className="font-semibold text-brand-text">
                      Cash on Delivery
                    </p>
                    <p className="mt-1 text-xs text-brand-muted">
                      Pay when your order is delivered.
                    </p>
                  </div>
                </label>

                <label
                  className={`flex cursor-pointer items-center gap-3 rounded-xl border p-4 transition ${
                    paymentMethod === 'ONLINE'
                      ? 'border-brand-orange bg-brand-orange/5 ring-1 ring-brand-orange'
                      : 'border-brand-border hover:border-gray-300'
                  }`}
                >
                  <input
                    type="radio"
                    name="paymentMethod"
                    value="ONLINE"
                    checked={paymentMethod === 'ONLINE' ?? false}
                    onChange={() => setPaymentMethod('ONLINE')}
                    className="h-4 w-4 accent-brand-orange"
                  />

                  <CreditCard className="h-5 w-5 text-brand-orange" />

                  <div>
                    <p className="font-semibold text-brand-text">
                      Online Payment
                    </p>
                    <p className="mt-1 text-xs text-brand-muted">
                      Pay securely using the SSLCommerz payment gateway.
                    </p>
                  </div>
                </label>
              </div>

              {paymentMethod === 'ONLINE' && (
                <section className="mt-5 rounded-xl border border-brand-border p-4">
                  <div className="flex items-center justify-between gap-3">
                    <h3 className="font-semibold text-brand-text">Bank EMI (optional)</h3>
                    {emiOffersQuery.isFetching && (
                      <LoaderCircle className="h-4 w-4 animate-spin text-brand-orange" />
                    )}
                  </div>
                  <p className="mt-1 text-xs leading-5 text-brand-muted">
                    Select your bank offer and installment tenure before placing the order. Eligibility and installment amounts are verified by the server.
                  </p>

                  {emiOffersQuery.isLoading ? (
                    <p className="mt-3 text-sm text-brand-muted">Checking eligible bank EMI offers…</p>
                  ) : emiOffersQuery.isError ? (
                    <p className="mt-3 text-sm text-red-600">
                      Bank EMI offers could not be loaded. You may continue with regular online payment.
                    </p>
                  ) : (emiOffersQuery.data || []).length === 0 ? (
                    <p className="mt-3 text-sm text-brand-muted">No bank EMI offers are eligible for this cart and delivery selection.</p>
                  ) : (
                    <div className="mt-3 space-y-3">
                      <label className="block text-sm text-brand-dark">Issuer offer
                        <select id="checkoutpage-offerid-4" name="checkoutpage_offerid_4"
                          value={activeEmiSelection.offerId ?? ''}
                          onChange={(event) => setEmiSelection({ offerId: event.target.value, months: '', signature: emiPreviewSignature })}
                          className="mt-1.5 w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm"
                        >
                          <option value="">Regular online payment (no EMI)</option>
                          {emiOffersQuery.data.map((offer) => (
                            <option key={offer.id} value={offer.id}>
                              {offer.issuerName} — {offer.offerName} ({offer.interestRate}% interest)
                            </option>
                          ))}
                        </select>
                      </label>

                      {activeEmiSelection.offerId && (() => {
                        const offer = emiOffersQuery.data.find(
                          (item) => String(item.id) === activeEmiSelection.offerId,
                        );
                        const quotes = offer?.installmentQuotes || [];
                        return (
                          <label className="block text-sm text-brand-dark">Installment tenure
                            <select id="checkoutpage-months-5" name="checkoutpage_months_5"
                              value={activeEmiSelection.months ?? ''}
                              onChange={(event) => setEmiSelection((current) => ({ ...current, months: event.target.value, signature: emiPreviewSignature }))}
                              className="mt-1.5 w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm"
                            >
                              <option value="">Select tenure</option>
                              {quotes.map((quote) => (
                                <option key={quote.months} value={quote.months}>
                                  {quote.months} months · {formatPrice(quote.monthlyInstallment)}/month · Total {formatPrice(quote.totalPayable)}
                                </option>
                              ))}
                            </select>
                          </label>
                        );
                      })()}
                    </div>
                  )}
                </section>
              )}

              <div className="mt-4 flex items-start gap-2 rounded-lg bg-brand-surface p-3">
                <ShieldCheck className="mt-0.5 h-5 w-5 shrink-0 text-green-600" />
                <p className="text-xs leading-5 text-brand-muted">
                  Payment and order verification are handled by the backend.
                  The server independently calculates the final amount.
                </p>
              </div>
            </section>

            {pageError && (
              <div className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-700">
                {pageError}
              </div>
            )}
          </div>

          <aside className="lg:sticky lg:top-6">
            <div className="rounded-xl border border-brand-border bg-white p-5 shadow-sm sm:p-6">
              <h2 className="text-lg font-semibold text-brand-text">
                Order summary
              </h2>

              <div className="mt-5 max-h-72 space-y-4 overflow-y-auto">
                {cart.items.map((item) => (
                  <div
                    key={item.id ?? item.productId}
                    className="flex gap-3"
                  >
                    <div className="h-16 w-16 shrink-0 overflow-hidden rounded-lg bg-brand-surface">
                      {item.imageUrl ? (
                        <img width={240} height={240}
                          src={item.imageUrl}
                          alt={item.productName}
                          className="h-full w-full object-contain"
                        />
                      ) : (
                        <div className="flex h-full items-center justify-center">
                          <Package className="h-6 w-6 text-brand-muted" />
                        </div>
                      )}
                    </div>

                    <div className="min-w-0 flex-1">
                      <p className="line-clamp-2 text-sm font-medium text-brand-text">
                        {item.productName}
                      </p>
                      <p className="mt-1 text-xs text-brand-muted">
                        Qty: {item.quantity}
                      </p>
                      <p className="mt-1 text-sm font-semibold text-brand-text">
                        {formatPrice(item.lineTotal)}
                      </p>
                    </div>
                  </div>
                ))}
              </div>

              <div className="my-5 border-t border-brand-border" />

              <div className="space-y-3 text-sm">
                <div className="flex justify-between gap-3">
                  <span className="text-brand-muted">
                    Subtotal ({cart.totalQuantity} items)
                  </span>
                  <span className="font-medium text-brand-text">
                    {formatPrice(subtotal)}
                  </span>
                </div>

                <div className="flex justify-between gap-3">
                  <span className="text-brand-muted">Shipping</span>
                  <span className="font-medium text-brand-text">
                    {selectedShipping
                      ? formatPrice(shippingCost)
                      : 'Select shipping'}
                  </span>
                </div>

                <div className="flex justify-between gap-3">
                  <span className="text-brand-muted">Discount</span>
                  <span className="font-medium text-brand-text">
                    Calculated at checkout
                  </span>
                </div>
              </div>

              <div className="my-5 border-t border-brand-border" />

              <div className="flex items-center justify-between gap-3">
                <span className="font-semibold text-brand-text">
                  Estimated total
                </span>
                <span className="text-xl font-bold text-brand-orange">
                  {formatPrice(estimatedTotal)}
                </span>
              </div>

              <p className="mt-2 text-xs leading-5 text-brand-muted">
                The backend will calculate the final payable amount during checkout.
              </p>

              <button
                type="submit"
                disabled={
                  checkoutMutation.isPending ||
                  (paymentMethod === 'ONLINE' && emiOffersQuery.isLoading) ||
                  (paymentMethod === 'ONLINE' && Boolean(activeEmiSelection.offerId) && !activeEmiSelection.months) ||
                  addressMutation.isPending ||
                  addresses.length === 0 ||
                  shippingMethods.length === 0 ||
                  !selectedAddress ||
                  !selectedShipping
                }
                className="mt-6 flex w-full items-center justify-center gap-2 rounded-lg bg-brand-orange px-5 py-3.5 text-sm font-semibold text-white transition hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-50"
              >
                {checkoutMutation.isPending ? (
                  <>
                    <LoaderCircle className="h-5 w-5 animate-spin" />
                    Processing order...
                  </>
                ) : (
                  <>
                    {paymentMethod === 'ONLINE'
                      ? 'Place order & continue to payment'
                      : 'Place order'}
                    <ArrowRight className="h-4 w-4" />
                  </>
                )}
              </button>

              <p className="mt-4 text-center text-xs text-brand-muted">
                Your order is protected by secure checkout.
              </p>
            </div>
          </aside>
        </form>
      </div>
    </div>
  );
}

export default CheckoutPage;
