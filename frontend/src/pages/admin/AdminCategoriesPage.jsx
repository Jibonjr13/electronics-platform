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
  FolderTree,
  ChevronRight,
} from 'lucide-react';

import {
  getAdminCategories,
  createCategory,
  updateCategory,
  deleteCategory,
} from '../../api/adminCategoryApi';

const EMPTY_ARRAY = Object.freeze([]);

const initialForm = {
  name: '',
  slug: '',
  description: '',
  imageUrl: '',
  parentId: '',
  isActive: true,
};

function getErrorMessage(error) {
  return getApiErrorMessage(error, 'We could not complete that action. Please try again.');
}

// Flatten nested categories and preserve their parent IDs.
function flattenCategories(categories, depth = 0, result = [], parentId = null) {
  for (const category of categories ?? []) {
    result.push({
      ...category,
      depth,
      parentId: category.parentId ?? parentId,
    });

    if (Array.isArray(category.children) && category.children.length > 0) {
      flattenCategories(
        category.children,
        depth + 1,
        result,
        category.id,
      );
    }
  }

  return result;
}

function collectDescendantIds(category) {
  const ids = new Set();

  const visit = (item) => {
    for (const child of item?.children ?? []) {
      ids.add(Number(child.id));
      visit(child);
    }
  };

  visit(category);

  return ids;
}

function CategoryFormModal({
  category,
  categories,
  onClose,
  onSubmit,
  isSaving,
}) {
  const [form, setForm] = useState(() => (
    category
      ? {
          name: category.name ?? '',
          slug: category.slug ?? '',
          description: category.description ?? '',
          imageUrl: category.imageUrl ?? '',
          parentId: category.parentId != null
            ? String(category.parentId)
            : '',
          isActive: Boolean(category.isActive),
        }
      : { ...initialForm }
  ));

  const [error, setError] = useState('');
  const editing = Boolean(category);

  const descendants = useMemo(
    () => category ? collectDescendantIds(category) : new Set(),
    [category],
  );

  const parentOptions = categories.filter((item) => (
    Number(item.id) !== Number(category?.id) &&
    !descendants.has(Number(item.id))
  ));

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
    const description = form.description.trim();

    if (!name || !slug) {
      setError('Category name and slug are required.');
      return;
    }

    if (name.length > 100 || slug.length > 120) {
      setError('Name or slug exceeds the allowed length.');
      return;
    }

    if (description.length > 500) {
      setError('Description cannot exceed 500 characters.');
      return;
    }

    const payload = {
      name,
      slug,
      description,
      imageUrl: form.imageUrl.trim() || null,
      parentId: form.parentId ? Number(form.parentId) : null,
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
        aria-labelledby="category-modal-title"
        className="my-auto flex max-h-[90dvh] w-full max-w-xl flex-col overflow-hidden rounded-xl bg-white shadow-xl"
      >
        <header className="flex shrink-0 items-center justify-between border-b border-brand-border px-5 py-4">
          <div>
            <h2
              id="category-modal-title"
              className="text-lg font-bold text-brand-dark"
            >
              {editing ? 'Edit category' : 'Add category'}
            </h2>
            <p className="mt-1 text-xs text-brand-muted">
              Organize products into category groups.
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

        <form
          onSubmit={handleSubmit}
          className="flex min-h-0 flex-1 flex-col"
        >
          <div className="min-h-0 flex-1 overflow-y-auto overscroll-contain p-5">
            <div className="grid gap-4">
              <div>
                <label htmlFor="category-name" className={labelClass}>
                  Category name *
                </label>
                <input
                  id="category-name"
                  name="name"
                  value={form.name ?? ''}
                  onChange={updateField}
                  maxLength={100}
                  required
                  className={inputClass}
                  placeholder="e.g. Laptop"
                />
              </div>

              <div>
                <label htmlFor="category-slug" className={labelClass}>
                  Slug *
                </label>
                <input
                  id="category-slug"
                  name="slug"
                  value={form.slug ?? ''}
                  onChange={updateField}
                  maxLength={120}
                  required
                  className={inputClass}
                  placeholder="e.g. laptop"
                />
              </div>

              <div>
                <label htmlFor="category-parent" className={labelClass}>
                  Parent category
                </label>
                <select
                  id="category-parent"
                  name="parentId"
                  value={form.parentId ?? ''}
                  onChange={updateField}
                  className={inputClass}
                >
                  <option value="">None - top-level category</option>

                  {parentOptions.map((item) => (
                    <option key={item.id} value={item.id}>
                      {'\u2014 '.repeat(item.depth)}
                      {item.name}
                    </option>
                  ))}
                </select>

                <p className="mt-1.5 text-xs text-brand-muted">
                  Leave empty to create a top-level category.
                </p>
              </div>

              <div>
                <label htmlFor="category-image" className={labelClass}>
                  Image URL
                </label>
                <input
                  id="category-image"
                  name="imageUrl"
                  type="url"
                  value={form.imageUrl ?? ''}
                  onChange={updateField}
                  maxLength={500}
                  className={inputClass}
                  placeholder="https://example.com/category.jpg"
                />
              </div>

              {form.imageUrl && (
                <div className="flex items-center gap-3 rounded-lg border border-brand-border p-3">
                  <img width={320} height={320}
                    src={form.imageUrl}
                    alt="Category preview"
                    className="size-16 rounded-md object-cover"
                    onError={(event) => {
                      event.currentTarget.style.visibility = 'hidden';
                    }}
                  />

                  <span className="text-xs text-brand-muted">
                    Category image preview
                  </span>
                </div>
              )}

              <div>
                <label
                  htmlFor="category-description"
                  className={labelClass}
                >
                  Description
                </label>
                <textarea
                  id="category-description"
                  name="description"
                  rows={3}
                  value={form.description ?? ''}
                  onChange={updateField}
                  maxLength={500}
                  className={inputClass}
                  placeholder="Short category description"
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
                    Active category
                  </span>
                </label>
              )}

              {error && (
                <p
                  role="alert"
                  className="rounded-lg bg-red-50 p-3 text-sm text-red-700"
                >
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
              {isSaving
                ? 'Saving...'
                : editing
                  ? 'Save changes'
                  : 'Create category'}
            </button>
          </footer>
        </form>
      </section>
    </div>
  );
}

function AdminCategoriesPage() {
  const { confirm } = useFeedback();
  const queryClient = useQueryClient();

  const [search, setSearch] = useState('');
  const [selectedCategory, setSelectedCategory] = useState(null);
  const [modalOpen, setModalOpen] = useState(false);
  const [notice, setNotice] = useState('');

  const categoriesQuery = useQuery({
    queryKey: ['admin-categories'],
    queryFn: getAdminCategories,
  });

  const categories = categoriesQuery.data ?? EMPTY_ARRAY;

  const flatCategories = useMemo(
    () => flattenCategories(categories),
    [categories],
  );

  const filteredCategories = useMemo(() => {
    const keyword = search.trim().toLowerCase();

    if (!keyword) return flatCategories;

    return flatCategories.filter((category) => (
      [
        category.name,
        category.slug,
        category.description,
      ].some((value) => String(value ?? '').toLowerCase().includes(keyword))
    ));
  }, [flatCategories, search]);

  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: ['admin-categories'] });
    queryClient.invalidateQueries({ queryKey: ['categories'] });
  };

  const createMutation = useMutation({
    mutationFn: createCategory,
    onSuccess: () => {
      refresh();
      setModalOpen(false);
      setSelectedCategory(null);
      setNotice('Category created successfully.');
    },
  });

  const updateMutation = useMutation({
    mutationFn: ({ id, payload }) => updateCategory(id, payload),
    onSuccess: () => {
      refresh();
      setModalOpen(false);
      setSelectedCategory(null);
      setNotice('Category updated successfully.');
    },
  });

  const deleteMutation = useMutation({
    mutationFn: deleteCategory,
    onSuccess: () => {
      refresh();
      setNotice('Category deleted successfully.');
    },
  });

  const isSaving =
    createMutation.isPending || updateMutation.isPending;

  const mutationError =
    createMutation.error ||
    updateMutation.error ||
    deleteMutation.error;

  const handleSubmit = (payload) => {
    if (selectedCategory) {
      updateMutation.mutate({
        id: selectedCategory.id,
        payload,
      });
    } else {
      createMutation.mutate(payload);
    }
  };

  const handleDelete = (category) => {
    const hasChildren = (category.children ?? []).length > 0;

    const message = hasChildren
      ? `"${category.name}" has child categories. The backend may reject deleting a parent with children. Continue?`
      : `Delete "${category.name}" permanently? This action cannot be undone.`;

    confirm({
      title: `Delete "${category.name}"?`,
      message,
      confirmLabel: 'Delete category',
      destructive: true,
    }).then((confirmed) => {
      if (!confirmed) return;
      setNotice('');
      deleteMutation.mutate(category.id);
    });
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-sm font-medium text-brand-muted">
            Catalog management
          </p>
          <h1 className="mt-1 text-2xl font-bold text-brand-dark">
            Categories
          </h1>
          <p className="mt-1 text-sm text-brand-muted">
            Manage category hierarchy and product grouping.
          </p>
        </div>

        <button
          type="button"
          onClick={() => {
            setSelectedCategory(null);
            setNotice('');
            setModalOpen(true);
          }}
          className="inline-flex items-center justify-center gap-2 rounded-lg bg-brand-orange px-4 py-2.5 text-sm font-semibold text-white hover:bg-brand-orange-dark"
        >
          <Plus size={18} />
          Add category
        </button>
      </div>

      <div className="grid gap-4 sm:grid-cols-3">
        <div className="rounded-xl border border-brand-border bg-white p-5">
          <p className="text-sm text-brand-muted">Loaded categories</p>
          <p className="mt-2 text-2xl font-bold text-brand-dark">
            {flatCategories.length}
          </p>
        </div>

        <div className="rounded-xl border border-brand-border bg-white p-5">
          <p className="text-sm text-brand-muted">Top-level categories</p>
          <p className="mt-2 text-2xl font-bold text-brand-dark">
            {categories.length}
          </p>
        </div>

        <div className="rounded-xl border border-brand-border bg-white p-5">
          <p className="text-sm text-brand-muted">Active categories</p>
          <p className="mt-2 text-2xl font-bold text-green-700">
            {flatCategories.filter((item) => item.isActive).length}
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
            <input id="admincategoriespage-search_categories-1" name="admincategoriespage_search_categories_1"
              value={search ?? ''}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Search categories..."
              className="w-full rounded-lg border border-brand-border py-2.5 pl-10 pr-3 text-sm outline-none focus:border-brand-orange"
            />
          </div>

          <button
            type="button"
            onClick={() => categoriesQuery.refetch()}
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
          <div
            role="alert"
            className="mx-4 mt-4 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700"
          >
            {getErrorMessage(mutationError)}
          </div>
        )}

        {categoriesQuery.isLoading ? (
          <div className="p-12 text-center text-sm text-brand-muted">
            Loading categories...
          </div>
        ) : categoriesQuery.isError ? (
          <div className="p-10 text-center">
            <p className="text-sm text-red-600">
              {getErrorMessage(categoriesQuery.error)}
            </p>
            <button
              type="button"
              onClick={() => categoriesQuery.refetch()}
              className="mt-4 rounded-lg bg-brand-orange px-4 py-2 text-sm font-semibold text-white"
            >
              Try again
            </button>
          </div>
        ) : filteredCategories.length === 0 ? (
          <div className="p-12 text-center">
            <FolderTree className="mx-auto text-brand-muted" size={30} />
            <p className="mt-3 font-semibold text-brand-dark">
              No categories found
            </p>
            <p className="mt-1 text-sm text-brand-muted">
              Try another search or add a new category.
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-200 text-left">
              <thead className="bg-brand-surface text-xs uppercase tracking-wide text-brand-muted">
                <tr>
                  <th className="px-5 py-3">Category</th>
                  <th className="px-5 py-3">Slug</th>
                  <th className="px-5 py-3">Status</th>
                  <th className="px-5 py-3 text-right">Actions</th>
                </tr>
              </thead>

              <tbody className="divide-y divide-brand-border">
                {filteredCategories.map((category) => (
                  <tr key={category.id} className="hover:bg-brand-surface/50">
                    <td className="px-5 py-4">
                      <div
                        className="flex items-center gap-2"
                        style={{
                          paddingLeft: `${category.depth * 20}px`,
                        }}
                      >
                        {category.depth > 0 && (
                          <ChevronRight
                            size={15}
                            className="shrink-0 text-brand-muted"
                          />
                        )}

                        <div className="flex size-10 shrink-0 items-center justify-center overflow-hidden rounded-lg border border-brand-border bg-white">
                          {category.imageUrl ? (
                            <img width={320} height={320}
                              src={category.imageUrl}
                              alt=""
                              className="size-full object-cover"
                            />
                          ) : (
                            <FolderTree
                              size={17}
                              className="text-brand-muted"
                            />
                          )}
                        </div>

                        <div>
                          <p className="font-semibold text-brand-dark">
                            {category.name}
                          </p>
                          <p className="mt-0.5 max-w-64 truncate text-xs text-brand-muted">
                            {category.description || 'No description'}
                          </p>
                        </div>
                      </div>
                    </td>

                    <td className="px-5 py-4 text-sm text-brand-muted">
                      {category.slug}
                    </td>

                    <td className="px-5 py-4">
                      <span
                        className={`rounded-full px-2.5 py-1 text-xs font-semibold ${
                          category.isActive
                            ? 'bg-green-50 text-green-700'
                            : 'bg-gray-100 text-gray-600'
                        }`}
                      >
                        {category.isActive ? 'Active' : 'Inactive'}
                      </span>
                    </td>

                    <td className="px-5 py-4">
                      <div className="flex justify-end gap-2">
                        <button
                          type="button"
                          onClick={() => {
                            setSelectedCategory(category);
                            setNotice('');
                            setModalOpen(true);
                          }}
                          aria-label={`Edit ${category.name}`}
                          className="rounded-lg border border-brand-border p-2 text-brand-muted hover:bg-brand-surface hover:text-brand-dark"
                        >
                          <Pencil size={16} />
                        </button>

                        <button
                          type="button"
                          onClick={() => handleDelete(category)}
                          disabled={deleteMutation.isPending}
                          aria-label={`Delete ${category.name}`}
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
          Showing {filteredCategories.length} of {flatCategories.length} loaded categories
        </div>
      </div>

      {modalOpen && (
        <CategoryFormModal
          category={selectedCategory}
          categories={flatCategories}
          onClose={() => {
            if (!isSaving) {
              setModalOpen(false);
              setSelectedCategory(null);
            }
          }}
          onSubmit={handleSubmit}
          isSaving={isSaving}
        />
      )}
    </div>
  );
}

export default AdminCategoriesPage;
