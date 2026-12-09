import CustomSelect from '../../components/ui/CustomSelect';

import { useState } from 'react';
import {
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query';
import { Plus, RefreshCw } from 'lucide-react';

import {
  createAdminCoupon,
  getAdminCoupons,
  updateAdminCoupon,
  updateAdminCouponStatus,
} from '../../api/adminCouponApi';

const empty = {
  code: '',
  name: '',
  description: '',
  discountType: 'PERCENTAGE',
  discountValue: '',
  maxDiscountAmount: '',
  minOrderAmount: '0',
  usageLimit: '',
  perCustomerLimit: '1',
  allowProductDiscounts: false,
  collectible: true,
  allowWalletRestoration: false,
  startsAt: '',
  endsAt: '',
  includedProductIds: '',
  excludedProductIds: '',
  includedCategoryIds: '',
  excludedCategoryIds: '',
  includedBrandIds: '',
  excludedBrandIds: '',
};

const ids = (value) =>
  value
    .split(',')
    .map((item) => item.trim())
    .filter(Boolean)
    .map(Number);

const money = (value) =>
  `৳${Number(value || 0).toLocaleString('en-BD')}`;

function AdminCouponsPage() {
  const client = useQueryClient();

  const [form, setForm] = useState(empty);
  const [error, setError] = useState('');
  const [editingId, setEditingId] = useState(null);

  // Fetch coupons
  const query = useQuery({
    queryKey: ['admin-coupons'],
    queryFn: getAdminCoupons,
  });

  // Create or update coupon
  const create = useMutation({
    mutationFn: ({ id, payload }) =>
      id
        ? updateAdminCoupon(id, payload)
        : createAdminCoupon(payload),

    onSuccess: () => {
      setForm(empty);
      setEditingId(null);
      setError('');

      client.invalidateQueries({
        queryKey: ['admin-coupons'],
      });
    },

    onError: (e) => {
      setError(
        e.response?.data?.message ||
          'Could not create coupon. Check all fields and date range.'
      );
    },
  });

  // Update coupon status
  const status = useMutation({
    mutationFn: ({ id, value }) =>
      updateAdminCouponStatus(id, value),

    onSuccess: () => {
      client.invalidateQueries({
        queryKey: ['admin-coupons'],
      });
    },
  });

  // Handle form input changes
  const set = (e) => {
    const { name, value, type, checked } = e.target;

    setForm((current) => ({
      ...current,
      [name]: type === 'checkbox' ? checked : value,
    }));
  };

  // Submit coupon form
  const submit = (e) => {
    e.preventDefault();
    setError('');

    const payload = {
      code: form.code.trim().toUpperCase(),
      name: form.name.trim(),
      description: form.description || null,
      discountType: form.discountType,
      discountValue: Number(form.discountValue),
      maxDiscountAmount: form.maxDiscountAmount
        ? Number(form.maxDiscountAmount)
        : null,
      minOrderAmount: Number(form.minOrderAmount || 0),
      usageLimit: form.usageLimit
        ? Number(form.usageLimit)
        : null,
      perCustomerLimit: form.perCustomerLimit
        ? Number(form.perCustomerLimit)
        : null,
      allowProductDiscounts: form.allowProductDiscounts,
      collectible: form.collectible,
      allowWalletRestoration: form.allowWalletRestoration,
      startsAt: form.startsAt,
      endsAt: form.endsAt,

      rules: {
        includedProductIds: ids(form.includedProductIds),
        excludedProductIds: ids(form.excludedProductIds),
        includedCategoryIds: ids(form.includedCategoryIds),
        excludedCategoryIds: ids(form.excludedCategoryIds),
        includedBrandIds: ids(form.includedBrandIds),
        excludedBrandIds: ids(form.excludedBrandIds),
      },
    };

    if (editingId) {
      const { code, ...updatePayload } = payload;

      create.mutate({
        id: editingId,
        payload: updatePayload,
      });
    } else {
      create.mutate({
        id: null,
        payload,
      });
    }
  };

  // Shared input styling
  const input =
    'mt-1.5 w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm outline-none focus:border-brand-orange';

  // Reusable input field
  const field = (label, name, props = {}) => {
    const fieldId = `admin-coupon-${name}`;

    return (
      <label
        key={name}
        htmlFor={fieldId}
        className="block text-sm font-medium text-brand-dark"
      >
        {label}

        <input
          id={fieldId}
          className={input}
          name={name}
          autoComplete="off"
          value={form[name] ?? ''}
          onChange={set}
          disabled={Boolean(editingId && name === 'code')}
          {...props}
        />
      </label>
    );
  };

  // Reusable checkbox
  const check = (label, name) => {
    const fieldId = `admin-coupon-${name}`;

    return (
      <label
        key={name}
        htmlFor={fieldId}
        className="flex items-center gap-2 text-sm text-brand-dark"
      >
        <input
          id={fieldId}
          type="checkbox"
          name={name}
          autoComplete="off"
          checked={form[name] ?? false}
          onChange={set}
          disabled={Boolean(
            editingId &&
              ['collectible', 'allowWalletRestoration'].includes(name)
          )}
          className="h-4 w-4 accent-brand-orange"
        />

        {label}
      </label>
    );
  };

  // Load coupon data into edit form
  const handleEdit = (coupon) => {
    setEditingId(coupon.id);

    setForm({
      ...empty,
      code: coupon.code,
      name: coupon.name,
      description: coupon.description || '',
      discountType: coupon.discountType,
      discountValue: String(coupon.discountValue),
      maxDiscountAmount: coupon.maxDiscountAmount
        ? String(coupon.maxDiscountAmount)
        : '',
      minOrderAmount: String(coupon.minOrderAmount),
      usageLimit: coupon.usageLimit
        ? String(coupon.usageLimit)
        : '',
      perCustomerLimit: coupon.perCustomerLimit
        ? String(coupon.perCustomerLimit)
        : '',
      allowProductDiscounts: coupon.allowProductDiscounts,
      collectible: coupon.collectible,
      allowWalletRestoration: coupon.allowWalletRestoration,
      startsAt: coupon.startsAt?.slice(0, 16),
      endsAt: coupon.endsAt?.slice(0, 16),

      includedProductIds: (
        coupon.rules?.includedProductIds || []
      ).join(','),

      excludedProductIds: (
        coupon.rules?.excludedProductIds || []
      ).join(','),

      includedCategoryIds: (
        coupon.rules?.includedCategoryIds || []
      ).join(','),

      excludedCategoryIds: (
        coupon.rules?.excludedCategoryIds || []
      ).join(','),

      includedBrandIds: (
        coupon.rules?.includedBrandIds || []
      ).join(','),

      excludedBrandIds: (
        coupon.rules?.excludedBrandIds || []
      ).join(','),
    });

    window.scrollTo({
      top: 0,
      behavior: 'smooth',
    });
  };

  // Cancel editing
  const handleCancelEdit = () => {
    setForm(empty);
    setEditingId(null);
    setError('');
  };

  return (
    <div className="space-y-6">
      {/* Page Header */}
      <div>
        <p className="text-xs font-semibold uppercase tracking-wider text-brand-muted">
          Promotions / Coupons
        </p>

        <h1 className="mt-1 text-2xl font-bold text-brand-dark">
          Coupons & Vouchers
        </h1>

        <p className="mt-1 text-sm text-brand-muted">
          Configure discount rules, collection, usage limits and
          wallet restoration.
        </p>
      </div>

      {/* Coupon Form */}
      <form
        onSubmit={submit}
        className="space-y-5 rounded-2xl border border-brand-border bg-white p-5 shadow-sm sm:p-6"
      >
        <h2 className="flex items-center gap-2 font-semibold text-brand-dark">
          <Plus size={18} className="text-brand-orange" />

          {editingId ? 'Update coupon' : 'Create coupon'}
        </h2>

        {/* Basic Coupon Information */}
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          {field('Coupon code', 'code', {
            required: true,
            maxLength: 60,
            placeholder: 'WELCOME10',
          })}

          {field('Coupon name', 'name', {
            required: true,
            maxLength: 150,
          })}

          <label
            htmlFor="admin-coupon-discount-type"
            className="text-sm font-medium text-brand-dark"
          >
            Discount type

            <CustomSelect
              id="admin-coupon-discount-type"
              name="discountType"
              autoComplete="off"
              value={form.discountType ?? ''}
              onChange={set}
              className={input}
            >
              <option value="PERCENTAGE">Percentage</option>
              <option value="FIXED_AMOUNT">Fixed amount</option>
            </CustomSelect>
          </label>

          {field('Discount value', 'discountValue', {
            required: true,
            type: 'number',
            min: '0.01',
            step: '0.01',
          })}

          {field(
            'Maximum discount (percentage only)',
            'maxDiscountAmount',
            {
              type: 'number',
              min: '0.01',
              step: '0.01',
            }
          )}

          {field('Minimum order amount', 'minOrderAmount', {
            type: 'number',
            min: '0',
            step: '0.01',
          })}

          {field('Total usage limit', 'usageLimit', {
            type: 'number',
            min: '1',
          })}

          {field('Per customer limit', 'perCustomerLimit', {
            type: 'number',
            min: '1',
          })}

          {field('Starts at', 'startsAt', {
            required: true,
            type: 'datetime-local',
          })}

          {field('Ends at', 'endsAt', {
            required: true,
            type: 'datetime-local',
          })}
        </div>

        {/* Description */}
        <label
          htmlFor="admin-coupon-description"
          className="block text-sm font-medium text-brand-dark"
        >
          Description

          <textarea
            id="admin-coupon-description"
            name="description"
            autoComplete="off"
            value={form.description ?? ''}
            onChange={set}
            maxLength={1000}
            rows={2}
            className={input}
          />
        </label>

        {/* Coupon Options */}
        <div className="grid gap-3 rounded-xl bg-brand-surface p-4 sm:grid-cols-2 lg:grid-cols-3">
          {check(
            'Allow use with product discounts',
            'allowProductDiscounts'
          )}

          {check(
            'Customers can collect into wallet',
            'collectible'
          )}

          {check(
            'Restore wallet voucher after eligible full refund',
            'allowWalletRestoration'
          )}
        </div>

        {/* Eligibility Rules */}
        <div>
          <h3 className="mb-3 text-sm font-semibold text-brand-dark">
            Eligibility rules{' '}

            <span className="font-normal text-brand-muted">
              (comma-separated IDs; leave blank for unrestricted)
            </span>
          </h3>

          <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
            {field(
              'Included product IDs',
              'includedProductIds',
              { placeholder: '1, 2, 3' }
            )}

            {field(
              'Excluded product IDs',
              'excludedProductIds'
            )}

            {field(
              'Included category IDs',
              'includedCategoryIds'
            )}

            {field(
              'Excluded category IDs',
              'excludedCategoryIds'
            )}

            {field(
              'Included brand IDs',
              'includedBrandIds'
            )}

            {field(
              'Excluded brand IDs',
              'excludedBrandIds'
            )}
          </div>
        </div>

        {/* Error Message */}
        {error && (
          <p
            role="alert"
            className="rounded-lg bg-red-50 p-3 text-sm text-red-700"
          >
            {error}
          </p>
        )}

        {/* Form Actions */}
        <div className="flex flex-wrap gap-3">
          <button
            type="submit"
            disabled={create.isPending}
            className="rounded-lg bg-brand-orange px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-orange-dark disabled:opacity-60"
          >
            {create.isPending
              ? 'Saving…'
              : editingId
                ? 'Save changes'
                : 'Create coupon'}
          </button>

          {editingId && (
            <button
              type="button"
              onClick={handleCancelEdit}
              className="rounded-lg border border-brand-border px-5 py-2.5 text-sm font-semibold text-brand-dark"
            >
              Cancel edit
            </button>
          )}
        </div>
      </form>

      {/* Coupon Catalogue */}
      <section className="overflow-hidden rounded-2xl border border-brand-border bg-white">
        {/* Catalogue Header */}
        <div className="flex items-center justify-between border-b border-brand-border px-5 py-4">
          <div>
            <h2 className="font-semibold text-brand-dark">
              Coupon catalogue
            </h2>

            <p className="mt-1 text-xs text-brand-muted">
              Reserved and redeemed usage are shown separately.
            </p>
          </div>

          <button
            type="button"
            onClick={() => query.refetch()}
            aria-label="Refresh"
            className="rounded-lg border border-brand-border p-2 text-brand-muted hover:text-brand-orange"
          >
            <RefreshCw size={16} />
          </button>
        </div>

        {/* Loading State */}
        {query.isLoading ? (
          <p className="p-6 text-sm text-brand-muted">
            Loading coupons…
          </p>
        ) : query.isError ? (
          /* Error State */
          <p className="p-6 text-sm text-red-600">
            Unable to load coupons.
          </p>
        ) : !query.data?.length ? (
          /* Empty State */
          <p className="p-8 text-center text-sm text-brand-muted">
            No coupons created.
          </p>
        ) : (
          /* Coupon Table */
          <div className="overflow-x-auto">
            <table className="w-full min-w-212.5 text-left text-sm">
              <thead className="bg-brand-surface text-xs uppercase text-brand-muted">
                <tr>
                  {[
                    'Coupon',
                    'Discount',
                    'Minimum order',
                    'Usage',
                    'Wallet',
                    'Validity',
                    'Status',
                    '',
                  ].map((item, index) => (
                    <th
                      key={item || `actions-${index}`}
                      className="px-4 py-3"
                    >
                      {item}
                    </th>
                  ))}
                </tr>
              </thead>

              <tbody className="divide-y divide-brand-border">
                {query.data.map((coupon) => (
                  <tr key={coupon.id}>
                    <td className="px-4 py-3">
                      <p className="font-bold text-brand-dark">
                        {coupon.code}
                      </p>

                      <p className="text-xs text-brand-muted">
                        {coupon.name}
                      </p>
                    </td>

                    <td className="px-4 py-3">
                      {coupon.discountType === 'PERCENTAGE'
                        ? `${coupon.discountValue}%`
                        : money(coupon.discountValue)}

                      {coupon.maxDiscountAmount
                        ? ` · max ${money(coupon.maxDiscountAmount)}`
                        : ''}
                    </td>

                    <td className="px-4 py-3">
                      {money(coupon.minOrderAmount)}
                    </td>

                    <td className="px-4 py-3 text-xs">
                      Reserved: {coupon.reservedUsageCount}

                      <br />

                      Redeemed: {coupon.redeemedUsageCount}

                      {coupon.usageLimit
                        ? ` / ${coupon.usageLimit}`
                        : ''}
                    </td>

                    <td className="px-4 py-3 text-xs">
                      {coupon.collectible
                        ? 'Collectible'
                        : 'Direct'}

                      {coupon.allowWalletRestoration
                        ? ' · Restorable'
                        : ''}
                    </td>

                    <td className="px-4 py-3 text-xs text-brand-muted">
                      {new Date(
                        coupon.startsAt
                      ).toLocaleDateString()}

                      {' – '}

                      {new Date(
                        coupon.endsAt
                      ).toLocaleDateString()}
                    </td>

                    <td className="px-4 py-3">
                      <span className="rounded-full bg-brand-surface px-2.5 py-1 text-xs">
                        {coupon.status}
                      </span>
                    </td>

                    <td className="px-4 py-3">
                      <div className="flex items-center gap-2">
                        <button
                          type="button"
                          onClick={() => handleEdit(coupon)}
                          className="rounded-lg border border-brand-border px-2 py-1 text-xs font-semibold text-brand-dark"
                        >
                          Edit
                        </button>

                        <CustomSelect
                          size="sm"
                          id={`admin-coupons-status-${coupon.id}`}
                          name={`status-${coupon.id}`}
                          autoComplete="off"
                          aria-label={`Change ${coupon.code} status`}
                          value={coupon.status ?? ''}
                          onChange={(e) =>
                            status.mutate({
                              id: coupon.id,
                              value: e.target.value,
                            })
                          }
                          className="rounded-lg border border-brand-border bg-white px-2 py-1 text-xs"
                        >
                          <option value="ACTIVE">ACTIVE</option>
                          <option value="INACTIVE">INACTIVE</option>
                        </CustomSelect>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}

export default AdminCouponsPage;
