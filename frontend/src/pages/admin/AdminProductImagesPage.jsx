import { useFeedback } from '../../components/feedback/FeedbackProvider';
import CustomSelect from '../../components/ui/CustomSelect';

import { useMemo, useState } from 'react';
import {
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query';
import {
  ArrowDown,
  ArrowUp,
  ImagePlus,
  LoaderCircle,
  Pencil,
  Plus,
  Star,
  Trash2,
  X,
} from 'lucide-react';

import axiosClient from '../../api/axiosClient';
import {
  createProductImage,
  deleteProductImage,
  getAdminProductImages,
  reorderProductImages,
  setPrimaryProductImage,
  updateProductImage,
} from '../../api/adminProductImageApi';

const EMPTY_IMAGES = Object.freeze([]);
const EMPTY_PRODUCTS = Object.freeze([]);

const emptyForm = {
  imageUrl: '',
  altText: '',
  displayOrder: 0,
  isPrimary: false,
};

function getErrorMessage(error) {
  return getApiErrorMessage(error, 'We could not complete that action. Please try again.');
}

function ProductImageForm({ image, saving, onClose, onSubmit }) {
  const [form, setForm] = useState(() => ({
    ...emptyForm,
    ...(image
      ? {
          imageUrl: image.imageUrl || '',
          altText: image.altText || '',
          displayOrder: image.displayOrder ?? 0,
          isPrimary: Boolean(image.isPrimary),
        }
      : {}),
  }));

  const updateField = (field, value) => {
    setForm((current) => ({
      ...current,
      [field]: value,
    }));
  };

  const handleSubmit = (event) => {
    event.preventDefault();

    const payload = {
      imageUrl: form.imageUrl.trim(),
      altText: form.altText.trim() || null,
      displayOrder: Number(form.displayOrder),
    };

    if (!image) {
      payload.isPrimary = form.isPrimary;
    }

    onSubmit(payload);
  };

  return (
    <div className="fixed inset-0 z-70 flex items-center justify-center bg-black/50 p-4">
      <div className="max-h-[90vh] w-full max-w-xl overflow-y-auto rounded-2xl bg-white shadow-2xl">
        <div className="flex items-center justify-between border-b border-brand-border px-6 py-5">
          <div>
            <h2 className="text-lg font-bold text-brand-dark">
              {image ? 'Edit product image' : 'Add product image'}
            </h2>
            <p className="mt-1 text-sm text-brand-muted">
              Configure the image URL and display settings.
            </p>
          </div>

          <button
            type="button"
            onClick={onClose}
            disabled={saving}
            aria-label="Close modal"
            className="rounded-lg p-2 text-brand-muted hover:bg-brand-surface"
          >
            <X size={20} />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-5 p-6">
          <div>
            <label
              htmlFor="product-image-url"
              className="mb-2 block text-sm font-semibold text-brand-dark"
            >
              Image URL <span className="text-red-500">*</span>
            </label>

            <input
              id="product-image-url"
              name="imageUrl"
              type="url"
              autoComplete="url"
              required
              maxLength={500}
              value={form.imageUrl ?? ''}
              onChange={(event) =>
                updateField('imageUrl', event.target.value)
              }
              placeholder="https://example.com/product-image.jpg"
              className="w-full rounded-lg border border-brand-border px-3 py-3 text-sm outline-none transition focus:border-brand-orange focus:ring-2 focus:ring-orange-100"
            />
          </div>

          <div>
            <label
              htmlFor="product-image-alt-text"
              className="mb-2 block text-sm font-semibold text-brand-dark"
            >
              Alt text
            </label>

            <input
              id="product-image-alt-text"
              name="altText"
              type="text"
              autoComplete="off"
              maxLength={255}
              value={form.altText ?? ''}
              onChange={(event) =>
                updateField('altText', event.target.value)
              }
              placeholder="Describe the product image"
              className="w-full rounded-lg border border-brand-border px-3 py-3 text-sm outline-none transition focus:border-brand-orange focus:ring-2 focus:ring-orange-100"
            />
          </div>

          <div>
            <label
              htmlFor="product-image-display-order"
              className="mb-2 block text-sm font-semibold text-brand-dark"
            >
              Display order
            </label>

            <input
              id="product-image-display-order"
              name="displayOrder"
              type="number"
              autoComplete="off"
              min="0"
              step="1"
              required
              value={form.displayOrder ?? ''}
              onChange={(event) =>
                updateField('displayOrder', event.target.value)
              }
              className="w-full rounded-lg border border-brand-border px-3 py-3 text-sm outline-none focus:border-brand-orange focus:ring-2 focus:ring-orange-100"
            />
          </div>

          {!image && (
            <label
              htmlFor="product-image-primary"
              className="flex cursor-pointer items-center gap-3 rounded-lg border border-brand-border p-4"
            >
              <input
                id="product-image-primary"
                name="isPrimary"
                type="checkbox"
                checked={form.isPrimary ?? false}
                onChange={(event) =>
                  updateField('isPrimary', event.target.checked)
                }
                className="size-4 accent-orange-600"
              />

              <span className="text-sm font-medium text-brand-dark">
                Set as primary image
              </span>
            </label>
          )}

          <div className="flex justify-end gap-3 border-t border-brand-border pt-5">
            <button
              type="button"
              onClick={onClose}
              disabled={saving}
              className="rounded-lg border border-brand-border px-5 py-2.5 text-sm font-semibold text-brand-muted hover:bg-brand-surface disabled:opacity-50"
            >
              Cancel
            </button>

            <button
              type="submit"
              disabled={saving}
              className="inline-flex items-center gap-2 rounded-lg bg-brand-orange px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-orange-dark disabled:opacity-60"
            >
              {saving && <LoaderCircle size={16} className="animate-spin" />}
              {image ? 'Save changes' : 'Add image'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

function AdminProductImagesPage() {
  const { confirm } = useFeedback();
  const queryClient = useQueryClient();

  const [selectedProductId, setSelectedProductId] = useState('');
  const [search, setSearch] = useState('');
  const [editingImage, setEditingImage] = useState(null);
  const [formOpen, setFormOpen] = useState(false);
  const [orderState, setOrderState] = useState(null);
  const [notice, setNotice] = useState(null);

  const productsQuery = useQuery({
    queryKey: ['admin-products'],
    queryFn: async () => {
      const { data } = await axiosClient.get('/products/admin');
      return Array.isArray(data) ? data : [];
    },
  });

  const products = productsQuery.data ?? EMPTY_PRODUCTS;

  const filteredProducts = useMemo(() => {
    const keyword = search.trim().toLowerCase();

    if (!keyword) return products;

    return products.filter((product) =>
      [
        product.name,
        product.sku,
        product.slug,
        product.brandName,
      ]
        .filter(Boolean)
        .some((value) => value.toLowerCase().includes(keyword)),
    );
  }, [products, search]);

  const selectedProduct = products.find(
    (product) => String(product.id) === String(selectedProductId),
  );

  const imagesQuery = useQuery({
    queryKey: ['admin-product-images', selectedProductId],
    queryFn: () => getAdminProductImages(selectedProductId),
    enabled: Boolean(selectedProductId),
  });

  const images = imagesQuery.data ?? EMPTY_IMAGES;

  const orderedImages = useMemo(() => {
    if (!orderState || orderState.productId !== selectedProductId) {
      return images;
    }

    const imageById = new Map(
      images.map((image) => [image.id, image]),
    );

    const orderedIdSet = new Set(orderState.ids);

    return [
      ...orderState.ids
        .map((id) => imageById.get(id))
        .filter(Boolean),
      ...images.filter((image) => !orderedIdSet.has(image.id)),
    ].map((image, index) => ({
      ...image,
      displayOrder: index,
    }));
  }, [images, orderState, selectedProductId]);

  const invalidateImages = async () => {
    setOrderState(null);

    await Promise.all([
      queryClient.invalidateQueries({
        queryKey: ['admin-product-images', selectedProductId],
      }),
      queryClient.invalidateQueries({
        queryKey: ['admin-products'],
      }),
      queryClient.invalidateQueries({
        queryKey: ['products'],
      }),
    ]);
  };

  const createMutation = useMutation({
    mutationFn: (payload) =>
      createProductImage(selectedProductId, payload),
    onSuccess: async () => {
      setFormOpen(false);
      setNotice({ type: 'success', text: 'Image added successfully.' });
      await invalidateImages();
    },
    onError: (error) => {
      setNotice({ type: 'error', text: getErrorMessage(error) });
    },
  });

  const updateMutation = useMutation({
    mutationFn: ({ imageId, payload }) =>
      updateProductImage(selectedProductId, imageId, payload),
    onSuccess: async () => {
      setFormOpen(false);
      setEditingImage(null);
      setNotice({ type: 'success', text: 'Image updated successfully.' });
      await invalidateImages();
    },
    onError: (error) => {
      setNotice({ type: 'error', text: getErrorMessage(error) });
    },
  });

  const primaryMutation = useMutation({
    mutationFn: (imageId) =>
      setPrimaryProductImage(selectedProductId, imageId),
    onSuccess: async () => {
      setNotice({ type: 'success', text: 'Primary image updated.' });
      await invalidateImages();
    },
    onError: (error) => {
      setNotice({ type: 'error', text: getErrorMessage(error) });
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (imageId) =>
      deleteProductImage(selectedProductId, imageId),
    onSuccess: async () => {
      setNotice({ type: 'success', text: 'Image deleted successfully.' });
      await invalidateImages();
    },
    onError: (error) => {
      setNotice({ type: 'error', text: getErrorMessage(error) });
    },
  });

  const reorderMutation = useMutation({
    mutationFn: () =>
      reorderProductImages(
        selectedProductId,
        orderedImages.map((image) => image.id),
      ),
    onSuccess: async () => {
      setNotice({ type: 'success', text: 'Image order saved.' });
      await invalidateImages();
    },
    onError: (error) => {
      setNotice({ type: 'error', text: getErrorMessage(error) });
    },
  });

  const moveImage = (index, direction) => {
    const targetIndex = index + direction;

    if (targetIndex < 0 || targetIndex >= orderedImages.length) {
      return;
    }

    const next = [...orderedImages];

    [next[index], next[targetIndex]] = [
      next[targetIndex],
      next[index],
    ];

    setOrderState({
      productId: selectedProductId,
      ids: next.map((image) => image.id),
    });
  };

  const orderChanged = orderedImages.some(
    (image, index) => image.id !== images[index]?.id,
  );

  const openCreateForm = () => {
    setEditingImage(null);
    setFormOpen(true);
  };

  const openEditForm = (image) => {
    setEditingImage(image);
    setFormOpen(true);
  };

  const closeForm = () => {
    if (createMutation.isPending || updateMutation.isPending) return;

    setFormOpen(false);
    setEditingImage(null);
  };

  const handleFormSubmit = (payload) => {
    if (editingImage) {
      updateMutation.mutate({
        imageId: editingImage.id,
        payload,
      });
    } else {
      createMutation.mutate(payload);
    }
  };

  const handleDelete = (image) => {
    confirm({
      title: 'Delete this product image?',
      message: 'This action cannot be undone.',
      confirmLabel: 'Delete image',
      destructive: true,
    }).then((confirmed) => {
      if (confirmed) deleteMutation.mutate(image.id);
    });
  };

  const handleProductChange = (value) => {
    setSelectedProductId(value);
    setNotice(null);
    setFormOpen(false);
    setEditingImage(null);
    setOrderState(null);
  };

  const isSaving =
    createMutation.isPending || updateMutation.isPending;

  return (
    <div className="space-y-7">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="text-xs font-bold uppercase tracking-[0.16em] text-brand-orange">
            Catalog management
          </p>

          <h1 className="mt-2 text-2xl font-bold tracking-tight text-brand-dark sm:text-3xl">
            Product Images
          </h1>

          <p className="mt-2 max-w-2xl text-sm text-brand-muted">
            Manage product galleries, primary images and display order.
          </p>
        </div>

        <button
          type="button"
          onClick={openCreateForm}
          disabled={!selectedProductId}
          className="inline-flex items-center justify-center gap-2 rounded-lg bg-brand-orange px-4 py-3 text-sm font-semibold text-white transition hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-50"
        >
          <Plus size={18} />
          Add image
        </button>
      </div>

      {notice && (
        <div
          role="status"
          className={`flex items-start justify-between gap-3 rounded-lg border px-4 py-3 text-sm ${
            notice.type === 'success'
              ? 'border-green-200 bg-green-50 text-green-800'
              : 'border-red-200 bg-red-50 text-red-700'
          }`}
        >
          <p>{notice.text}</p>

          <button
            type="button"
            onClick={() => setNotice(null)}
            aria-label="Dismiss message"
          >
            <X size={17} />
          </button>
        </div>
      )}

      <section className="rounded-xl border border-brand-border bg-white p-5 shadow-sm sm:p-6">
        <div className="grid gap-4 md:grid-cols-[1fr_1.5fr]">
          <div>
            <label
              htmlFor="admin-product-images-search"
              className="mb-2 block text-sm font-semibold text-brand-dark"
            >
              Search products
            </label>

            <input
              id="admin-product-images-search"
              name="productSearch"
              type="search"
              autoComplete="on"
              value={search ?? ''}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Name, SKU or brand"
              className="w-full rounded-lg border border-brand-border px-3 py-3 text-sm outline-none focus:border-brand-orange focus:ring-2 focus:ring-orange-100"
            />
          </div>

          <div>
            <label
              htmlFor="admin-product-images-product"
              className="mb-2 block text-sm font-semibold text-brand-dark"
            >
              Select product <span className="text-red-500">*</span>
            </label>

            <CustomSelect
              id="admin-product-images-product"
              name="selectedProductId"
              autoComplete="off"
              value={selectedProductId ?? ''}
              onChange={(event) => handleProductChange(event.target.value)}
              disabled={productsQuery.isLoading || productsQuery.isError}
              className="w-full rounded-lg border border-brand-border bg-white px-3 py-3 text-sm outline-none focus:border-brand-orange focus:ring-2 focus:ring-orange-100 disabled:opacity-60"
            >
              <option value="">Choose a product</option>

              {filteredProducts.map((product) => (
                <option key={product.id} value={product.id}>
                  {product.name} — {product.sku}
                  {!product.isActive ? ' (Inactive)' : ''}
                </option>
              ))}
            </CustomSelect>

            {productsQuery.isError && (
              <p className="mt-2 text-xs text-red-600">
                {getErrorMessage(productsQuery.error)}
              </p>
            )}

            {!productsQuery.isLoading &&
              !productsQuery.isError &&
              products.length === 0 && (
                <p className="mt-2 text-xs text-brand-muted">
                  No products found.
                </p>
              )}
          </div>
        </div>

        {productsQuery.isLoading && (
          <p className="mt-4 flex items-center gap-2 text-sm text-brand-muted">
            <LoaderCircle size={16} className="animate-spin" />
            Loading products...
          </p>
        )}

        {selectedProduct && (
          <div className="mt-5 flex flex-wrap items-center gap-x-5 gap-y-2 border-t border-brand-border pt-4 text-sm">
            <span className="font-semibold text-brand-dark">
              {selectedProduct.name}
            </span>

            <span className="text-brand-muted">
              SKU: {selectedProduct.sku}
            </span>

            <span className="text-brand-muted">
              {images.length} image{images.length === 1 ? '' : 's'}
            </span>

            <span
              className={
                selectedProduct.isActive
                  ? 'font-semibold text-green-700'
                  : 'font-semibold text-brand-muted'
              }
            >
              {selectedProduct.isActive ? 'Active product' : 'Inactive product'}
            </span>
          </div>
        )}
      </section>

      {!selectedProductId ? (
        <div className="rounded-xl border border-dashed border-brand-border bg-white px-6 py-16 text-center">
          <ImagePlus size={34} className="mx-auto text-brand-muted" />
          <h2 className="mt-4 text-base font-bold text-brand-dark">
            Select a product to manage its images
          </h2>
          <p className="mt-2 text-sm text-brand-muted">
            Choose a product above to view and manage its image gallery.
          </p>
        </div>
      ) : imagesQuery.isLoading ? (
        <div className="flex items-center justify-center gap-3 rounded-xl border border-brand-border bg-white py-16 text-sm text-brand-muted">
          <LoaderCircle size={20} className="animate-spin" />
          Loading product images...
        </div>
      ) : imagesQuery.isError ? (
        <div className="rounded-xl border border-red-200 bg-red-50 p-5 text-sm text-red-700">
          {getErrorMessage(imagesQuery.error)}
        </div>
      ) : images.length === 0 ? (
        <div className="rounded-xl border border-dashed border-brand-border bg-white px-6 py-16 text-center">
          <ImagePlus size={34} className="mx-auto text-brand-muted" />
          <h2 className="mt-4 text-base font-bold text-brand-dark">
            No images added yet
          </h2>
          <p className="mt-2 text-sm text-brand-muted">
            Add images to build this product's gallery.
          </p>
          <button
            type="button"
            onClick={openCreateForm}
            className="mt-5 inline-flex items-center gap-2 rounded-lg bg-brand-orange px-4 py-2.5 text-sm font-semibold text-white hover:bg-brand-orange-dark"
          >
            <Plus size={17} />
            Add first image
          </button>
        </div>
      ) : (
        <section className="space-y-4">
          <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
            <div>
              <h2 className="font-bold text-brand-dark">Image gallery</h2>
              <p className="mt-1 text-xs text-brand-muted">
                Use the arrows to arrange images, then save the new order.
              </p>
            </div>

            <button
              type="button"
              onClick={() => reorderMutation.mutate()}
              disabled={!orderChanged || reorderMutation.isPending}
              className="inline-flex items-center justify-center gap-2 rounded-lg border border-brand-border bg-white px-4 py-2.5 text-sm font-semibold text-brand-dark hover:bg-brand-surface disabled:cursor-not-allowed disabled:opacity-50"
            >
              {reorderMutation.isPending && (
                <LoaderCircle size={16} className="animate-spin" />
              )}
              Save image order
            </button>
          </div>

          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {orderedImages.map((image, index) => (
              <article
                key={image.id}
                className="overflow-hidden rounded-xl border border-brand-border bg-white shadow-sm"
              >
                <div className="relative flex aspect-4/3 items-center justify-center bg-brand-surface">
                  <img
                    width={400}
                    height={300}
                    src={image.imageUrl}
                    alt={image.altText || selectedProduct?.name || 'Product image'}
                    loading="lazy"
                    decoding="async"
                    className="h-full w-full object-contain p-4"
                    onError={(event) => {
                      event.currentTarget.style.display = 'none';
                    }}
                  />

                  {image.isPrimary && (
                    <span className="absolute left-3 top-3 inline-flex items-center gap-1.5 rounded-full bg-orange-100 px-3 py-1.5 text-xs font-bold text-orange-800">
                      <Star size={13} fill="currentColor" />
                      Primary
                    </span>
                  )}

                  <span className="absolute bottom-3 right-3 rounded-md bg-black/65 px-2 py-1 text-xs font-semibold text-white">
                    Order {image.displayOrder}
                  </span>
                </div>

                <div className="space-y-3 p-4">
                  <p className="min-h-5 truncate text-sm font-medium text-brand-dark">
                    {image.altText || 'No alt text'}
                  </p>

                  <p
                    className="truncate text-xs text-brand-muted"
                    title={image.imageUrl}
                  >
                    {image.imageUrl}
                  </p>

                  <div className="flex flex-wrap items-center justify-between gap-2 border-t border-brand-border pt-3">
                    <div className="flex items-center gap-1">
                      <button
                        type="button"
                        onClick={() => moveImage(index, -1)}
                        disabled={index === 0 || reorderMutation.isPending}
                        aria-label="Move image up"
                        title="Move up"
                        className="rounded-lg border border-brand-border p-2 text-brand-muted hover:bg-brand-surface disabled:opacity-30"
                      >
                        <ArrowUp size={16} />
                      </button>

                      <button
                        type="button"
                        onClick={() => moveImage(index, 1)}
                        disabled={
                          index === orderedImages.length - 1 ||
                          reorderMutation.isPending
                        }
                        aria-label="Move image down"
                        title="Move down"
                        className="rounded-lg border border-brand-border p-2 text-brand-muted hover:bg-brand-surface disabled:opacity-30"
                      >
                        <ArrowDown size={16} />
                      </button>
                    </div>

                    <div className="flex items-center gap-1">
                      {!image.isPrimary && (
                        <button
                          type="button"
                          onClick={() => primaryMutation.mutate(image.id)}
                          disabled={primaryMutation.isPending}
                          title="Set as primary"
                          aria-label="Set as primary image"
                          className="rounded-lg p-2 text-brand-muted hover:bg-orange-50 hover:text-brand-orange disabled:opacity-50"
                        >
                          <Star size={17} />
                        </button>
                      )}

                      <button
                        type="button"
                        onClick={() => openEditForm(image)}
                        title="Edit image"
                        aria-label="Edit image"
                        className="rounded-lg p-2 text-brand-muted hover:bg-blue-50 hover:text-blue-700"
                      >
                        <Pencil size={17} />
                      </button>

                      <button
                        type="button"
                        onClick={() => handleDelete(image)}
                        disabled={deleteMutation.isPending}
                        title="Delete image"
                        aria-label="Delete image"
                        className="rounded-lg p-2 text-brand-muted hover:bg-red-50 hover:text-red-600 disabled:opacity-50"
                      >
                        <Trash2 size={17} />
                      </button>
                    </div>
                  </div>
                </div>
              </article>
            ))}
          </div>
        </section>
      )}

      {formOpen && (
        <ProductImageForm
          key={editingImage?.id ?? 'new'}
          image={editingImage}
          saving={isSaving}
          onClose={closeForm}
          onSubmit={handleFormSubmit}
        />
      )}
    </div>
  );
}

export default AdminProductImagesPage;
