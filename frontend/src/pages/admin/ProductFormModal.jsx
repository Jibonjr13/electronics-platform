
import { useState } from 'react';
import { X } from 'lucide-react';

const initialForm = {
  name: '',
  slug: '',
  sku: '',
  description: '',
  price: '',
  priceStatus: 'AVAILABLE',
  stockQuantity: '',
  imageUrl: '',
  categoryId: '',
  brandId: '',
  isActive: true,
};

function ProductFormModal({
  product,
  categories = [],
  brands = [],
  isSaving = false,
  onClose,
  onSubmit,
}) {
  const isEditing = Boolean(product);

  const [form, setForm] = useState(() => ({
    ...initialForm,
    ...(product
      ? {
          name: product.name ?? '',
          slug: product.slug ?? '',
          sku: product.sku ?? '',
          description: product.description ?? '',
          price: String(product.price ?? ''),
          priceStatus: product.priceStatus ?? 'AVAILABLE',
          stockQuantity: String(product.stockQuantity ?? ''),
          imageUrl: product.imageUrl ?? '',
          categoryId: product.categoryId?.toString() ?? '',
          brandId: product.brandId?.toString() ?? '',
          isActive: Boolean(product.isActive),
        }
      : {}),
  }));

  const [formError, setFormError] = useState('');

  const isTba = form.priceStatus === 'TBA';

  const updateField = (event) => {
    const { name, value, type, checked } = event.target;

    setForm((current) => {
      if (name === 'priceStatus') {
        return {
          ...current,
          priceStatus: value,
          price: value === 'TBA' ? '' : current.price,
        };
      }

      return {
        ...current,
        [name]: type === 'checkbox' ? checked : value,
      };
    });

    setFormError('');
  };

  const handleSubmit = (event) => {
    event.preventDefault();
    setFormError('');

    const priceInput = String(form.price ?? '').trim();
    const stockInput = String(form.stockQuantity ?? '').trim();

    let price = null;

    if (!isTba) {
      price = Number(priceInput);

      if (
        !priceInput ||
        !Number.isFinite(price) ||
        price < 0
      ) {
        setFormError('Enter a valid non-negative price.');
        return;
      }

      if (!/^\d{1,10}(\.\d{1,2})?$/.test(priceInput)) {
        setFormError(
          'Price must have up to 10 integer digits and 2 decimal places.',
        );
        return;
      }
    }

    const stockQuantity = Number(stockInput);

    if (
      !stockInput ||
      !/^\d+$/.test(stockInput) ||
      !Number.isSafeInteger(stockQuantity) ||
      stockQuantity < 0
    ) {
      setFormError(
        'Stock quantity must be a non-negative integer.',
      );
      return;
    }

    if (
      !form.name.trim() ||
      !form.slug.trim() ||
      !form.sku.trim()
    ) {
      setFormError(
        'Product name, slug and SKU are required.',
      );
      return;
    }

    if (!form.categoryId || !form.brandId) {
      setFormError(
        'Select both a category and a brand.',
      );
      return;
    }

    const payload = {
      name: form.name.trim(),
      slug: form.slug.trim(),
      sku: form.sku.trim(),
      description: form.description.trim(),
      priceStatus: form.priceStatus,
      price: isTba ? null : price,
      stockQuantity,
      imageUrl: form.imageUrl.trim() || null,
      categoryId: Number(form.categoryId),
      brandId: Number(form.brandId),
    };

    if (isEditing) {
      payload.isActive = form.isActive;
    }

    onSubmit(payload);
  };

  const inputClass =
    'w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none transition focus:border-brand-orange disabled:cursor-not-allowed disabled:bg-brand-surface disabled:text-brand-muted';

  const labelClass =
    'mb-1.5 block text-sm font-semibold text-brand-dark';

  return (
    <div className="fixed inset-0 z-70 flex items-center justify-center bg-black/50 p-3 sm:p-5">
      <section
        role="dialog"
        aria-modal="true"
        aria-labelledby="product-form-title"
        className="flex max-h-[92vh] w-full max-w-3xl flex-col overflow-hidden rounded-xl bg-white shadow-xl"
      >
        <header className="flex items-center justify-between border-b border-brand-border px-5 py-4 sm:px-6">
          <div>
            <h2
              id="product-form-title"
              className="text-lg font-bold text-brand-dark"
            >
              {isEditing ? 'Edit product' : 'Add new product'}
            </h2>

            <p className="mt-1 text-xs text-brand-muted">
              Enter the product information below.
            </p>
          </div>

          <button
            type="button"
            onClick={onClose}
            disabled={isSaving}
            aria-label="Close product form"
            className="rounded-lg p-2 text-brand-muted transition hover:bg-brand-surface hover:text-brand-dark disabled:opacity-50"
          >
            <X size={20} />
          </button>
        </header>

        <form
          onSubmit={handleSubmit}
          autoComplete="off"
          className="overflow-y-auto"
        >
          <div className="grid gap-5 p-5 sm:grid-cols-2 sm:p-6">
            {/* Product name */}
            <div className="sm:col-span-2">
              <label
                htmlFor="product-name"
                className={labelClass}
              >
                Product name *
              </label>

              <input
                id="product-name"
                name="name"
                type="text"
                autoComplete="off"
                value={form.name ?? ''}
                onChange={updateField}
                maxLength={200}
                required
                className={inputClass}
                placeholder="e.g. ASUS VivoBook 15"
              />
            </div>

            {/* Slug */}
            <div>
              <label
                htmlFor="product-slug"
                className={labelClass}
              >
                Slug *
              </label>

              <input
                id="product-slug"
                name="slug"
                type="text"
                autoComplete="off"
                value={form.slug ?? ''}
                onChange={updateField}
                maxLength={220}
                required
                className={inputClass}
                placeholder="asus-vivobook-15"
              />
            </div>

            {/* SKU */}
            <div>
              <label
                htmlFor="product-sku"
                className={labelClass}
              >
                SKU *
              </label>

              <input
                id="product-sku"
                name="sku"
                type="text"
                autoComplete="off"
                value={form.sku ?? ''}
                onChange={updateField}
                maxLength={100}
                required
                className={inputClass}
                placeholder="ASUS-VB15-001"
              />
            </div>

            {/* Price Status */}
            <div>
              <label
                htmlFor="product-price-status"
                className={labelClass}
              >
                Price status *
              </label>

              <select
                id="product-price-status"
                name="priceStatus"
                autoComplete="off"
                value={form.priceStatus ?? ''}
                onChange={updateField}
                required
                className={inputClass}
              >
                <option value="AVAILABLE">
                  Price Available
                </option>

                <option value="TBA">
                  To Be Announced (TBA)
                </option>
              </select>
            </div>

            {/* Price */}
            <div>
              <label
                htmlFor="product-price"
                className={labelClass}
              >
                Price (BDT) {isTba ? '' : '*'}
              </label>

              <input
                id="product-price"
                name="price"
                type="number"
                autoComplete="off"
                min="0"
                max="9999999999.99"
                step="0.01"
                value={form.price ?? ''}
                onChange={updateField}
                required={!isTba}
                disabled={isTba}
                className={inputClass}
                placeholder={
                  isTba ? 'Price not announced' : '70000.00'
                }
              />

              <p className="mt-1.5 text-xs text-brand-muted">
                {isTba
                  ? 'No price will be stored until the price is announced.'
                  : 'Enter the product price in Bangladeshi Taka.'}
              </p>
            </div>

            {/* Stock */}
            <div>
              <label
                htmlFor="product-stock"
                className={labelClass}
              >
                Stock quantity *
              </label>

              <input
                id="product-stock"
                name="stockQuantity"
                type="number"
                autoComplete="off"
                min="0"
                step="1"
                value={form.stockQuantity ?? ''}
                onChange={updateField}
                required
                className={inputClass}
                placeholder="15"
              />
            </div>

            {/* Category */}
            <div>
              <label
                htmlFor="product-category"
                className={labelClass}
              >
                Category *
              </label>

              <select
                id="product-category"
                name="categoryId"
                autoComplete="off"
                value={form.categoryId ?? ''}
                onChange={updateField}
                required
                className={inputClass}
              >
                <option value="">Select category</option>

                {categories.map((category) => (
                  <option
                    key={category.id}
                    value={category.id}
                  >
                    {category.name}
                  </option>
                ))}
              </select>
            </div>

            {/* Brand */}
            <div>
              <label
                htmlFor="product-brand"
                className={labelClass}
              >
                Brand *
              </label>

              <select
                id="product-brand"
                name="brandId"
                autoComplete="off"
                value={form.brandId ?? ''}
                onChange={updateField}
                required
                className={inputClass}
              >
                <option value="">Select brand</option>

                {brands.map((brand) => (
                  <option
                    key={brand.id}
                    value={brand.id}
                  >
                    {brand.name}
                  </option>
                ))}
              </select>
            </div>

            {/* Image URL */}
            <div className="sm:col-span-2">
              <label
                htmlFor="product-image"
                className={labelClass}
              >
                Primary image URL
              </label>

              <input
                id="product-image"
                name="imageUrl"
                type="url"
                autoComplete="off"
                maxLength={500}
                value={form.imageUrl ?? ''}
                onChange={updateField}
                className={inputClass}
                placeholder="https://example.com/product-image.jpg"
              />

              <p className="mt-1.5 text-xs text-brand-muted">
                This URL is synchronized with the product's primary gallery image.
              </p>
            </div>

            {/* Description */}
            <div className="sm:col-span-2">
              <label
                htmlFor="product-description"
                className={labelClass}
              >
                Description
              </label>

              <textarea
                id="product-description"
                name="description"
                autoComplete="off"
                rows={4}
                value={form.description ?? ''}
                onChange={updateField}
                className={inputClass}
                placeholder="Describe the product..."
              />
            </div>

            {/* Active status */}
            {isEditing && (
              <div className="sm:col-span-2">
                <label
                  htmlFor="product-is-active"
                  className="flex cursor-pointer items-center gap-3 rounded-lg border border-brand-border p-3"
                >
                  <input
                    id="product-is-active"
                    type="checkbox"
                    name="isActive"
                    autoComplete="off"
                    checked={form.isActive ?? false}
                    onChange={updateField}
                    className="size-4 accent-brand-orange"
                  />

                  <span>
                    <span className="block text-sm font-semibold text-brand-dark">
                      Active product
                    </span>

                    <span className="mt-0.5 block text-xs text-brand-muted">
                      Inactive products are not visible in the public catalog.
                    </span>
                  </span>
                </label>
              </div>
            )}

            {/* Validation error */}
            {formError && (
              <p
                role="alert"
                className="rounded-lg border border-red-200 bg-red-50 px-3 py-2.5 text-sm text-red-700 sm:col-span-2"
              >
                {formError}
              </p>
            )}
          </div>

          <footer className="flex flex-col-reverse gap-3 border-t border-brand-border bg-brand-surface/50 px-5 py-4 sm:flex-row sm:justify-end sm:px-6">
            <button
              type="button"
              onClick={onClose}
              disabled={isSaving}
              className="rounded-lg border border-brand-border bg-white px-5 py-2.5 text-sm font-semibold text-brand-dark transition hover:bg-brand-surface disabled:opacity-50"
            >
              Cancel
            </button>

            <button
              type="submit"
              disabled={isSaving}
              className="rounded-lg bg-brand-orange px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-60"
            >
              {isSaving
                ? 'Saving...'
                : isEditing
                  ? 'Save changes'
                  : 'Create product'}
            </button>
          </footer>
        </form>
      </section>
    </div>
  );
}

export default ProductFormModal;
