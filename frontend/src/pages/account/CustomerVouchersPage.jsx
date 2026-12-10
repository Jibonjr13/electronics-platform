
import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowDownToLine,
  Gift,
  LoaderCircle,
  RefreshCw,
  TicketCheck,
  Wallet,
} from 'lucide-react';

import {
  collectVoucher,
  getMyVouchers,
} from '../../api/customerCouponApi';

import AuthFooter from '../../components/layout/AuthFooter';

const money = (value) =>
  `৳${Number(value || 0).toLocaleString('en-BD', {
    maximumFractionDigits: 2,
  })}`;

function getVoucherStatusClass(status) {
  switch ((status || '').toUpperCase()) {
    case 'ACTIVE':
      return 'border-green-200 bg-green-50 text-green-700';

    case 'USED':
    case 'REDEEMED':
      return 'border-blue-200 bg-blue-50 text-blue-700';

    case 'EXPIRED':
    case 'INACTIVE':
      return 'border-red-200 bg-red-50 text-red-700';

    default:
      return 'border-brand-border bg-brand-surface text-brand-muted';
  }
}

function CustomerVouchersPage() {
  const client = useQueryClient();

  const [code, setCode] = useState('');
  const [message, setMessage] = useState('');

  // Fetch customer vouchers
  const query = useQuery({
    queryKey: ['customer-vouchers'],
    queryFn: () => getMyVouchers(),
  });

  // Collect voucher
  const collect = useMutation({
    mutationFn: collectVoucher,

    onSuccess: () => {
      setCode('');
      setMessage('Voucher collected successfully.');

      client.invalidateQueries({
        queryKey: ['customer-vouchers'],
      });
    },

    onError: (error) => {
      setMessage(
        error.response?.data?.message ||
          'Unable to collect this voucher.'
      );
    },
  });

  const vouchers = query.data || [];

  const handleSubmit = (event) => {
    event.preventDefault();
    setMessage('');

    collect.mutate(code.trim());
  };

  return (
    <div className="flex min-h-screen flex-col bg-brand-surface">

      <main className="flex-1 px-4 py-8 sm:px-6 lg:py-10">

        <div className="mx-auto w-full max-w-5xl">

          {/* Main White Container */}
          <section className="rounded-2xl border border-brand-border bg-white p-4 shadow-sm sm:p-6 lg:p-8">

            {/* Page Header */}
            <div className="flex items-center justify-between gap-3 border-b border-brand-border pb-5 sm:gap-5 sm:pb-6">

              <div className="flex min-w-0 items-center gap-3 sm:gap-5">

                <div className="flex size-12 shrink-0 items-center justify-center rounded-xl bg-brand-orange/10 text-brand-orange sm:size-16">
                  <Gift size={28} className="sm:hidden" />
                  <Gift size={34} className="hidden sm:block" />
                </div>

                <h1 className="text-xl font-bold tracking-tight text-brand-dark sm:text-3xl">
                  My Vouchers
                </h1>

              </div>

              <span className="inline-flex shrink-0 items-center gap-1.5 rounded-full border border-green-200 bg-green-50 px-3 py-2 text-xs font-semibold text-green-700 sm:gap-2 sm:px-5 sm:py-2.5 sm:text-sm">
                <TicketCheck size={17} />
                {vouchers.length} {vouchers.length === 1 ? 'Voucher' : 'Vouchers'}
              </span>

            </div>

            {/* Collect Voucher Section */}
            <div className="mt-5 sm:mt-6">

              <h2 className="mb-3 text-sm font-semibold text-brand-dark sm:text-lg">
                Collect a voucher
              </h2>

              <form
                onSubmit={handleSubmit}
                className="flex flex-col gap-3 rounded-xl border border-brand-border bg-brand-surface/40 p-3 sm:flex-row sm:p-4"
              >

                <div className="flex min-w-0 flex-1 items-center gap-3 rounded-lg border border-brand-border bg-white px-3">

                  <TicketCheck
                    size={19}
                    className="shrink-0 text-brand-orange"
                  />

                  <input
                    id="coupon-code"
                    name="couponCode"
                    autoComplete="off"
                    value={code}
                    onChange={(event) => setCode(event.target.value)}
                    placeholder="Enter coupon code"
                    maxLength={60}
                    className="h-11 min-w-0 flex-1 bg-transparent text-sm text-brand-dark outline-none placeholder:text-brand-muted"
                  />

                </div>

                <button
                  type="submit"
                  disabled={!code.trim() || collect.isPending}
                  className="inline-flex items-center justify-center gap-2 rounded-lg bg-brand-orange px-5 py-3 text-sm font-semibold text-white transition hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-50"
                >
                  {collect.isPending ? (
                    <>
                      <LoaderCircle size={17} className="animate-spin" />
                      Collecting...
                    </>
                  ) : (
                    <>
                      <ArrowDownToLine size={17} />
                      Collect Voucher
                    </>
                  )}
                </button>

              </form>

              {/* Feedback Message */}
              {message && (
                <p
                  role="status"
                  className="mt-3 rounded-lg border border-brand-border bg-brand-surface px-4 py-3 text-sm text-brand-dark"
                >
                  {message}
                </p>
              )}

            </div>

            {/* Voucher Wallet */}
            <div className="mt-7 sm:mt-8">

              {/* Wallet Header */}
              <div className="mb-5 flex items-center justify-between gap-3 border-b border-brand-border pb-4">

                <div className="flex items-center gap-3">

                  <div className="flex size-10 items-center justify-center rounded-lg bg-brand-orange/10 text-brand-orange">
                    <Wallet size={21} />
                  </div>

                  <div>
                    <h2 className="text-base font-semibold text-brand-dark sm:text-lg">
                      Voucher Wallet
                    </h2>

                    <p className="mt-0.5 text-xs text-brand-muted">
                      {vouchers.length} available in your wallet
                    </p>
                  </div>

                </div>

                <button
                  type="button"
                  onClick={() => query.refetch()}
                  disabled={query.isFetching}
                  aria-label="Refresh vouchers"
                  className="inline-flex items-center gap-2 rounded-lg border border-brand-border bg-white px-3 py-2 text-sm font-medium text-brand-muted transition hover:border-brand-orange hover:text-brand-orange disabled:cursor-not-allowed disabled:opacity-50"
                >
                  <RefreshCw
                    size={16}
                    className={query.isFetching ? 'animate-spin' : ''}
                  />
                  <span className="hidden sm:inline">Refresh</span>
                </button>

              </div>

              {/* Loading State */}
              {query.isLoading ? (

                <div className="flex min-h-52 items-center justify-center">
                  <LoaderCircle
                    size={32}
                    className="animate-spin text-brand-orange"
                  />
                </div>

              ) : query.isError ? (

                /* Error State */
                <div className="rounded-xl border border-brand-border bg-brand-surface/40 px-5 py-12 text-center">

                  <Gift
                    size={32}
                    className="mx-auto text-brand-muted"
                  />

                  <h3 className="mt-3 font-semibold text-brand-dark">
                    Unable to load vouchers
                  </h3>

                  <p className="mt-1 text-sm text-brand-muted">
                    Something went wrong. Please try again.
                  </p>

                  <button
                    type="button"
                    onClick={() => query.refetch()}
                    className="mt-4 rounded-lg bg-brand-orange px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-orange-dark"
                  >
                    Try Again
                  </button>

                </div>

              ) : !vouchers.length ? (

                /* Empty State */
                <div className="rounded-xl border border-dashed border-brand-border bg-brand-surface/40 px-5 py-12 text-center">

                  <div className="mx-auto flex size-16 items-center justify-center rounded-full bg-white text-brand-muted">
                    <Gift size={30} />
                  </div>

                  <h3 className="mt-4 text-base font-semibold text-brand-dark">
                    Your voucher wallet is empty
                  </h3>

                  <p className="mx-auto mt-2 max-w-sm text-sm leading-6 text-brand-muted">
                    Collect a coupon code above to add a voucher to your wallet.
                  </p>

                </div>

              ) : (

                /* Voucher List */
                <div className="grid gap-4 md:grid-cols-2">

                  {vouchers.map((voucher) => (

                    <article
                      key={voucher.voucherId}
                      className="rounded-xl border border-brand-border bg-white p-4 transition hover:border-brand-orange/40 sm:p-5"
                    >

                      {/* Voucher Header */}
                      <div className="flex items-start justify-between gap-3">

                        <div className="min-w-0">

                          <p className="text-xs font-bold uppercase tracking-wider text-brand-orange">
                            {voucher.code}
                          </p>

                          <h3 className="mt-1 wrap-break-word text-base font-bold text-brand-dark">
                            {voucher.name}
                          </h3>

                        </div>

                        <span
                          className={`shrink-0 rounded-full border px-2.5 py-1 text-xs font-semibold ${getVoucherStatusClass(voucher.status)}`}
                        >
                          {voucher.status}
                        </span>

                      </div>

                      {/* Discount */}
                      <div className="mt-4">

                        <p className="text-2xl font-bold text-brand-orange">
                          {voucher.discountType === 'PERCENTAGE'
                            ? `${voucher.discountValue}% OFF`
                            : `${money(voucher.discountValue)} OFF`}
                        </p>

                        {voucher.description && (
                          <p className="mt-2 text-sm leading-6 text-brand-muted">
                            {voucher.description}
                          </p>
                        )}

                      </div>

                      {/* Voucher Details */}
                      <div className="mt-4 space-y-2 border-t border-brand-border pt-4 text-xs text-brand-muted sm:text-sm">

                        <div className="flex items-center justify-between gap-3">
                          <span>Minimum order</span>
                          <span className="font-semibold text-brand-dark">
                            {money(voucher.minOrderAmount)}
                          </span>
                        </div>

                        {voucher.maxDiscountAmount && (
                          <div className="flex items-center justify-between gap-3">
                            <span>Maximum discount</span>
                            <span className="font-semibold text-brand-dark">
                              {money(voucher.maxDiscountAmount)}
                            </span>
                          </div>
                        )}

                        <div className="flex items-start justify-between gap-3">
                          <span>Valid until</span>
                          <span className="text-right font-semibold text-brand-dark">
                            {new Date(
                              voucher.couponEndsAt
                            ).toLocaleDateString('en-BD', {
                              day: 'numeric',
                              month: 'short',
                              year: 'numeric',
                            })}
                          </span>
                        </div>

                      </div>

                    </article>

                  ))}

                </div>

              )}

            </div>

          </section>

        </div>

      </main>

      {/* Existing Compact Footer */}
      <AuthFooter />

    </div>
  );
}

export default CustomerVouchersPage;
