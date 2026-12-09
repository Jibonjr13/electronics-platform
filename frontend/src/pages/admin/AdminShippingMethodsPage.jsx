import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  AlertCircle,
  LoaderCircle,
  Plus,
  RefreshCw,
  Truck,
  X,
} from 'lucide-react';

import {
  createShippingMethod,
  getAdminShippingMethods,
  updateShippingMethod,
} from '../../api/shippingApi';

const emptyForm = {
  name: '',
  description: '',
  deliveryCharge: '',
  estimatedMinDays: '1',
  estimatedMaxDays: '3',
  active: true,
  defaultMethod: false,
};

function getErrorMessage(error) {
  return getApiErrorMessage(error, 'We could not complete that action. Please try again.');
}

function formatCurrency(value) {
  return new Intl.NumberFormat('en-BD', {
    style: 'currency',
    currency: 'BDT',
    maximumFractionDigits: 2,
  }).format(Number(value || 0));
}

function AdminShippingMethodsPage() {
  const queryClient = useQueryClient();

  const [form, setForm] = useState(emptyForm);
  const [editingMethod, setEditingMethod] = useState(null);
  const [formOpen, setFormOpen] = useState(false);
  const [actionError, setActionError] = useState('');

  const methodsQuery = useQuery({
    queryKey: ['admin-shipping-methods'],
    queryFn: getAdminShippingMethods,
  });

  const saveMutation = useMutation({
    mutationFn: (payload) => {
      if (editingMethod) {
        return updateShippingMethod(editingMethod.id, payload);
      }

      return createShippingMethod(payload);
    },
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({
          queryKey: ['admin-shipping-methods'],
        }),
        queryClient.invalidateQueries({
          queryKey: ['shipping-methods'],
        }),
      ]);

      setForm(emptyForm);
      setEditingMethod(null);
      setFormOpen(false);
      setActionError('');
    },
    onError: (error) => {
      setActionError(getErrorMessage(error));
    },
  });

  const openCreateForm = () => {
    setForm(emptyForm);
    setEditingMethod(null);
    setActionError('');
    setFormOpen(true);
  };

  const openEditForm = (method) => {
    setEditingMethod(method);
    setForm({
      name: method.name || '',
      description: method.description || '',
      deliveryCharge: String(method.deliveryCharge ?? ''),
      estimatedMinDays: String(method.estimatedMinDays ?? 1),
      estimatedMaxDays: String(method.estimatedMaxDays ?? 3),
      active: Boolean(method.active),
      defaultMethod: Boolean(method.defaultMethod),
    });
    setActionError('');
    setFormOpen(true);
  };

  const handleChange = (event) => {
    const { name, value, type, checked } = event.target;

    setForm((previous) => ({
      ...previous,
      [name]: type === 'checkbox' ? checked : value,
    }));
  };

  const handleSubmit = (event) => {
    event.preventDefault();
    setActionError('');

    const payload = {
      name: form.name.trim(),
      description: form.description.trim() || null,
      deliveryCharge: Number(form.deliveryCharge),
      estimatedMinDays: Number(form.estimatedMinDays),
      estimatedMaxDays: Number(form.estimatedMaxDays),
      active: form.active,
      defaultMethod: form.defaultMethod,
    };

    if (
      !payload.name ||
      !Number.isFinite(payload.deliveryCharge) ||
      payload.deliveryCharge < 0 ||
      !Number.isInteger(payload.estimatedMinDays) ||
      !Number.isInteger(payload.estimatedMaxDays) ||
      payload.estimatedMinDays < 1 ||
      payload.estimatedMaxDays < payload.estimatedMinDays
    ) {
      setActionError(
        'Please enter valid shipping details. Maximum delivery days must be greater than or equal to minimum days.',
      );
      return;
    }

    if (payload.defaultMethod && !payload.active) {
      setActionError('An inactive shipping method cannot be the default method.');
      return;
    }

    saveMutation.mutate(payload);
  };

  const methods = Array.isArray(methodsQuery.data)
    ? methodsQuery.data
    : [];

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <p className="text-sm font-medium text-brand-orange">
            Store configuration
          </p>

          <h1 className="mt-1 text-2xl font-bold tracking-tight text-brand-dark sm:text-3xl">
            Shipping Methods
          </h1>

          <p className="mt-2 text-sm text-brand-muted">
            Configure delivery charges, estimated delivery time and default shipping method.
          </p>
        </div>

        <button
          type="button"
          onClick={openCreateForm}
          className="inline-flex items-center justify-center gap-2 rounded-lg bg-brand-orange px-4 py-3 text-sm font-semibold text-white transition hover:bg-brand-orange-dark"
        >
          <Plus size={17} />
          Add shipping method
        </button>
      </div>

      {formOpen && (
        <section className="rounded-xl border border-brand-border bg-white p-5 sm:p-6">
          <div className="flex items-center justify-between gap-3">
            <h2 className="text-lg font-bold text-brand-dark">
              {editingMethod ? 'Edit shipping method' : 'Create shipping method'}
            </h2>

            <button
              type="button"
              onClick={() => {
                setFormOpen(false);
                setActionError('');
              }}
              aria-label="Close form"
              className="rounded-lg p-2 text-brand-muted transition hover:bg-brand-surface"
            >
              <X size={19} />
            </button>
          </div>

          <form onSubmit={handleSubmit} className="mt-5 space-y-5">
            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label
                  htmlFor="shipping-name"
                  className="mb-2 block text-sm font-medium text-brand-dark"
                >
                  Method name
                </label>

                <input
                  id="shipping-name"
                  name="name"
                  value={form.name ?? ''}
                  onChange={handleChange}
                  required
                  maxLength={100}
                  placeholder="e.g. Standard Delivery"
                  className="w-full rounded-lg border border-brand-border px-3 py-2.5 text-sm outline-none focus:border-brand-orange"
                />
              </div>

              <div>
                <label
                  htmlFor="shipping-charge"
                  className="mb-2 block text-sm font-medium text-brand-dark"
                >
                  Delivery charge (BDT)
                </label>

                <input
                  id="shipping-charge"
                  name="deliveryCharge"
                  type="number"
                  min="0"
                  step="0.01"
                  value={form.deliveryCharge ?? ''}
                  onChange={handleChange}
                  required
                  className="w-full rounded-lg border border-brand-border px-3 py-2.5 text-sm outline-none focus:border-brand-orange"
                />
              </div>

              <div>
                <label
                  htmlFor="shipping-min-days"
                  className="mb-2 block text-sm font-medium text-brand-dark"
                >
                  Minimum delivery days
                </label>

                <input
                  id="shipping-min-days"
                  name="estimatedMinDays"
                  type="number"
                  min="1"
                  step="1"
                  value={form.estimatedMinDays ?? ''}
                  onChange={handleChange}
                  required
                  className="w-full rounded-lg border border-brand-border px-3 py-2.5 text-sm outline-none focus:border-brand-orange"
                />
              </div>

              <div>
                <label
                  htmlFor="shipping-max-days"
                  className="mb-2 block text-sm font-medium text-brand-dark"
                >
                  Maximum delivery days
                </label>

                <input
                  id="shipping-max-days"
                  name="estimatedMaxDays"
                  type="number"
                  min="1"
                  step="1"
                  value={form.estimatedMaxDays ?? ''}
                  onChange={handleChange}
                  required
                  className="w-full rounded-lg border border-brand-border px-3 py-2.5 text-sm outline-none focus:border-brand-orange"
                />
              </div>
            </div>

            <div>
              <label
                htmlFor="shipping-description"
                className="mb-2 block text-sm font-medium text-brand-dark"
              >
                Description
              </label>

              <textarea
                id="shipping-description"
                name="description"
                value={form.description ?? ''}
                onChange={handleChange}
                maxLength={500}
                rows={3}
                placeholder="Optional delivery information..."
                className="w-full rounded-lg border border-brand-border px-3 py-2.5 text-sm outline-none focus:border-brand-orange"
              />
            </div>

            <div className="flex flex-wrap gap-6">
              <label className="flex items-center gap-2 text-sm text-brand-dark">
                <input
                  type="checkbox"
                  name="active"
                  checked={form.active ?? false}
                  onChange={handleChange}
                  className="size-4 accent-brand-orange"
                />
                Active
              </label>

              <label className="flex items-center gap-2 text-sm text-brand-dark">
                <input
                  type="checkbox"
                  name="defaultMethod"
                  checked={form.defaultMethod ?? false}
                  onChange={handleChange}
                  className="size-4 accent-brand-orange"
                />
                Default shipping method
              </label>
            </div>

            {actionError && (
              <div className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
                {actionError}
              </div>
            )}

            <div className="flex flex-wrap justify-end gap-2">
              <button
                type="button"
                disabled={saveMutation.isPending}
                onClick={() => {
                  setFormOpen(false);
                  setActionError('');
                }}
                className="rounded-lg border border-brand-border px-4 py-2.5 text-sm font-semibold text-brand-dark hover:bg-brand-surface disabled:opacity-50"
              >
                Cancel
              </button>

              <button
                type="submit"
                disabled={saveMutation.isPending}
                className="inline-flex items-center gap-2 rounded-lg bg-brand-orange px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-orange-dark disabled:opacity-60"
              >
                {saveMutation.isPending && (
                  <LoaderCircle size={16} className="animate-spin" />
                )}
                {saveMutation.isPending
                  ? 'Saving...'
                  : editingMethod
                    ? 'Save changes'
                    : 'Create method'}
              </button>
            </div>
          </form>
        </section>
      )}

      {methodsQuery.isLoading ? (
        <div className="flex min-h-48 items-center justify-center rounded-xl border border-brand-border bg-white">
          <LoaderCircle size={28} className="animate-spin text-brand-orange" />
        </div>
      ) : methodsQuery.isError ? (
        <section className="rounded-xl border border-brand-border bg-white p-10 text-center">
          <AlertCircle size={27} className="mx-auto text-red-500" />
          <p className="mt-3 font-semibold text-brand-dark">
            Unable to load shipping methods
          </p>
          <p className="mt-1 text-sm text-brand-muted">
            {getErrorMessage(methodsQuery.error)}
          </p>
          <button
            type="button"
            onClick={() => methodsQuery.refetch()}
            className="mt-4 inline-flex items-center gap-2 text-sm font-semibold text-brand-orange"
          >
            <RefreshCw size={15} />
            Try again
          </button>
        </section>
      ) : methods.length === 0 ? (
        <section className="rounded-xl border border-brand-border bg-white px-5 py-14 text-center">
          <Truck size={30} className="mx-auto text-brand-muted" />
          <h2 className="mt-4 font-semibold text-brand-dark">
            No shipping methods configured
          </h2>
          <p className="mt-1 text-sm text-brand-muted">
            Create a shipping method to make delivery options available to customers.
          </p>
        </section>
      ) : (
        <div className="grid gap-4 xl:grid-cols-2">
          {methods.map((method) => (
            <article
              key={method.id}
              className="rounded-xl border border-brand-border bg-white p-5 sm:p-6"
            >
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div className="flex items-start gap-3">
                  <div className="flex size-11 shrink-0 items-center justify-center rounded-lg bg-orange-50 text-brand-orange">
                    <Truck size={21} />
                  </div>

                  <div>
                    <h2 className="font-bold text-brand-dark">
                      {method.name}
                    </h2>

                    <p className="mt-1 text-lg font-bold text-brand-orange">
                      {formatCurrency(method.deliveryCharge)}
                    </p>
                  </div>
                </div>

                <div className="flex flex-wrap gap-2">
                  <span
                    className={`rounded-full px-2.5 py-1 text-xs font-semibold ${
                      method.active
                        ? 'bg-emerald-50 text-emerald-700'
                        : 'bg-gray-100 text-gray-600'
                    }`}
                  >
                    {method.active ? 'Active' : 'Inactive'}
                  </span>

                  {method.defaultMethod && (
                    <span className="rounded-full bg-orange-50 px-2.5 py-1 text-xs font-semibold text-brand-orange">
                      Default
                    </span>
                  )}
                </div>
              </div>

              {method.description && (
                <p className="mt-4 text-sm leading-6 text-brand-muted">
                  {method.description}
                </p>
              )}

              <div className="mt-4 flex items-center justify-between border-t border-brand-border pt-4">
                <div>
                  <p className="text-xs text-brand-muted">
                    Estimated delivery
                  </p>
                  <p className="mt-1 text-sm font-semibold text-brand-dark">
                    {method.estimatedMinDays}–{method.estimatedMaxDays} days
                  </p>
                </div>

                <button
                  type="button"
                  onClick={() => openEditForm(method)}
                  className="rounded-lg border border-brand-border px-4 py-2 text-sm font-semibold text-brand-dark transition hover:border-brand-orange hover:text-brand-orange"
                >
                  Edit method
                </button>
              </div>
            </article>
          ))}
        </div>
      )}
    </div>
  );
}

export default AdminShippingMethodsPage;
