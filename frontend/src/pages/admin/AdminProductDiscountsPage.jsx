import CustomSelect from '../../components/ui/CustomSelect';

import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus, RefreshCw, Ban } from 'lucide-react';
import {
  createProductDiscount,
  disableProductDiscount,
  getAdminProductDiscounts,
  updateProductDiscount,
} from '../../api/adminProductDiscountApi';

const initial = {
  productId: '',
  discountType: 'PERCENTAGE',
  discountValue: '',
  startsAt: '',
  endsAt: '',
};

const money = (value) =>
  `৳${Number(value || 0).toLocaleString('en-BD', {
    maximumFractionDigits: 2,
  })}`;

function AdminProductDiscountsPage() {
  const client = useQueryClient();

  const [form, setForm] = useState(initial);
  const [editingId, setEditingId] = useState(null);
  const [error, setError] = useState('');

  const query = useQuery({
    queryKey: ['admin-product-discounts'],
    queryFn: getAdminProductDiscounts,
  });

  const create = useMutation({
    mutationFn: ({ id, payload }) =>
      id
        ? updateProductDiscount(id, payload)
        : createProductDiscount(payload),

    onSuccess: () => {
      setForm(initial);
      setEditingId(null);
      setError('');

      client.invalidateQueries({
        queryKey: ['admin-product-discounts'],
      });
    },

    onError: (e) =>
      setError(
        e.response?.data?.message || 'Could not create discount.'
      ),
  });

  const disable = useMutation({
    mutationFn: disableProductDiscount,

    onSuccess: () =>
      client.invalidateQueries({
        queryKey: ['admin-product-discounts'],
      }),
  });

  const change = (e) => {
    setForm((current) => ({
      ...current,
      [e.target.name]: e.target.value,
    }));
  };

  const submit = (e) => {
    e.preventDefault();
    setError('');

    const payload = {
      productId: Number(form.productId),
      discountType: form.discountType,
      discountValue: Number(form.discountValue),
      startsAt: form.startsAt,
      endsAt: form.endsAt,
    };

    create.mutate({
      id: editingId,
      payload,
    });
  };

  const handleEdit = (discount) => {
    setEditingId(discount.id);

    setForm({
      productId: String(discount.productId),
      discountType: discount.discountType,
      discountValue: String(discount.discountValue),
      startsAt: discount.startsAt?.slice(0, 16),
      endsAt: discount.endsAt?.slice(0, 16),
    });

    window.scrollTo({
      top: 0,
      behavior: 'smooth',
    });
  };

  const handleCancelEdit = () => {
    setForm(initial);
    setEditingId(null);
    setError('');
  };

  return (
    <div className="space-y-6">
      <div>
        <p className="text-xs font-semibold uppercase tracking-wider text-brand-muted">
          Catalog / Pricing
        </p>

        <h1 className="mt-1 text-2xl font-bold text-brand-dark">
          Product Discounts
        </h1>

        <p className="mt-1 text-sm text-brand-muted">
          Create scheduled product-level discounts and manage existing offers.
        </p>
      </div>

      <form
        onSubmit={submit}
        className="rounded-2xl border border-brand-border bg-white p-5 shadow-sm sm:p-6"
      >
        <h2 className="mb-4 flex items-center gap-2 font-semibold text-brand-dark">
          <Plus size={18} className="text-brand-orange" />
          {editingId ? 'Update discount' : 'Create discount'}
        </h2>

        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-5">
          <label className="text-sm font-medium text-brand-dark">
            Product ID
            <input
              required
              min="1"
              type="number"
              name="productId"
              value={form.productId ?? ''}
              onChange={change}
              className="mt-1.5 w-full rounded-lg border border-brand-border px-3 py-2.5 outline-none focus:border-brand-orange"
            />
          </label>

          <label className="text-sm font-medium text-brand-dark">
            Discount type
            <CustomSelect
              name="discountType"
              value={form.discountType ?? ''}
              onChange={change}
              className="mt-1.5 w-full rounded-lg border border-brand-border bg-white px-3 py-2.5"
            >
              <option value="PERCENTAGE">Percentage</option>
              <option value="FIXED_AMOUNT">Fixed amount</option>
            </CustomSelect>
          </label>

          <label className="text-sm font-medium text-brand-dark">
            Value
            <input
              required
              min="0.01"
              step="0.01"
              type="number"
              name="discountValue"
              value={form.discountValue ?? ''}
              onChange={change}
              className="mt-1.5 w-full rounded-lg border border-brand-border px-3 py-2.5"
            />
          </label>

          <label className="text-sm font-medium text-brand-dark">
            Starts at
            <input
              required
              type="datetime-local"
              name="startsAt"
              value={form.startsAt ?? ''}
              onChange={change}
              className="mt-1.5 w-full rounded-lg border border-brand-border px-3 py-2.5"
            />
          </label>

          <label className="text-sm font-medium text-brand-dark">
            Ends at
            <input
              required
              type="datetime-local"
              name="endsAt"
              value={form.endsAt ?? ''}
              onChange={change}
              className="mt-1.5 w-full rounded-lg border border-brand-border px-3 py-2.5"
            />
          </label>
        </div>

        {error && (
          <p className="mt-3 text-sm text-red-600">
            {error}
          </p>
        )}

        <button
          disabled={create.isPending}
          className="mt-5 rounded-lg bg-brand-orange px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-orange-dark disabled:opacity-60"
        >
          {create.isPending
            ? 'Saving…'
            : editingId
              ? 'Save changes'
              : 'Create discount'}
        </button>

        {editingId && (
          <button
            type="button"
            onClick={handleCancelEdit}
            className="ml-3 rounded-lg border border-brand-border px-5 py-2.5 text-sm font-semibold text-brand-dark"
          >
            Cancel edit
          </button>
        )}
      </form>

      <section className="overflow-hidden rounded-2xl border border-brand-border bg-white">
        <div className="flex items-center justify-between border-b border-brand-border px-5 py-4">
          <div>
            <h2 className="font-semibold text-brand-dark">
              Discount history
            </h2>

            <p className="mt-1 text-xs text-brand-muted">
              Current and scheduled product discounts
            </p>
          </div>

          <button
            onClick={() => query.refetch()}
            className="rounded-lg border border-brand-border p-2 text-brand-muted hover:text-brand-orange"
            aria-label="Refresh"
          >
            <RefreshCw size={16} />
          </button>
        </div>

        {query.isLoading ? (
          <p className="p-6 text-sm text-brand-muted">
            Loading discounts…
          </p>
        ) : query.isError ? (
          <p className="p-6 text-sm text-red-600">
            Unable to load discounts.
          </p>
        ) : !query.data?.length ? (
          <p className="p-8 text-center text-sm text-brand-muted">
            No product discounts found.
          </p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-190 text-left text-sm">
              <thead className="bg-brand-surface text-xs uppercase text-brand-muted">
                <tr>
                  {[
                    'Product',
                    'Discount',
                    'Original price',
                    'Discounted price',
                    'Period',
                    'Status',
                    '',
                  ].map((item) => (
                    <th
                      key={item}
                      className="px-4 py-3 font-semibold"
                    >
                      {item}
                    </th>
                  ))}
                </tr>
              </thead>

              <tbody className="divide-y divide-brand-border">
                {query.data.map((discount) => (
                  <tr key={discount.id}>
                    <td className="px-4 py-3">
                      <p className="font-semibold text-brand-dark">
                        {discount.productName}
                      </p>

                      <p className="text-xs text-brand-muted">
                        ID {discount.productId} · {discount.productSku}
                      </p>
                    </td>

                    <td className="px-4 py-3">
                      {discount.discountType === 'PERCENTAGE'
                        ? `${discount.discountValue}%`
                        : money(discount.discountValue)}
                    </td>

                    <td className="px-4 py-3">
                      {money(discount.originalPrice)}
                    </td>

                    <td className="px-4 py-3 font-semibold text-brand-orange">
                      {money(discount.discountedPrice)}
                    </td>

                    <td className="px-4 py-3 text-xs text-brand-muted">
                      {new Date(discount.startsAt).toLocaleString()}
                      <br />
                      {new Date(discount.endsAt).toLocaleString()}
                    </td>

                    <td className="px-4 py-3">
                      <span className="rounded-full bg-brand-surface px-2.5 py-1 text-xs">
                        {discount.currentlyActive
                          ? 'Active now'
                          : discount.status}
                      </span>
                    </td>

                    <td className="px-4 py-3">
                      <div className="flex items-center gap-2">
                        <button
                          type="button"
                          onClick={() => handleEdit(discount)}
                          className="rounded-lg border border-brand-border px-2 py-1 text-xs font-semibold text-brand-dark"
                        >
                          Edit
                        </button>

                        {discount.status === 'ENABLED' && (
                          <button
                            title="Disable discount"
                            onClick={() => disable.mutate(discount.id)}
                            disabled={disable.isPending}
                            className="rounded-lg p-2 text-red-600 hover:bg-red-50"
                          >
                            <Ban size={16} />
                          </button>
                        )}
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

export default AdminProductDiscountsPage;
