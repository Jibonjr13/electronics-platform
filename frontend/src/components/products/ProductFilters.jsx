
import { RotateCcw, SlidersHorizontal, X } from 'lucide-react';
import CustomSelect from '../ui/CustomSelect';

function flattenCategories(categories, depth = 0) {
  if (!Array.isArray(categories)) {
    return [];
  }

  return categories.flatMap((category) => [
    {
      ...category,
      depth,
    },
    ...flattenCategories(category.children ?? [], depth + 1),
  ]);
}

function ProductFilters({
  categories = [],
  brands = [],
  filters,
  onChange,
  onApply,
  onClear,
  onClose,
  mobile = false,
}) {
  const update = (key, value) => {
    onChange((previous) => ({
      ...previous,
      [key]: value,
    }));
  };

  const categoryOptions = flattenCategories(categories);

  return (
    <div
      className={
        mobile
          ? 'flex h-full min-h-0 flex-col bg-white'
          : 'rounded-xl border border-brand-border bg-white'
      }
    >
      {/* Header */}
      <div className="flex shrink-0 items-center justify-between border-b border-brand-border bg-white p-4">
        <div className="flex min-w-0 items-center gap-2 font-bold text-brand-dark">
          <SlidersHorizontal size={18} className="shrink-0" />

          <h2
            id={mobile ? 'mobile-filter-title' : undefined}
            className="truncate"
          >
            {mobile ? 'Filter products' : 'Filters'}
          </h2>
        </div>

        <div className="flex shrink-0 items-center gap-3">
          <button
            type="button"
            onClick={onClear}
            className="flex items-center gap-1 text-xs font-semibold text-brand-muted transition-colors hover:text-brand-orange"
          >
            <RotateCcw size={13} />
            Clear all
          </button>

          {mobile && (
            <button
              type="button"
              onClick={onClose}
              aria-label="Close filters"
              className="rounded-lg p-2 text-brand-dark transition-colors hover:bg-brand-surface"
            >
              <X size={20} />
            </button>
          )}
        </div>
      </div>

      {/* Scrollable filter content */}
      <div
        className={`space-y-6 p-4 ${
          mobile
            ? 'min-h-0 flex-1 overflow-y-auto overscroll-contain'
            : ''
        }`}
      >
        {/* Category */}
        <section className="min-w-0">
          <label
            htmlFor={mobile ? 'mobile-category' : 'category'}
            className="mb-2 block text-sm font-bold text-brand-dark"
          >
            Category
          </label>

          <CustomSelect
            id={mobile ? 'mobile-category' : 'category'}
            name={mobile ? 'mobile-category' : 'category'}
            aria-label="Select category"
            value={filters.categoryId ?? ''}
            onChange={(event) =>
              update('categoryId', event.target.value)
            }
            className="w-full"
            maxMenuHeight={300}
            menuClassName="max-w-[calc(100vw-16px)]"
          >
            <option value="">All categories</option>

            {categoryOptions.map((category) => (
              <option key={category.id} value={category.id}>
                {category.depth > 0
                  ? `${'— '.repeat(category.depth)}${category.name}`
                  : category.name}
              </option>
            ))}
          </CustomSelect>
        </section>

        {/* Brand */}
        <section className="min-w-0">
          <label
            htmlFor={mobile ? 'mobile-brand' : 'brand'}
            className="mb-2 block text-sm font-bold text-brand-dark"
          >
            Brand
          </label>

          <CustomSelect
            id={mobile ? 'mobile-brand' : 'brand'}
            name={mobile ? 'mobile-brand' : 'brand'}
            aria-label="Select brand"
            value={filters.brandId ?? ''}
            onChange={(event) =>
              update('brandId', event.target.value)
            }
            className="w-full"
            maxMenuHeight={300}
            menuClassName="max-w-[calc(100vw-16px)]"
          >
            <option value="">All brands</option>

            {brands.map((brand) => (
              <option key={brand.id} value={brand.id}>
                {brand.name}
              </option>
            ))}
          </CustomSelect>
        </section>

        {/* Price range */}
        <section>
          <h3 className="mb-3 text-sm font-bold text-brand-dark">
            Price range
          </h3>

          <div className="grid grid-cols-1 gap-3">
            <div className="min-w-0">
              <label
                htmlFor={mobile ? 'mobile-min-price' : 'min-price'}
                className="mb-1.5 block text-xs font-medium text-brand-muted"
              >
                Minimum price
              </label>

              <div className="flex min-w-0 items-center overflow-hidden rounded-lg border border-brand-border bg-white transition-colors focus-within:border-brand-orange focus-within:ring-2 focus-within:ring-brand-orange/10">
                <span className="shrink-0 border-r border-brand-border bg-brand-surface px-3 py-2.5 text-sm text-brand-muted">
                  ৳
                </span>

                <input
                  id={mobile ? 'mobile-min-price' : 'min-price'}
                  name={mobile ? 'mobile-min-price' : 'min-price'}
                  type="number"
                  min="0"
                  step="0.01"
                  inputMode="decimal"
                  autoComplete="off"
                  placeholder="Minimum amount"
                  value={filters.minPrice ?? ''}
                  onChange={(event) =>
                    update('minPrice', event.target.value)
                  }
                  className="w-full min-w-0 bg-transparent px-3 py-2.5 text-sm text-brand-dark outline-none placeholder:text-brand-muted"
                />
              </div>
            </div>

            <div className="min-w-0">
              <label
                htmlFor={mobile ? 'mobile-max-price' : 'max-price'}
                className="mb-1.5 block text-xs font-medium text-brand-muted"
              >
                Maximum price
              </label>

              <div className="flex min-w-0 items-center overflow-hidden rounded-lg border border-brand-border bg-white transition-colors focus-within:border-brand-orange focus-within:ring-2 focus-within:ring-brand-orange/10">
                <span className="shrink-0 border-r border-brand-border bg-brand-surface px-3 py-2.5 text-sm text-brand-muted">
                  ৳
                </span>

                <input
                  id={mobile ? 'mobile-max-price' : 'max-price'}
                  name={mobile ? 'mobile-max-price' : 'max-price'}
                  type="number"
                  min="0"
                  step="0.01"
                  inputMode="decimal"
                  autoComplete="off"
                  placeholder="Maximum amount"
                  value={filters.maxPrice ?? ''}
                  onChange={(event) =>
                    update('maxPrice', event.target.value)
                  }
                  className="w-full min-w-0 bg-transparent px-3 py-2.5 text-sm text-brand-dark outline-none placeholder:text-brand-muted"
                />
              </div>
            </div>
          </div>
        </section>

        {/* Stock availability */}
        <section>
          <label className="flex cursor-pointer items-start gap-2.5 text-sm text-brand-dark">
            <input
              id={mobile ? 'mobile-in-stock' : 'in-stock'}
              name={mobile ? 'mobile-in-stock' : 'in-stock'}
              type="checkbox"
              checked={filters.inStock ?? false}
              onChange={(event) =>
                update('inStock', event.target.checked)
              }
              className="mt-0.5 size-4 shrink-0 accent-brand-orange"
            />

            <span>Show in-stock products only</span>
          </label>
        </section>
      </div>

      {/* Fixed footer */}
      <div className="shrink-0 border-t border-brand-border bg-white p-4">
        <button
          type="button"
          onClick={() => {
            onApply();

            if (mobile) {
              onClose?.();
            }
          }}
          className="w-full rounded-lg bg-brand-orange px-4 py-3 text-sm font-bold text-white transition-colors hover:bg-brand-orange-dark focus:outline-none focus:ring-2 focus:ring-brand-orange/30 focus:ring-offset-2"
        >
          Apply filters
        </button>
      </div>
    </div>
  );
}

export default ProductFilters;
