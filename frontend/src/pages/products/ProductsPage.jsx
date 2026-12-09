
import { useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link, useSearchParams } from 'react-router-dom';
import {
  Filter,
  ChevronLeft,
  ChevronRight,
  Search,
  X,
} from 'lucide-react';

import axiosClient from '../../api/axiosClient';
import ProductCard from '../../components/products/ProductCard';
import ProductFilters from '../../components/products/ProductFilters';
import CustomSelect from '../../components/ui/CustomSelect';

const emptyFilters = {
  categoryId: '',
  brandId: '',
  minPrice: '',
  maxPrice: '',
  inStock: false,
};

const sortOptions = [
  { value: 'newest-desc', label: 'Newest first' },
  { value: 'price-asc', label: 'Price: Low to High' },
  { value: 'price-desc', label: 'Price: High to Low' },
];

function LoadingGrid() {
  return (
    <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 xl:grid-cols-4">
      {Array.from({ length: 8 }).map((_, index) => (
        <div
          key={index}
          className="animate-pulse overflow-hidden rounded-xl border border-brand-border"
        >
          <div className="aspect-4/3 bg-brand-surface" />

          <div className="space-y-3 p-4">
            <div className="h-3 w-1/3 rounded bg-brand-surface" />
            <div className="h-4 w-4/5 rounded bg-brand-surface" />
            <div className="h-5 w-1/2 rounded bg-brand-surface" />
          </div>
        </div>
      ))}
    </div>
  );
}

function SortDropdown({ sortBy, sortDirection, onSort }) {
  const currentValue = `${sortBy}-${sortDirection}`;

  return (
    <div className="relative min-w-0 flex-1 sm:flex-none">
      <CustomSelect
        id="product-sort-button"
        aria-label="Sort products"
        value={currentValue}
        onChange={(event) => onSort(event.target.value)}
        className="py-3 text-sm sm:min-w-48"
        menuClassName="w-56"
      >
        {sortOptions.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </CustomSelect>
    </div>
  );
}

function ProductsPage() {
  const [searchParams, setSearchParams] = useSearchParams();

  return (
    <ProductsPageContent
      key={searchParams.toString()}
      searchParams={searchParams}
      setSearchParams={setSearchParams}
    />
  );
}

function ProductsPageContent({ searchParams, setSearchParams }) {
  const [keyword, setKeyword] = useState(
    searchParams.get('keyword') || ''
  );

  const [filters, setFilters] = useState({
    categoryId: searchParams.get('categoryId') || '',
    brandId: searchParams.get('brandId') || '',
    minPrice: searchParams.get('minPrice') || '',
    maxPrice: searchParams.get('maxPrice') || '',
    inStock: searchParams.get('inStock') === 'true',
  });

  const [mobileFiltersOpen, setMobileFiltersOpen] = useState(false);

  const page = Math.max(0, Number(searchParams.get('page') || 0));
  const sortBy = searchParams.get('sortBy') || 'newest';
  const sortDirection = searchParams.get('sortDirection') || 'desc';

  const requestParams = useMemo(() => {
    const params = {
      page,
      size: 12,
      sortBy,
      sortDirection,
    };

    const currentKeyword = searchParams.get('keyword');
    const categoryId = searchParams.get('categoryId');
    const brandId = searchParams.get('brandId');
    const minPrice = searchParams.get('minPrice');
    const maxPrice = searchParams.get('maxPrice');
    const inStock = searchParams.get('inStock');

    if (currentKeyword) params.keyword = currentKeyword;
    if (categoryId) params.categoryId = categoryId;
    if (brandId) params.brandId = brandId;
    if (minPrice) params.minPrice = minPrice;
    if (maxPrice) params.maxPrice = maxPrice;
    if (inStock === 'true') params.inStock = true;

    return params;
  }, [page, sortBy, sortDirection, searchParams]);

  const {
    data: productPage,
    isLoading,
    isError,
    refetch,
  } = useQuery({
    queryKey: ['products', requestParams],
    queryFn: async () => {
      const response = await axiosClient.get('/products/search', {
        params: requestParams,
      });

      return response.data;
    },
  });

  const { data: categories = [] } = useQuery({
    queryKey: ['categories'],
    queryFn: async () => {
      const response = await axiosClient.get('/categories');
      return response.data;
    },
    staleTime: 5 * 60 * 1000,
  });

  const { data: brands = [] } = useQuery({
    queryKey: ['brands'],
    queryFn: async () => {
      const response = await axiosClient.get('/brands');
      return response.data;
    },
    staleTime: 5 * 60 * 1000,
  });

  const products = productPage?.content || [];
  const totalPages = productPage?.totalPages || 0;
  const totalElements = productPage?.totalElements || 0;

  const updateUrl = (updates, resetPage = true) => {
    const next = new URLSearchParams(searchParams);

    Object.entries(updates).forEach(([key, value]) => {
      if (value === '' || value === false || value == null) {
        next.delete(key);
      } else {
        next.set(key, String(value));
      }
    });

    if (resetPage) {
      next.delete('page');
    }

    setSearchParams(next);
  };

  const handleSearch = (event) => {
    event.preventDefault();
    updateUrl({ keyword: keyword.trim() });
  };

  const handleApplyFilters = () => {
    updateUrl({
      categoryId: filters.categoryId,
      brandId: filters.brandId,
      minPrice: filters.minPrice,
      maxPrice: filters.maxPrice,
      inStock: filters.inStock,
    });
  };

  const handleClearFilters = () => {
    setFilters(emptyFilters);

    updateUrl({
      categoryId: '',
      brandId: '',
      minPrice: '',
      maxPrice: '',
      inStock: false,
    });
  };

  const handleSort = (value) => {
    const [nextSortBy, nextDirection] = value.split('-');

    updateUrl({
      sortBy: nextSortBy,
      sortDirection: nextDirection,
    });
  };

  const goToPage = (nextPage) => {
    const next = new URLSearchParams(searchParams);

    next.set('page', String(nextPage));
    setSearchParams(next);

    window.scrollTo({
      top: 0,
      behavior: 'smooth',
    });
  };

  const clearSearchAndFilters = () => {
    setFilters(emptyFilters);
    setKeyword('');
    setSearchParams(new URLSearchParams());
  };

  return (
    <div className="min-h-screen bg-white">
      {/* Page heading */}
      <div className="border-b border-brand-border bg-brand-surface">
        <div className="mx-auto max-w-360 px-4 py-5 sm:px-6 lg:px-8">
          <div className="mb-2 text-sm text-brand-muted">
            <Link to="/" className="hover:text-brand-orange">
              Home
            </Link>

            <span className="mx-2">/</span>

            <span className="font-medium text-brand-dark">
              Products
            </span>
          </div>

          <h1 className="text-2xl font-bold text-brand-dark sm:text-3xl">
            Explore Products
          </h1>

          <p className="mt-1 text-sm text-brand-muted">
            Find the right technology for your everyday needs.
          </p>
        </div>
      </div>

      {/* Main content */}
      <div className="mx-auto max-w-360 px-4 py-6 sm:px-6 lg:px-8 lg:py-8">
        {/* Search and controls */}
        <div className="mb-5 flex flex-col gap-3 sm:flex-row">
          <form onSubmit={handleSearch} className="flex min-w-0 flex-1">
            <div className="flex w-full min-w-0 items-center rounded-lg border border-brand-border bg-white focus-within:border-brand-orange">
              <Search
                className="ml-3 shrink-0 text-brand-muted"
                size={19}
              />

              <input
                id="productspage-search_products-1"
                name="productspage_search_products_1"
                type="search"
                autoComplete="off"
                aria-label="Search products"
                value={keyword}
                onChange={(event) => setKeyword(event.target.value)}
                placeholder="Search products..."
                className="min-w-0 flex-1 bg-transparent px-3 py-3 text-sm outline-none"
              />

              <button
                type="submit"
                className="m-1.5 shrink-0 rounded-md bg-brand-orange px-4 py-2 text-sm font-semibold text-white hover:bg-brand-orange-dark"
              >
                Search
              </button>
            </div>
          </form>

          <div className="flex min-w-0 gap-2">
            <button
              type="button"
              onClick={() => setMobileFiltersOpen(true)}
              className="flex flex-1 items-center justify-center gap-2 rounded-lg border border-brand-border px-4 py-3 text-sm font-semibold text-brand-dark lg:hidden"
            >
              <Filter size={17} />
              Filters
            </button>

            <SortDropdown
              sortBy={sortBy}
              sortDirection={sortDirection}
              onSort={handleSort}
            />
          </div>
        </div>

        {/* Products and desktop filters */}
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-[250px_minmax(0,1fr)]">
          <aside className="hidden lg:block">
            <div className="sticky top-24">
              <ProductFilters
                categories={categories}
                brands={brands}
                filters={filters}
                onChange={setFilters}
                onApply={handleApplyFilters}
                onClear={handleClearFilters}
              />
            </div>
          </aside>

          <section className="min-w-0">
            <div className="mb-5 flex items-center justify-between gap-3">
              <p className="text-sm text-brand-muted">
                {isLoading
                  ? 'Loading products...'
                  : `${totalElements} products found`}
              </p>

              {(searchParams.has('keyword') ||
                searchParams.has('categoryId') ||
                searchParams.has('brandId') ||
                searchParams.has('minPrice') ||
                searchParams.has('maxPrice') ||
                searchParams.has('inStock')) && (
                <button
                  type="button"
                  onClick={clearSearchAndFilters}
                  className="flex items-center gap-1 text-xs font-semibold text-brand-orange hover:text-brand-orange-dark"
                >
                  <X size={14} />
                  Clear search & filters
                </button>
              )}
            </div>

            {isLoading && <LoadingGrid />}

            {isError && (
              <div className="rounded-xl border border-red-200 bg-red-50 px-5 py-10 text-center">
                <p className="font-semibold text-red-700">
                  Could not load products.
                </p>

                <p className="mt-1 text-sm text-red-600">
                  Please check your connection and try again.
                </p>

                <button
                  type="button"
                  onClick={() => refetch()}
                  className="mt-4 rounded-lg bg-brand-orange px-5 py-2.5 text-sm font-semibold text-white"
                >
                  Try again
                </button>
              </div>
            )}

            {!isLoading && !isError && products.length === 0 && (
              <div className="rounded-xl border border-brand-border px-5 py-16 text-center">
                <Search
                  className="mx-auto text-brand-muted"
                  size={32}
                />

                <h2 className="mt-4 text-lg font-bold text-brand-dark">
                  No products found
                </h2>

                <p className="mt-1 text-sm text-brand-muted">
                  Try changing your search or filters.
                </p>

                <button
                  type="button"
                  onClick={clearSearchAndFilters}
                  className="mt-5 rounded-lg bg-brand-orange px-5 py-2.5 text-sm font-semibold text-white"
                >
                  Clear filters
                </button>
              </div>
            )}

            {!isLoading && !isError && products.length > 0 && (
              <>
                <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 sm:gap-4 xl:grid-cols-4">
                  {products.map((product) => (
                    <ProductCard
                      key={product.id}
                      product={product}
                    />
                  ))}
                </div>

                {totalPages > 1 && (
                  <div className="mt-8 flex flex-wrap items-center justify-center gap-2">
                    <button
                      type="button"
                      disabled={page === 0}
                      onClick={() => goToPage(page - 1)}
                      className="flex size-10 items-center justify-center rounded-lg border border-brand-border text-brand-dark transition-colors hover:border-brand-orange hover:text-brand-orange disabled:cursor-not-allowed disabled:opacity-40"
                      aria-label="Previous page"
                    >
                      <ChevronLeft size={18} />
                    </button>

                    {Array.from(
                      { length: totalPages },
                      (_, index) => index
                    )
                      .filter(
                        (pageNumber) =>
                          pageNumber === 0 ||
                          pageNumber === totalPages - 1 ||
                          Math.abs(pageNumber - page) <= 1
                      )
                      .map((pageNumber, index, visiblePages) => (
                        <span
                          key={pageNumber}
                          className="contents"
                        >
                          {index > 0 &&
                            pageNumber -
                              visiblePages[index - 1] >
                              1 && (
                              <span className="px-1 text-brand-muted">
                                ...
                              </span>
                            )}

                          <button
                            type="button"
                            onClick={() => goToPage(pageNumber)}
                            aria-label={`Go to page ${pageNumber + 1}`}
                            aria-current={
                              page === pageNumber ? 'page' : undefined
                            }
                            className={`size-10 rounded-lg border text-sm font-semibold ${
                              page === pageNumber
                                ? 'border-brand-orange bg-brand-orange text-white'
                                : 'border-brand-border text-brand-dark hover:border-brand-orange hover:text-brand-orange'
                            }`}
                          >
                            {pageNumber + 1}
                          </button>
                        </span>
                      ))}

                    <button
                      type="button"
                      disabled={page >= totalPages - 1}
                      onClick={() => goToPage(page + 1)}
                      className="flex size-10 items-center justify-center rounded-lg border border-brand-border text-brand-dark transition-colors hover:border-brand-orange hover:text-brand-orange disabled:cursor-not-allowed disabled:opacity-40"
                      aria-label="Next page"
                    >
                      <ChevronRight size={18} />
                    </button>
                  </div>
                )}
              </>
            )}
          </section>
        </div>
      </div>

      {/* Mobile filter modal */}
      {mobileFiltersOpen && (
        <div className="fixed inset-0 z-50 lg:hidden">
          {/* Backdrop */}
          <button
            type="button"
            aria-label="Close filters"
            onClick={() => setMobileFiltersOpen(false)}
            className="absolute inset-0 bg-black/50"
          />

          {/* Modal panel */}
          <div
            role="dialog"
            aria-modal="true"
            aria-labelledby="mobile-filter-title"
            className="absolute inset-y-0 right-0 flex h-full w-full max-w-md flex-col overflow-hidden bg-white shadow-xl"
          >
            <div className="min-h-0 flex-1">
              <ProductFilters
                mobile
                categories={categories}
                brands={brands}
                filters={filters}
                onChange={setFilters}
                onApply={handleApplyFilters}
                onClear={handleClearFilters}
                onClose={() => setMobileFiltersOpen(false)}
              />
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

export default ProductsPage;
