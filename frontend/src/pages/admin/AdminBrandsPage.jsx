import { useFeedback } from '../../components/feedback/FeedbackProvider';
import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Plus,
  Search,
  Pencil,
  Trash2,
  X,
  RefreshCw,
  Tags,
} from 'lucide-react';

import {
  getAdminBrands,
  createBrand,
  updateBrand,
  deleteBrand,
} from '../../api/adminBrandApi';

const EMPTY_ARRAY = Object.freeze([]);

const initialForm = {
  name: '',
  slug: '',
  description: '',
  logoUrl: '',
  isActive: true,
};

function getErrorMessage(error) {
  return getApiErrorMessage(error, 'We could not complete that action. Please try again.');
}

function BrandFormModal({ brand, onClose, onSubmit, isSaving }) {
  const [form, setForm] = useState(() => (
    brand
      ? {
          name: brand.name ?? '',
          slug: brand.slug ?? '',
          description: brand.description ?? '',
          logoUrl: brand.logoUrl ?? '',
          isActive: Boolean(brand.isActive),
        }
      : initialForm
  ));

  const [error, setError] = useState('');
  const editing = Boolean(brand);

  const updateField = (event) => {
    const { name, value, checked, type } = event.target;

    setForm((current) => ({
      ...current,
      [name]: type === 'checkbox' ? checked : value,
    }));

    setError('');
  };

  const handleSubmit = (event) => {
    event.preventDefault();

    const name = form.name.trim();
    const slug = form.slug.trim();

    if (!name || !slug) {
      setError('Brand name and slug are required.');
      return;
    }

    if (name.length > 100 || slug.length > 120) {
      setError('Name or slug exceeds the allowed length.');
      return;
    }

    const payload = {
      name,
      slug,
      description: form.description.trim(),
      logoUrl: form.logoUrl.trim() || null,
    };

    if (editing) {
      payload.isActive = form.isActive;
    }

    onSubmit(payload);
  };

  const inputClass =
    'w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none focus:border-brand-orange';

  const labelClass =
    'mb-1.5 block text-sm font-semibold text-brand-dark';


  return (
    <div className="fixed inset-0 z-70 flex items-center justify-center overflow-y-auto bg-black/50 p-3 sm:p-5">
      <section
        role="dialog"
        aria-modal="true"
        aria-labelledby="brand-modal-title"
        className="my-auto flex max-h-[90dvh] w-full max-w-xl flex-col overflow-hidden rounded-xl bg-white shadow-xl"
      >
        <header className="flex shrink-0 items-center justify-between border-b border-brand-border px-5 py-4">
          <div>
            <h2 id="brand-modal-title" className="text-lg font-bold text-brand-dark">
              {editing ? 'Edit brand' : 'Add brand'}
            </h2>
            <p className="mt-1 text-xs text-brand-muted">
              Manage brand information.
            </p>
          </div>

          <button
            type="button"
            onClick={onClose}
            disabled={isSaving}
            aria-label="Close"
            className="rounded-lg p-2 text-brand-muted hover:bg-brand-surface disabled:opacity-50"
          >
            <X size={20} />
          </button>
        </header>

        <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
          <div className="min-h-0 flex-1 overflow-y-auto overscroll-contain p-5">
            <div className="grid gap-4">
              <div>
                <label htmlFor="brand-name" className={labelClass}>
                  Brand name *
                </label>
                <input
                  id="brand-name"
                  name="name"
                  value={form.name ?? ''}
                  onChange={updateField}
                  maxLength={100}
                  required
                  className={inputClass}
                  placeholder="e.g. ASUS"
                />
              </div>

              <div>
                <label htmlFor="brand-slug" className={labelClass}>
                  Slug *
                </label>
                <input
                  id="brand-slug"
                  name="slug"
                  value={form.slug ?? ''}
                  onChange={updateField}
                  maxLength={120}
                  required
                  className={inputClass}
                  placeholder="e.g. asus"
                />
              </div>

              <div>
                <label htmlFor="brand-logo" className={labelClass}>
                  Logo URL
                </label>
                <input
                  id="brand-logo"
                  name="logoUrl"
                  type="url"
                  value={form.logoUrl ?? ''}
                  onChange={updateField}
                  maxLength={500}
                  className={inputClass}
                  placeholder="https://example.com/logo.png"
                />
              </div>

              {form.logoUrl && (
                <div className="flex items-center gap-3 rounded-lg border border-brand-border p-3">
                  <img width={240} height={160}
                    src={form.logoUrl}
                    alt="Brand logo preview"
                    className="size-14 rounded-md object-contain"
                    onError={(event) => {
                      event.currentTarget.style.visibility = 'hidden';
                    }}
                  />
                  <span className="text-xs text-brand-muted">
                    Logo preview
                  </span>
                </div>
              )}

              <div>
                <label htmlFor="brand-description" className={labelClass}>
                  Description
                </label>
                <textarea
                  id="brand-description"
                  name="description"
                  rows={3}
                  value={form.description ?? ''}
                  onChange={updateField}
                  maxLength={500}
                  className={inputClass}
                  placeholder="Short brand description"
                />
              </div>

              {editing && (
                <label className="flex items-center gap-3 rounded-lg border border-brand-border p-3">
                  <input
                    type="checkbox"
                    name="isActive"
                    checked={form.isActive ?? false}
                    onChange={updateField}
                    className="size-4 accent-brand-orange"
                  />
                  <span className="text-sm font-semibold text-brand-dark">
                    Active brand
                  </span>
                </label>
              )}

              {error && (
                <p role="alert" className="rounded-lg bg-red-50 p-3 text-sm text-red-700">
                  {error}
                </p>
              )}
            </div>
          </div>

          <footer className="flex shrink-0 flex-col-reverse gap-3 border-t border-brand-border bg-brand-surface/50 px-5 py-4 sm:flex-row sm:justify-end">
            <button
              type="button"
              onClick={onClose}
              disabled={isSaving}
              className="rounded-lg border border-brand-border bg-white px-5 py-2.5 text-sm font-semibold text-brand-dark disabled:opacity-50"
            >
              Cancel
            </button>

            <button
              type="submit"
              disabled={isSaving}
              className="rounded-lg bg-brand-orange px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-orange-dark disabled:opacity-60"
            >
              {isSaving ? 'Saving...' : editing ? 'Save changes' : 'Create brand'}
            </button>
          </footer>
        </form>
      </section>
    </div>
  );

}

function AdminBrandsPage() {
  const { confirm } = useFeedback();
  const queryClient = useQueryClient();

  const [search, setSearch] = useState('');
  const [selectedBrand, setSelectedBrand] = useState(null);
  const [modalOpen, setModalOpen] = useState(false);
  const [notice, setNotice] = useState('');

  const brandsQuery = useQuery({
    queryKey: ['admin-brands'],
    queryFn: getAdminBrands,
  });

  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: ['admin-brands'] });
    queryClient.invalidateQueries({ queryKey: ['brands'] });
  };

  const createMutation = useMutation({
    mutationFn: createBrand,
    onSuccess: () => {
      refresh();
      setModalOpen(false);
      setSelectedBrand(null);
      setNotice('Brand created successfully.');
    },
  });

  const updateMutation = useMutation({
    mutationFn: ({ id, payload }) => updateBrand(id, payload),
    onSuccess: () => {
      refresh();
      setModalOpen(false);
      setSelectedBrand(null);
      setNotice('Brand updated successfully.');
    },
  });

  const deleteMutation = useMutation({
    mutationFn: deleteBrand,
    onSuccess: () => {
      refresh();
      setNotice('Brand deleted successfully.');
    },
  });

  const brands = brandsQuery.data ?? EMPTY_ARRAY;

  const filteredBrands = useMemo(() => {
    const keyword = search.trim().toLowerCase();

    if (!keyword) return brands;

    return brands.filter((brand) =>
      [
        brand.name,
        brand.slug,
        brand.description,
      ].some((value) => String(value ?? '').toLowerCase().includes(keyword)),
    );
  }, [brands, search]);

  const isSaving = createMutation.isPending || updateMutation.isPending;

  const handleSubmit = (payload) => {
    if (selectedBrand) {
      updateMutation.mutate({
        id: selectedBrand.id,
        payload,
      });
    } else {
      createMutation.mutate(payload);
    }
  };

  const handleDelete = (brand) => {
    confirm({
      title: `Delete "${brand.name}"?`,
      message: 'This action cannot be undone.',
      confirmLabel: 'Delete brand',
      destructive: true,
    }).then((confirmed) => {
      if (!confirmed) return;
      setNotice('');
      deleteMutation.mutate(brand.id);
    });
  };

  const mutationError =
    createMutation.error ||
    updateMutation.error ||
    deleteMutation.error;

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-sm font-medium text-brand-muted">Catalog management</p>
          <h1 className="mt-1 text-2xl font-bold text-brand-dark">Brands</h1>
          <p className="mt-1 text-sm text-brand-muted">
            Manage the brands available in your store.
          </p>
        </div>

        <button
          type="button"
          onClick={() => {
            setSelectedBrand(null);
            setNotice('');
            setModalOpen(true);
          }}
          className="inline-flex items-center justify-center gap-2 rounded-lg bg-brand-orange px-4 py-2.5 text-sm font-semibold text-white hover:bg-brand-orange-dark"
        >
          <Plus size={18} />
          Add brand
        </button>
      </div>

      <div className="grid gap-4 sm:grid-cols-3">
        <div className="rounded-xl border border-brand-border bg-white p-5">
          <p className="text-sm text-brand-muted">Loaded brands</p>
          <p className="mt-2 text-2xl font-bold text-brand-dark">
            {brands.length}
          </p>
        </div>

        <div className="rounded-xl border border-brand-border bg-white p-5">
          <p className="text-sm text-brand-muted">Active brands</p>
          <p className="mt-2 text-2xl font-bold text-green-700">
            {brands.filter((brand) => brand.isActive).length}
          </p>
        </div>

        <div className="rounded-xl border border-brand-border bg-white p-5">
          <p className="text-sm text-brand-muted">Inactive brands</p>
          <p className="mt-2 text-2xl font-bold text-brand-muted">
            {brands.filter((brand) => !brand.isActive).length}
          </p>
        </div>
      </div>

      <div className="rounded-xl border border-brand-border bg-white">
        <div className="flex flex-col gap-3 border-b border-brand-border p-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="relative w-full sm:max-w-sm">
            <Search
              size={18}
              className="absolute left-3 top-1/2 -translate-y-1/2 text-brand-muted"
            />
            <input id="adminbrandspage-search_brands-1" name="adminbrandspage_search_brands_1"
              value={search ?? ''}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Search brands..."
              className="w-full rounded-lg border border-brand-border py-2.5 pl-10 pr-3 text-sm outline-none focus:border-brand-orange"
            />
          </div>

          <button
            type="button"
            onClick={() => brandsQuery.refetch()}
            className="inline-flex items-center justify-center gap-2 rounded-lg border border-brand-border px-3 py-2.5 text-sm font-semibold text-brand-dark hover:bg-brand-surface"
          >
            <RefreshCw size={16} />
            Refresh
          </button>
        </div>

        {notice && (
          <div className="mx-4 mt-4 rounded-lg border border-green-200 bg-green-50 px-3 py-2 text-sm text-green-700">
            {notice}
          </div>
        )}

        {mutationError && (
          <div role="alert" className="mx-4 mt-4 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
            {getErrorMessage(mutationError)}
          </div>
        )}

        {brandsQuery.isLoading ? (
          <div className="p-12 text-center text-sm text-brand-muted">
            Loading brands...
          </div>
        ) : brandsQuery.isError ? (
          <div className="p-10 text-center">
            <p className="text-sm text-red-600">
              {getErrorMessage(brandsQuery.error)}
            </p>
            <button
              type="button"
              onClick={() => brandsQuery.refetch()}
              className="mt-4 rounded-lg bg-brand-orange px-4 py-2 text-sm font-semibold text-white"
            >
              Try again
            </button>
          </div>
        ) : filteredBrands.length === 0 ? (
          <div className="p-12 text-center">
            <Tags className="mx-auto text-brand-muted" size={30} />
            <p className="mt-3 font-semibold text-brand-dark">No brands found</p>
            <p className="mt-1 text-sm text-brand-muted">
              Try another search or add a new brand.
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-180 text-left">
              <thead className="bg-brand-surface text-xs uppercase tracking-wide text-brand-muted">
                <tr>
                  <th className="px-5 py-3">Brand</th>
                  <th className="px-5 py-3">Slug</th>
                  <th className="px-5 py-3">Status</th>
                  <th className="px-5 py-3 text-right">Actions</th>
                </tr>
              </thead>

              <tbody className="divide-y divide-brand-border">
                {filteredBrands.map((brand) => (
                  <tr key={brand.id} className="hover:bg-brand-surface/50">
                    <td className="px-5 py-4">
                      <div className="flex items-center gap-3">
                        <div className="flex size-11 shrink-0 items-center justify-center overflow-hidden rounded-lg border border-brand-border bg-white">
                          {brand.logoUrl ? (
                            <img width={240} height={160}
                              src={brand.logoUrl}
                              alt={`${brand.name} logo`}
                              className="size-full object-contain p-1"
                            />
                          ) : (
                            <Tags size={18} className="text-brand-muted" />
                          )}
                        </div>
                        <div>
                          <p className="font-semibold text-brand-dark">{brand.name}</p>
                          <p className="mt-0.5 max-w-64 truncate text-xs text-brand-muted">
                            {brand.description || 'No description'}
                          </p>
                        </div>
                      </div>
                    </td>

                    <td className="px-5 py-4 text-sm text-brand-muted">
                      {brand.slug}
                    </td>

                    <td className="px-5 py-4">
                      <span className={`rounded-full px-2.5 py-1 text-xs font-semibold ${
                        brand.isActive
                          ? 'bg-green-50 text-green-700'
                          : 'bg-gray-100 text-gray-600'
                      }`}>
                        {brand.isActive ? 'Active' : 'Inactive'}
                      </span>
                    </td>

                    <td className="px-5 py-4">
                      <div className="flex justify-end gap-2">
                        <button
                          type="button"
                          onClick={() => {
                            setSelectedBrand(brand);
                            setNotice('');
                            setModalOpen(true);
                          }}
                          aria-label={`Edit ${brand.name}`}
                          className="rounded-lg border border-brand-border p-2 text-brand-muted hover:bg-brand-surface hover:text-brand-dark"
                        >
                          <Pencil size={16} />
                        </button>

                        <button
                          type="button"
                          onClick={() => handleDelete(brand)}
                          disabled={deleteMutation.isPending}
                          aria-label={`Delete ${brand.name}`}
                          className="rounded-lg border border-red-100 p-2 text-red-600 hover:bg-red-50 disabled:opacity-50"
                        >
                          <Trash2 size={16} />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <div className="border-t border-brand-border px-5 py-3 text-xs text-brand-muted">
          Showing {filteredBrands.length} of {brands.length} loaded brands
        </div>
      </div>

      {modalOpen && (
        <BrandFormModal
          brand={selectedBrand}
          onClose={() => {
            if (!isSaving) {
              setModalOpen(false);
              setSelectedBrand(null);
            }
          }}
          onSubmit={handleSubmit}
          isSaving={isSaving}
        />
      )}
    </div>
  );
}

export default AdminBrandsPage;
