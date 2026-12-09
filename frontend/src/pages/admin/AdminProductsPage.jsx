import { useFeedback } from '../../components/feedback/FeedbackProvider';

import { useEffect, useMemo, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import {
  AlertCircle,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  Edit3,
  Package,
  Plus,
  RefreshCw,
  Search,
  Trash2,
} from 'lucide-react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import axiosClient from '../../api/axiosClient';
import {
  createAdminProduct,
  deactivateAdminProduct,
  getAdminProducts,
  updateAdminProduct,
} from '../../api/adminProductApi';

import ProductFormModal from './ProductFormModal';

const EMPTY_ARRAY = Object.freeze([]);

const PAGE_SIZE = 10;

const currencyFormatter = new Intl.NumberFormat('en-BD', {
  style: 'currency',
  currency: 'BDT',
  maximumFractionDigits: 2,
});

function formatCurrency(value, priceStatus) {
  if (priceStatus === 'TBA') {
    return 'To Be Announced';
  }

  if (value === null || value === undefined) {
    return 'Price unavailable';
  }

  const amount = Number(value);

  if (!Number.isFinite(amount)) {
    return 'Price unavailable';
  }

  return currencyFormatter.format(amount);
}

function flattenCategories(categories = [], level = 0) {
  return categories.flatMap((category) => [
    {
      id: category.id,
      name: `${'— '.repeat(level)}${category.name}`,
    },
    ...flattenCategories(category.children ?? [], level + 1),
  ]);
}

function getErrorMessage(error, fallback) {
  return getApiErrorMessage(error, fallback || 'We could not complete that action. Please try again.');
}

function StatusBadge({ active }) {
  return (
    <span
      className={`inline-flex rounded-full px-2.5 py-1 text-xs font-semibold ${
        active
          ? 'bg-emerald-50 text-emerald-700'
          : 'bg-gray-100 text-gray-600'
      }`}
    >
      {active ? 'Active' : 'Inactive'}
    </span>
  );
}

/*
 * Custom dropdown.
 *
 * Uses a portal so the dropdown is not clipped by
 * parent containers with overflow-hidden.
 */
function CustomSelect({
  id,
  value,
  options,
  onChange,
  ariaLabel,
}) {
  const [isOpen, setIsOpen] = useState(false);
  const [position, setPosition] = useState(null);

  const containerRef = useRef(null);
  const menuRef = useRef(null);

  const selectedOption = options.find(
    (option) => String(option.value) === String(value),
  );

  const getMenuPosition = () => {
    const trigger = containerRef.current;

    if (!trigger) return null;

    const rect = trigger.getBoundingClientRect();

    const viewportWidth = window.innerWidth;
    const viewportHeight = window.innerHeight;

    const horizontalPadding = 8;
    const verticalPadding = 8;
    const itemHeight = 40;

    const availableAbove = Math.max(
      0,
      rect.top - verticalPadding,
    );

    const availableBelow = Math.max(
      0,
      viewportHeight - rect.bottom - verticalPadding,
    );

    const desiredHeight = Math.min(
      280,
      Math.max(itemHeight, options.length * itemHeight + 8),
    );

    const openUp =
      availableBelow < desiredHeight &&
      availableAbove > availableBelow;

    const availableHeight = openUp
      ? availableAbove
      : availableBelow;

    const maxHeight = Math.max(
      80,
      Math.min(280, availableHeight),
    );

    const menuHeight = Math.min(
      desiredHeight,
      maxHeight,
    );

    const width = Math.min(
      rect.width,
      viewportWidth - horizontalPadding * 2,
    );

    const left = Math.max(
      horizontalPadding,
      Math.min(
        rect.left,
        viewportWidth - width - horizontalPadding,
      ),
    );

    const top = openUp
      ? Math.max(verticalPadding, rect.top - menuHeight - 4)
      : Math.min(
          viewportHeight - menuHeight - verticalPadding,
          rect.bottom + 4,
        );

    return {
      top,
      left,
      width,
      maxHeight,
    };
  };

  const openDropdown = () => {
    const nextPosition = getMenuPosition();

    if (!nextPosition) return;

    setPosition(nextPosition);
    setIsOpen(true);
  };

  const handleToggle = () => {
    if (isOpen) {
      setIsOpen(false);
      return;
    }

    openDropdown();
  };

  useEffect(() => {
    if (!isOpen) return undefined;

    const updatePosition = () => {
      const nextPosition = getMenuPosition();

      if (nextPosition) {
        setPosition(nextPosition);
      }
    };

    const handlePointerDown = (event) => {
      const target = event.target;

      if (
        containerRef.current?.contains(target) ||
        menuRef.current?.contains(target)
      ) {
        return;
      }

      setIsOpen(false);
    };

    const handleKeyDown = (event) => {
      if (event.key === 'Escape') {
        setIsOpen(false);
      }
    };

    updatePosition();

    document.addEventListener(
      'pointerdown',
      handlePointerDown,
    );

    document.addEventListener(
      'keydown',
      handleKeyDown,
    );

    window.addEventListener(
      'resize',
      updatePosition,
    );

    window.addEventListener(
      'scroll',
      updatePosition,
      true,
    );

    return () => {
      document.removeEventListener(
        'pointerdown',
        handlePointerDown,
      );

      document.removeEventListener(
        'keydown',
        handleKeyDown,
      );

      window.removeEventListener(
        'resize',
        updatePosition,
      );

      window.removeEventListener(
        'scroll',
        updatePosition,
        true,
      );
    };
  }, [isOpen, options.length]);

  return (
    <div
      ref={containerRef}
      className="relative min-w-0 w-full"
    >
      <button
        id={id}
        type="button"
        aria-label={ariaLabel}
        aria-haspopup="listbox"
        aria-expanded={isOpen}
        aria-controls={`${id}-listbox`}
        onClick={handleToggle}
        className="flex w-full min-w-0 items-center justify-between gap-2 rounded-lg border border-brand-border bg-white px-3 py-2.5 text-left text-sm outline-none transition hover:border-brand-orange focus:border-brand-orange"
      >
        <span className="min-w-0 truncate text-brand-dark">
          {selectedOption?.label ?? 'Select an option'}
        </span>

        <ChevronDown
          size={16}
          className={`shrink-0 text-brand-muted transition-transform ${
            isOpen ? 'rotate-180' : ''
          }`}
        />
      </button>

      {isOpen &&
        position &&
        createPortal(
          <div
            ref={menuRef}
            id={`${id}-listbox`}
            role="listbox"
            aria-label={ariaLabel}
            className="fixed z-9999 overflow-y-auto overscroll-contain rounded-lg border border-brand-border bg-white py-1 shadow-xl"
            style={{
              top: position.top,
              left: position.left,
              width: position.width,
              maxHeight: position.maxHeight,
            }}
          >
            {options.map((option) => {
              const selected =
                String(option.value) === String(value);

              return (
                <button
                  key={String(option.value)}
                  type="button"
                  role="option"
                  aria-selected={selected}
                  onClick={() => {
                    onChange(String(option.value));
                    setIsOpen(false);
                  }}
                  className={`block w-full px-3 py-2.5 text-left text-sm transition ${
                    selected
                      ? 'bg-orange-50 font-semibold text-brand-orange'
                      : 'text-brand-dark hover:bg-brand-surface'
                  }`}
                >
                  <span className="block truncate">
                    {option.label}
                  </span>
                </button>
              );
            })}
          </div>,
          document.body,
        )}
    </div>
  );
}

function AdminProductsPage() {
  const { confirm } = useFeedback();
  const queryClient = useQueryClient();

  const [search, setSearch] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [brandId, setBrandId] = useState('');
  const [status, setStatus] = useState('ALL');
  const [page, setPage] = useState(0);

  const [modalOpen, setModalOpen] = useState(false);
  const [selectedProduct, setSelectedProduct] = useState(null);
  const [actionError, setActionError] = useState('');

  const productsQuery = useQuery({
    queryKey: ['admin-products'],
    queryFn: getAdminProducts,
  });

  const categoriesQuery = useQuery({
    queryKey: ['categories'],
    queryFn: async () => {
      const { data } = await axiosClient.get('/categories');
      return data;
    },
    staleTime: 5 * 60 * 1000,
  });

  const brandsQuery = useQuery({
    queryKey: ['brands'],
    queryFn: async () => {
      const { data } = await axiosClient.get('/brands');
      return data;
    },
    staleTime: 5 * 60 * 1000,
  });

  const categories = useMemo(
    () => flattenCategories(categoriesQuery.data ?? []),
    [categoriesQuery.data],
  );

  const brands = brandsQuery.data ?? EMPTY_ARRAY;
  const products = productsQuery.data ?? EMPTY_ARRAY;

  const categoryOptions = useMemo(
    () => [
      { value: '', label: 'All categories' },
      ...categories.map((category) => ({
        value: category.id,
        label: category.name,
      })),
    ],
    [categories],
  );

  const brandOptions = useMemo(
    () => [
      { value: '', label: 'All brands' },
      ...brands.map((brand) => ({
        value: brand.id,
        label: brand.name,
      })),
    ],
    [brands],
  );

  const statusOptions = [
    { value: 'ALL', label: 'All statuses' },
    { value: 'ACTIVE', label: 'Active' },
    { value: 'INACTIVE', label: 'Inactive' },
  ];

  const filteredProducts = useMemo(() => {
    const normalizedSearch = search.trim().toLowerCase();

    return products.filter((product) => {
      const matchesSearch =
        !normalizedSearch ||
        [
          product.name,
          product.slug,
          product.sku,
          product.brandName,
          product.categoryName,
        ].some((value) =>
          String(value ?? '').toLowerCase().includes(normalizedSearch),
        );

      const matchesCategory =
        !categoryId ||
        Number(product.categoryId) === Number(categoryId);

      const matchesBrand =
        !brandId ||
        Number(product.brandId) === Number(brandId);

      const matchesStatus =
        status === 'ALL' ||
        (status === 'ACTIVE' && product.isActive) ||
        (status === 'INACTIVE' && !product.isActive);

      return (
        matchesSearch &&
        matchesCategory &&
        matchesBrand &&
        matchesStatus
      );
    });
  }, [products, search, categoryId, brandId, status]);

  const totalPages = Math.ceil(
    filteredProducts.length / PAGE_SIZE,
  );

  const currentPage = Math.min(
    page,
    Math.max(0, totalPages - 1),
  );

  const visibleProducts = filteredProducts.slice(
    currentPage * PAGE_SIZE,
    (currentPage + 1) * PAGE_SIZE,
  );

  const invalidateProducts = () =>
    queryClient.invalidateQueries({
      queryKey: ['admin-products'],
    });

  const createMutation = useMutation({
    mutationFn: createAdminProduct,
    onSuccess: async () => {
      await invalidateProducts();
      setModalOpen(false);
      setSelectedProduct(null);
      setActionError('');
      setPage(0);
    },
    onError: (error) => {
      setActionError(
        getErrorMessage(error, 'Could not create the product.'),
      );
    },
  });

  const updateMutation = useMutation({
    mutationFn: ({ id, payload }) =>
      updateAdminProduct(id, payload),
    onSuccess: async () => {
      await invalidateProducts();
      setModalOpen(false);
      setSelectedProduct(null);
      setActionError('');
    },
    onError: (error) => {
      setActionError(
        getErrorMessage(error, 'Could not update the product.'),
      );
    },
  });

  const deactivateMutation = useMutation({
    mutationFn: deactivateAdminProduct,
    onSuccess: async () => {
      await invalidateProducts();
      setActionError('');
    },
    onError: (error) => {
      setActionError(
        getErrorMessage(error, 'Could not deactivate the product.'),
      );
    },
  });

  const isSaving =
    createMutation.isPending || updateMutation.isPending;

  const openCreateModal = () => {
    setSelectedProduct(null);
    setActionError('');
    setModalOpen(true);
  };

  const openEditModal = (product) => {
    setSelectedProduct(product);
    setActionError('');
    setModalOpen(true);
  };

  const closeModal = () => {
    if (isSaving) return;

    setModalOpen(false);
    setSelectedProduct(null);
  };

  const handleFormSubmit = (payload) => {
    setActionError('');

    if (selectedProduct) {
      updateMutation.mutate({
        id: selectedProduct.id,
        payload,
      });
      return;
    }

    createMutation.mutate(payload);
  };

  const handleDeactivate = (product) => {
    if (!product.isActive) return;

    confirm({
      title: `Deactivate "${product.name}"?`,
      message: 'This product will no longer appear in the public catalog.',
      confirmLabel: 'Deactivate',
      destructive: true,
    }).then((confirmed) => {
      if (!confirmed) return;
      setActionError('');
      deactivateMutation.mutate(product.id);
    });
  };

  const resetFilters = () => {
    setSearch('');
    setCategoryId('');
    setBrandId('');
    setStatus('ALL');
    setPage(0);
  };

  const filtersActive =
    search.trim() ||
    categoryId ||
    brandId ||
    status !== 'ALL';

  return (
    <div className="min-w-0 w-full space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div className="min-w-0">
          <p className="text-sm font-medium text-brand-orange">
            Store management
          </p>

          <h1 className="mt-1 text-2xl font-bold tracking-tight text-brand-dark sm:text-3xl">
            Products
          </h1>

          <p className="mt-2 text-sm text-brand-muted">
            Create, update and manage your product catalog.
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => productsQuery.refetch()}
            disabled={productsQuery.isFetching}
            className="inline-flex items-center justify-center gap-2 rounded-lg border border-brand-border bg-white px-4 py-2.5 text-sm font-semibold text-brand-dark transition hover:bg-brand-surface disabled:opacity-60"
          >
            <RefreshCw
              size={16}
              className={
                productsQuery.isFetching ? 'animate-spin' : ''
              }
            />
            Refresh
          </button>

          <button
            type="button"
            onClick={openCreateModal}
            className="inline-flex items-center justify-center gap-2 rounded-lg bg-brand-orange px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-orange-dark"
          >
            <Plus size={17} />
            Add product
          </button>
        </div>
      </div>

      {actionError && (
        <div
          role="alert"
          className="flex items-start gap-3 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"
        >
          <AlertCircle size={18} className="mt-0.5 shrink-0" />
          <p>{actionError}</p>
        </div>
      )}

      <section className="grid grid-cols-1 gap-3 sm:grid-cols-3">
        <div className="rounded-xl border border-brand-border bg-white p-4">
          <p className="text-xs font-medium text-brand-muted">
            Total products
          </p>
          <p className="mt-2 text-2xl font-bold text-brand-dark">
            {products.length}
          </p>
        </div>

        <div className="rounded-xl border border-brand-border bg-white p-4">
          <p className="text-xs font-medium text-brand-muted">
            Active products
          </p>
          <p className="mt-2 text-2xl font-bold text-emerald-600">
            {products.filter((product) => product.isActive).length}
          </p>
        </div>

        <div className="rounded-xl border border-brand-border bg-white p-4">
          <p className="text-xs font-medium text-brand-muted">
            Inactive products
          </p>
          <p className="mt-2 text-2xl font-bold text-brand-muted">
            {products.filter((product) => !product.isActive).length}
          </p>
        </div>
      </section>

      <section className="min-w-0 overflow-hidden rounded-xl border border-brand-border bg-white">
        <div className="space-y-4 border-b border-brand-border p-4 sm:p-5">
          <div className="grid min-w-0 grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
            {/* Search */}
            <div className="relative min-w-0 w-full">
              <Search
                size={18}
                className="absolute left-3 top-1/2 -translate-y-1/2 text-brand-muted"
              />

              <input
                id="adminproductspage-search"
                name="adminproductspage_search"
                type="search"
                autoComplete="off"
                value={search}
                onChange={(event) => {
                  setSearch(event.target.value);
                  setPage(0);
                }}
                placeholder="Search products..."
                aria-label="Search products"
                className="block w-full min-w-0 rounded-lg border border-brand-border py-2.5 pl-10 pr-3 text-sm outline-none transition focus:border-brand-orange"
              />
            </div>

            {/* Category */}
            <CustomSelect
              id="adminproductspage-category"
              ariaLabel="Filter by category"
              value={categoryId}
              options={categoryOptions}
              onChange={(value) => {
                setCategoryId(value);
                setPage(0);
              }}
            />

            {/* Brand */}
            <CustomSelect
              id="adminproductspage-brand"
              ariaLabel="Filter by brand"
              value={brandId}
              options={brandOptions}
              onChange={(value) => {
                setBrandId(value);
                setPage(0);
              }}
            />

            {/* Status */}
            <CustomSelect
              id="adminproductspage-status"
              ariaLabel="Filter by product status"
              value={status}
              options={statusOptions}
              onChange={(value) => {
                setStatus(value);
                setPage(0);
              }}
            />
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="text-xs text-brand-muted">
              {productsQuery.isLoading
                ? 'Loading products...'
                : `${filteredProducts.length.toLocaleString('en-BD')} products found`}
            </p>

            {filtersActive && (
              <button
                type="button"
                onClick={resetFilters}
                className="text-xs font-semibold text-brand-orange transition hover:text-brand-orange-dark"
              >
                Clear filters
              </button>
            )}
          </div>
        </div>

        {productsQuery.isLoading ? (
          <div className="space-y-3 p-5">
            {Array.from({ length: 6 }).map((_, index) => (
              <div
                key={index}
                className="h-14 animate-pulse rounded-lg bg-brand-surface"
              />
            ))}
          </div>
        ) : productsQuery.isError ? (
          <div className="flex flex-col items-center gap-3 px-5 py-14 text-center">
            <AlertCircle size={28} className="text-red-500" />

            <p className="text-sm text-brand-muted">
              {getErrorMessage(
                productsQuery.error,
                'Unable to load products.',
              )}
            </p>

            <button
              type="button"
              onClick={() => productsQuery.refetch()}
              className="text-sm font-semibold text-brand-orange hover:text-brand-orange-dark"
            >
              Try again
            </button>
          </div>
        ) : visibleProducts.length === 0 ? (
          <div className="px-5 py-16 text-center">
            <Package
              size={32}
              className="mx-auto text-brand-muted"
            />

            <h2 className="mt-4 font-bold text-brand-dark">
              No products found
            </h2>

            <p className="mt-1 text-sm text-brand-muted">
              Try changing your search or filters.
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-225 text-left text-sm">
              <thead className="bg-brand-surface text-xs text-brand-muted">
                <tr>
                  <th className="px-5 py-3 font-semibold">Product</th>
                  <th className="px-5 py-3 font-semibold">SKU</th>
                  <th className="px-5 py-3 font-semibold">Category / Brand</th>
                  <th className="px-5 py-3 font-semibold">Price</th>
                  <th className="px-5 py-3 font-semibold">Stock</th>
                  <th className="px-5 py-3 font-semibold">Status</th>
                  <th className="px-5 py-3 text-right font-semibold">Actions</th>
                </tr>
              </thead>

              <tbody className="divide-y divide-brand-border">
                {visibleProducts.map((product) => (
                  <tr
                    key={product.id}
                    className="transition hover:bg-brand-surface/50"
                  >
                    <td className="px-5 py-4">
                      <div className="flex items-center gap-3">
                        <div className="flex size-12 shrink-0 items-center justify-center overflow-hidden rounded-lg border border-brand-border bg-brand-surface">
                          {product.imageUrl ? (
                            <img
                              src={product.imageUrl}
                              alt={product.name || 'Product image'}
                              width={400}
                              height={400}
                              loading="lazy"
                              decoding="async"
                              className="block size-full object-contain"
                            />
                          ) : (
                            <Package
                              size={20}
                              className="text-brand-muted"
                            />
                          )}
                        </div>

                        <div className="min-w-0">
                          <p className="max-w-64 truncate font-semibold text-brand-dark">
                            {product.name}
                          </p>
                          <p className="mt-1 text-xs text-brand-muted">
                            ID: {product.id}
                          </p>
                        </div>
                      </div>
                    </td>

                    <td className="whitespace-nowrap px-5 py-4 text-brand-muted">
                      {product.sku}
                    </td>

                    <td className="px-5 py-4">
                      <p className="font-medium text-brand-dark">
                        {product.categoryName || '—'}
                      </p>
                      <p className="mt-1 text-xs text-brand-muted">
                        {product.brandName || '—'}
                      </p>
                    </td>

                    <td
                      className={`whitespace-nowrap px-5 py-4 font-semibold ${
                        product.priceStatus === 'TBA'
                          ? 'text-amber-700'
                          : 'text-brand-dark'
                      }`}
                    >
                      {formatCurrency(product.price, product.priceStatus)}
                    </td>

                    <td className="whitespace-nowrap px-5 py-4 text-brand-muted">
                      {product.stockQuantity ?? 0}
                    </td>

                    <td className="whitespace-nowrap px-5 py-4">
                      <StatusBadge active={product.isActive} />
                    </td>

                    <td className="whitespace-nowrap px-5 py-4">
                      <div className="flex justify-end gap-2">
                        <button
                          type="button"
                          onClick={() => openEditModal(product)}
                          aria-label={`Edit ${product.name}`}
                          title="Edit product"
                          className="rounded-lg border border-brand-border p-2 text-brand-muted transition hover:border-brand-orange hover:text-brand-orange"
                        >
                          <Edit3 size={16} />
                        </button>

                        {product.isActive && (
                          <button
                            type="button"
                            onClick={() => handleDeactivate(product)}
                            disabled={deactivateMutation.isPending}
                            aria-label={`Deactivate ${product.name}`}
                            title="Deactivate product"
                            className="rounded-lg border border-brand-border p-2 text-brand-muted transition hover:border-red-300 hover:bg-red-50 hover:text-red-600 disabled:opacity-50"
                          >
                            <Trash2 size={16} />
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

        {!productsQuery.isLoading &&
          !productsQuery.isError &&
          totalPages > 1 && (
            <div className="flex flex-col gap-3 border-t border-brand-border px-5 py-4 sm:flex-row sm:items-center sm:justify-between">
              <p className="text-xs text-brand-muted">
                Page {currentPage + 1} of {totalPages}
              </p>

              <div className="flex items-center gap-2">
                <button
                  type="button"
                  disabled={currentPage === 0}
                  onClick={() =>
                    setPage((value) => Math.max(0, value - 1))
                  }
                  className="inline-flex items-center gap-1 rounded-lg border border-brand-border px-3 py-2 text-sm font-medium text-brand-dark transition hover:bg-brand-surface disabled:cursor-not-allowed disabled:opacity-40"
                >
                  <ChevronLeft size={16} />
                  Previous
                </button>

                <button
                  type="button"
                  disabled={currentPage + 1 >= totalPages}
                  onClick={() => setPage((value) => value + 1)}
                  className="inline-flex items-center gap-1 rounded-lg border border-brand-border px-3 py-2 text-sm font-medium text-brand-dark transition hover:bg-brand-surface disabled:cursor-not-allowed disabled:opacity-40"
                >
                  Next
                  <ChevronRight size={16} />
                </button>
              </div>
            </div>
          )}
      </section>

      {modalOpen && (
        <ProductFormModal
          key={selectedProduct?.id ?? 'new'}
          product={selectedProduct}
          categories={categories}
          brands={brands}
          isSaving={isSaving}
          onClose={closeModal}
          onSubmit={handleFormSubmit}
        />
      )}
    </div>
  );
}

export default AdminProductsPage;
