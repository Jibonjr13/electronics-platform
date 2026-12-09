
import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus, RefreshCw } from 'lucide-react';
import {
  createEmiOffer,
  getAdminEmiOffers,
  updateEmiOffer,
  updateEmiOfferStatus,
} from '../../api/emiOfferApi';

const blank = {
  issuerCode: '',
  issuerName: '',
  offerName: '',
  minimumAmount: '',
  interestRate: '0',
  startsAt: '',
  endsAt: '',
  installmentOptions: '3,6,9,12',
  issuerAliases: '',
  eligibleProductIds: '',
  excludedProductIds: '',
  eligibleCategoryIds: '',
  excludedCategoryIds: '',
};

const list = (value, numeric = false) =>
  value
    .split(',')
    .map((item) => item.trim())
    .filter(Boolean)
    .map((item) => (numeric ? Number(item) : item));

function AdminEmiOffersPage() {
  const client = useQueryClient();

  const [form, setForm] = useState(blank);
  const [error, setError] = useState('');
  const [editingId, setEditingId] = useState(null);

  const query = useQuery({
    queryKey: ['admin-emi-offers'],
    queryFn: getAdminEmiOffers,
  });

  const create = useMutation({
    mutationFn: ({ id, payload }) =>
      id ? updateEmiOffer(id, payload) : createEmiOffer(payload),

    onSuccess: () => {
      setForm(blank);
      setEditingId(null);
      setError('');

      client.invalidateQueries({
        queryKey: ['admin-emi-offers'],
      });
    },

    onError: (e) =>
      setError(
        e.response?.data?.message ||
          'Could not create EMI offer. Verify issuer aliases, tenures and dates.'
      ),
  });

  const status = useMutation({
    mutationFn: ({ id, value }) => updateEmiOfferStatus(id, value),

    onSuccess: () =>
      client.invalidateQueries({
        queryKey: ['admin-emi-offers'],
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
      issuerCode: form.issuerCode.toUpperCase().trim(),
      issuerName: form.issuerName.trim(),
      offerName: form.offerName.trim(),
      minimumAmount: Number(form.minimumAmount),
      interestRate: Number(form.interestRate),
      startsAt: form.startsAt,
      endsAt: form.endsAt,
      installmentOptions: list(form.installmentOptions, true),
      issuerAliases: list(form.issuerAliases),
      eligibleProductIds: list(form.eligibleProductIds, true),
      excludedProductIds: list(form.excludedProductIds, true),
      eligibleCategoryIds: list(form.eligibleCategoryIds, true),
      excludedCategoryIds: list(form.excludedCategoryIds, true),
    };

    create.mutate({
      id: editingId,
      payload,
    });
  };

  const field = (label, name, props = {}) => (
    <label
      key={name}
      className="block text-sm font-medium text-brand-dark"
    >
      {label}

      <input
        required={
          ![
            'interestRate',
            'eligibleProductIds',
            'excludedProductIds',
            'eligibleCategoryIds',
            'excludedCategoryIds',
          ].includes(name)
        }
        name={name}
        value={form[name] ?? ''}
        onChange={change}
        {...props}
        className="mt-1.5 w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm outline-none focus:border-brand-orange"
      />
    </label>
  );

  const handleEdit = (offer) => {
    setEditingId(offer.id);

    setForm({
      ...blank,
      issuerCode: offer.issuerCode,
      issuerName: offer.issuerName,
      offerName: offer.offerName,
      minimumAmount: String(offer.minimumAmount),
      interestRate: String(offer.interestRate),
      startsAt: offer.startsAt?.slice(0, 16),
      endsAt: offer.endsAt?.slice(0, 16),
      installmentOptions: (offer.installmentOptions || []).join(','),
      issuerAliases: (offer.issuerAliases || []).join(','),
      eligibleProductIds: (offer.eligibleProductIds || []).join(','),
      excludedProductIds: (offer.excludedProductIds || []).join(','),
      eligibleCategoryIds: (offer.eligibleCategoryIds || []).join(','),
      excludedCategoryIds: (offer.excludedCategoryIds || []).join(','),
    });

    window.scrollTo({
      top: 0,
      behavior: 'smooth',
    });
  };

  const handleCancelEdit = () => {
    setForm(blank);
    setEditingId(null);
    setError('');
  };

  return (
    <div className="space-y-6">
      <div>
        <p className="text-xs font-semibold uppercase tracking-wider text-brand-muted">
          Payments / EMI
        </p>

        <h1 className="mt-1 text-2xl font-bold text-brand-dark">
          Issuer EMI Offers
        </h1>

        <p className="mt-1 text-sm text-brand-muted">
          Configure bank-specific EMI programs, tenures, aliases and product
          eligibility.
        </p>
      </div>

      <form
        onSubmit={submit}
        className="space-y-5 rounded-2xl border border-brand-border bg-white p-5 shadow-sm sm:p-6"
      >
        <h2 className="flex items-center gap-2 font-semibold text-brand-dark">
          <Plus size={18} className="text-brand-orange" />
          {editingId ? 'Update issuer offer' : 'Create issuer offer'}
        </h2>

        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          {field('Issuer code', 'issuerCode', {
            placeholder: 'CITY_BANK',
            maxLength: 40,
          })}

          {field('Issuer name', 'issuerName', {
            maxLength: 120,
          })}

          {field('Offer name', 'offerName', {
            maxLength: 160,
          })}

          {field('Minimum amount (BDT)', 'minimumAmount', {
            type: 'number',
            min: '0.01',
            step: '0.01',
          })}

          {field('Interest rate (%)', 'interestRate', {
            type: 'number',
            min: '0',
            max: '100',
            step: '0.01',
          })}

          {field('Starts at', 'startsAt', {
            type: 'datetime-local',
          })}

          {field('Ends at', 'endsAt', {
            type: 'datetime-local',
          })}

          {field('Installment tenures', 'installmentOptions', {
            placeholder: '3, 6, 9, 12',
          })}

          {field('Issuer aliases', 'issuerAliases', {
            placeholder: 'CITY BANK, CITYBANK',
          })}
        </div>

        <div className="grid gap-4 sm:grid-cols-2">
          <label className="text-sm font-medium text-brand-dark">
            Eligible product IDs
            <input
              name="eligibleProductIds"
              value={form.eligibleProductIds ?? ''}
              onChange={change}
              placeholder="Leave blank for all"
              className="mt-1.5 w-full rounded-lg border border-brand-border px-3 py-2.5 text-sm"
            />
          </label>

          <label className="text-sm font-medium text-brand-dark">
            Excluded product IDs
            <input
              name="excludedProductIds"
              value={form.excludedProductIds ?? ''}
              onChange={change}
              className="mt-1.5 w-full rounded-lg border border-brand-border px-3 py-2.5 text-sm"
            />
          </label>

          <label className="text-sm font-medium text-brand-dark">
            Eligible category IDs
            <input
              name="eligibleCategoryIds"
              value={form.eligibleCategoryIds ?? ''}
              onChange={change}
              className="mt-1.5 w-full rounded-lg border border-brand-border px-3 py-2.5 text-sm"
            />
          </label>

          <label className="text-sm font-medium text-brand-dark">
            Excluded category IDs
            <input
              name="excludedCategoryIds"
              value={form.excludedCategoryIds ?? ''}
              onChange={change}
              className="mt-1.5 w-full rounded-lg border border-brand-border px-3 py-2.5 text-sm"
            />
          </label>
        </div>

        <p className="text-xs text-brand-muted">
          Enter comma-separated IDs and issuer aliases. The backend validates
          offer dates and eligibility at payment time.
        </p>

        {error && (
          <p className="rounded-lg bg-red-50 p-3 text-sm text-red-700">
            {error}
          </p>
        )}

        <button
          disabled={create.isPending}
          className="rounded-lg bg-brand-orange px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-orange-dark disabled:opacity-60"
        >
          {create.isPending
            ? 'Saving…'
            : editingId
              ? 'Save changes'
              : 'Create EMI offer'}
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
              Issuer programs
            </h2>

            <p className="mt-1 text-xs text-brand-muted">
              Configured banks and installment options
            </p>
          </div>

          <button
            onClick={() => query.refetch()}
            aria-label="Refresh"
            className="rounded-lg border border-brand-border p-2 text-brand-muted"
          >
            <RefreshCw size={16} />
          </button>
        </div>

        {query.isLoading ? (
          <p className="p-6 text-sm text-brand-muted">
            Loading offers…
          </p>
        ) : query.isError ? (
          <p className="p-6 text-sm text-red-600">
            Unable to load EMI offers.
          </p>
        ) : !query.data?.length ? (
          <p className="p-8 text-center text-sm text-brand-muted">
            No issuer offers configured.
          </p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-190 text-left text-sm">
              <thead className="bg-brand-surface text-xs uppercase text-brand-muted">
                <tr>
                  {[
                    'Issuer',
                    'Offer',
                    'Minimum',
                    'Interest',
                    'Tenures',
                    'Aliases',
                    'Status',
                    '',
                  ].map((item) => (
                    <th key={item} className="px-4 py-3">
                      {item}
                    </th>
                  ))}
                </tr>
              </thead>

              <tbody className="divide-y divide-brand-border">
                {query.data.map((offer) => (
                  <tr key={offer.id}>
                    <td className="px-4 py-3 font-semibold text-brand-dark">
                      {offer.issuerName}
                      <p className="text-xs font-normal text-brand-muted">
                        {offer.issuerCode}
                      </p>
                    </td>

                    <td className="px-4 py-3">
                      {offer.offerName}
                    </td>

                    <td className="px-4 py-3">
                      ৳
                      {Number(offer.minimumAmount).toLocaleString('en-BD')}
                    </td>

                    <td className="px-4 py-3">
                      {offer.interestRate}%
                    </td>

                    <td className="px-4 py-3">
                      {offer.installmentOptions?.join(' / ')} months
                    </td>

                    <td className="max-w-48 px-4 py-3 text-xs text-brand-muted">
                      {offer.issuerAliases?.join(', ')}
                    </td>

                    <td className="px-4 py-3">
                      <span className="rounded-full bg-brand-surface px-2.5 py-1 text-xs">
                        {offer.status}
                      </span>
                    </td>

                    <td className="px-4 py-3">
                      <div className="flex items-center gap-2">
                        <button
                          type="button"
                          onClick={() => handleEdit(offer)}
                          className="rounded-lg border border-brand-border px-2 py-1 text-xs font-semibold text-brand-dark"
                        >
                          Edit
                        </button>

                        <select id="adminemiofferspage-status-1" name="adminemiofferspage_status_1"
                          aria-label={`Change ${offer.issuerName} status`}
                          value={offer.status ?? ''}
                          onChange={(e) =>
                            status.mutate({
                              id: offer.id,
                              value: e.target.value,
                            })
                          }
                          className="rounded-lg border border-brand-border bg-white px-2 py-1 text-xs"
                        >
                          <option value="ACTIVE">ACTIVE</option>
                          <option value="INACTIVE">INACTIVE</option>
                        </select>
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

export default AdminEmiOffersPage;
