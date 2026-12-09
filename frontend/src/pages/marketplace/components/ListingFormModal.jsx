
import { useEffect, useState } from 'react';

import { LoaderCircle, X, MapPin } from 'lucide-react';

import MapPinSelector from '../../../components/MapPinSelector';

import { uploadMarketplaceImage } from '../../../api/marketplaceApi';

const initialForm = {
  categoryId: '',
  title: '',
  description: '',
  price: '',
  condition: 'USED',
  imageFiles: [],
  city: '',
  district: '',
  division: '',
  latitude: '',
  longitude: '',
  imageUrl: '',
};

function ListingFormModal({ categories, listing, onClose, onSubmit, isPending }) {
  const [form, setForm] = useState(() =>
    listing
      ? {
          categoryId: String(
            categories.find((item) => item.slug === listing.categorySlug)?.id || ''
          ),
          title: listing.title || '',
          description: listing.description || '',
          price: String(listing.price ?? ''),
          condition: listing.condition || 'USED',
          imageFiles: [],
          city: listing.city || '',
          district: listing.district || '',
          division: listing.division || '',
          latitude: listing.latitude ?? '',
          longitude: listing.longitude ?? '',
          imageUrl: listing.imageUrl || '',
        }
      : initialForm
  );

  const [error, setError] = useState('');

  useEffect(() => {
    if (!listing || !categories.length) return;

    const categoryId = categories.find(
      (item) => item.slug === listing.categorySlug
    )?.id;

    if (categoryId) {
      setForm((current) =>
        current.categoryId
          ? current
          : { ...current, categoryId: String(categoryId) }
      );
    }
  }, [categories, listing]);

  const update = (field, value) => {
    setForm((current) => ({ ...current, [field]: value }));
  };

  const submit = async (event) => {
    event.preventDefault();
    setError('');

    if (
      !form.categoryId ||
      !form.title.trim() ||
      !form.description.trim() ||
      !form.price ||
      !form.city.trim() ||
      !form.district.trim()
    ) {
      setError('Please complete all required fields.');
      return;
    }

    if (
      (form.latitude && !form.longitude) ||
      (!form.latitude && form.longitude)
    ) {
      setError('Enter both latitude and longitude, or leave both empty.');
      return;
    }

    if (
      !Number.isFinite(Number(form.price)) ||
      Number(form.price) <= 0
    ) {
      setError('Enter a valid price greater than zero.');
      return;
    }

    if (
      form.latitude &&
      (!Number.isFinite(Number(form.latitude)) ||
        Number(form.latitude) < -90 ||
        Number(form.latitude) > 90)
    ) {
      setError('Enter a valid latitude between -90 and 90.');
      return;
    }

    if (
      form.longitude &&
      (!Number.isFinite(Number(form.longitude)) ||
        Number(form.longitude) < -180 ||
        Number(form.longitude) > 180)
    ) {
      setError('Enter a valid longitude between -180 and 180.');
      return;
    }

    if (form.imageFiles.some((file) => file.size > 5 * 1024 * 1024)) {
      setError('Each image must be 5 MB or smaller.');
      return;
    }

    if (form.imageFiles.length > 10) {
      setError('You can upload up to 10 images.');
      return;
    }

    try {
      const uploaded = form.imageFiles.length
        ? await Promise.all(form.imageFiles.map(uploadMarketplaceImage))
        : [];

      const imageUrls = uploaded.length
        ? uploaded.map((item) => item.url)
        : listing?.imageUrls?.length
          ? listing.imageUrls
          : form.imageUrl
            ? [form.imageUrl]
            : [];

      const fields = { ...form };
      delete fields.imageFiles;

      await onSubmit({
        ...fields,
        latitude: form.latitude === '' ? null : Number(form.latitude),
        longitude: form.longitude === '' ? null : Number(form.longitude),
        imageUrl: imageUrls[0] || '',
        imageUrls,
        categoryId: Number(form.categoryId),
        price: Number(form.price),
      });
    } catch (requestError) {
      setError(
        requestError.response?.data?.detail ||
          requestError.response?.data?.message ||
          'Could not save this listing. Please try again.'
      );
    }
  };

  return (
    <div
      className="fixed inset-0 z-1300 flex items-center justify-center bg-black/55 p-3 sm:p-6"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <section
        role="dialog"
        aria-modal="true"
        aria-labelledby="marketplace-form-title"
        className="max-h-[94dvh] w-full max-w-2xl overflow-y-auto rounded-2xl bg-white text-[#1c1e21] shadow-2xl"
      >
        <header className="sticky top-0 z-10000 flex items-center justify-between border-b border-[#e4e6eb] bg-white px-5 py-4">
          <div>
            <h2 id="marketplace-form-title" className="text-xl font-bold">
              {listing ? 'Edit listing' : 'Create a listing'}
            </h2>
            <p className="mt-0.5 text-sm text-[#65676b]">
              {listing
                ? 'Update your listing details'
                : 'Add an item for people to discover'}
            </p>
          </div>

          <button
            type="button"
            onClick={onClose}
            aria-label="Close"
            className="rounded-full bg-[#f0f2f5] p-2"
          >
            <X size={19} />
          </button>
        </header>

        <form onSubmit={submit} className="space-y-4 p-5">
          <div className="grid gap-4 sm:grid-cols-2">
            <label className="text-sm font-semibold">
              Category *
              <select
                id="marketplace-category"
                name="categoryId"
                value={form.categoryId}
                onChange={(event) => update('categoryId', event.target.value)}
                required
                className="mt-1.5 h-11 w-full rounded-lg border border-[#ccd0d5] bg-white px-3 font-normal"
              >
                <option value="">Choose a category</option>
                {categories.map((category) => (
                  <option key={category.id} value={category.id}>
                    {category.name}
                  </option>
                ))}
              </select>
            </label>

            <label className="text-sm font-semibold">
              Condition *
              <select
                id="marketplace-condition"
                name="condition"
                value={form.condition}
                onChange={(event) => update('condition', event.target.value)}
                required
                className="mt-1.5 h-11 w-full rounded-lg border border-[#ccd0d5] bg-white px-3 font-normal"
              >
                <option value="NEW">New</option>
                <option value="USED">Used</option>
              </select>
            </label>
          </div>

          <label className="block text-sm font-semibold">
            Title *
            <input
              id="marketplace-title"
              name="title"
              value={form.title}
              onChange={(event) => update('title', event.target.value)}
              maxLength={160}
              required
              placeholder="What are you selling?"
              className="mt-1.5 h-11 w-full rounded-lg border border-[#ccd0d5] px-3 font-normal"
            />
          </label>

          <label className="block text-sm font-semibold">
            Description *
            <textarea
              id="marketplace-description"
              name="description"
              value={form.description}
              onChange={(event) => update('description', event.target.value)}
              maxLength={5000}
              required
              rows={4}
              placeholder="Describe the item and its condition..."
              className="mt-1.5 w-full rounded-lg border border-[#ccd0d5] p-3 font-normal"
            />
          </label>

          <div className="grid gap-4 sm:grid-cols-2">
            <label className="text-sm font-semibold">
              Price (BDT) *
              <input
                id="marketplace-price"
                name="price"
                type="number"
                min="0.01"
                step="0.01"
                value={form.price}
                onChange={(event) => update('price', event.target.value)}
                required
                placeholder="e.g. 12500"
                className="mt-1.5 h-11 w-full rounded-lg border border-[#ccd0d5] px-3 font-normal"
              />
            </label>

            <label className="text-sm font-semibold">
              Item photo
              <input
                id="marketplace-photo"
                name="imageFile"
                type="file"
                multiple
                accept="image/jpeg,image/png,image/webp,image/avif"
                onChange={(event) =>
                  update('imageFiles', Array.from(event.target.files || []))
                }
                className="mt-1.5 block w-full rounded-lg border border-[#ccd0d5] bg-white p-2 text-xs font-normal"
              />
              <span className="mt-1 block text-xs font-normal text-[#65676b]">
                JPG, PNG, WEBP or AVIF · Up to 5 MB each · Maximum 10 images
              </span>

              {(form.imageUrl || listing?.imageUrls?.length) &&
                !form.imageFiles.length && (
                  <span className="mt-1 block text-xs text-[#65676b]">
                    Current photo will be kept unless you choose another.
                  </span>
                )}
            </label>
          </div>

          <div className="rounded-xl bg-[#f7f8fa] p-4">
            <h3 className="mb-3 flex items-center gap-2 text-sm font-bold">
              <MapPin size={16} />
              Listing location
            </h3>

            <div className="grid gap-3 sm:grid-cols-3">
              <label className="text-xs font-semibold text-[#65676b]">
                City / Area *
                <input
                  id="marketplace-city"
                  name="city"
                  value={form.city}
                  onChange={(event) => update('city', event.target.value)}
                  required
                  maxLength={100}
                  placeholder="Mirpur"
                  className="mt-1.5 h-10 w-full rounded-lg border border-[#ccd0d5] bg-white px-2.5 text-sm font-normal text-[#1c1e21]"
                />
              </label>

              <label className="text-xs font-semibold text-[#65676b]">
                District *
                <input
                  id="marketplace-district"
                  name="district"
                  value={form.district}
                  onChange={(event) => update('district', event.target.value)}
                  required
                  maxLength={100}
                  placeholder="Dhaka"
                  className="mt-1.5 h-10 w-full rounded-lg border border-[#ccd0d5] bg-white px-2.5 text-sm font-normal text-[#1c1e21]"
                />
              </label>

              <label className="text-xs font-semibold text-[#65676b]">
                Division
                <input
                  id="marketplace-division"
                  name="division"
                  value={form.division}
                  onChange={(event) => update('division', event.target.value)}
                  maxLength={100}
                  placeholder="Dhaka"
                  className="mt-1.5 h-10 w-full rounded-lg border border-[#ccd0d5] bg-white px-2.5 text-sm font-normal text-[#1c1e21]"
                />
              </label>
            </div>

            <MapPinSelector
              latitude={form.latitude}
              longitude={form.longitude}
              onSelect={(lat, lng) => {
                update('latitude', lat.toFixed(7));
                update('longitude', lng.toFixed(7));
              }}
            />

            <div className="mt-3 grid grid-cols-3 gap-2">
              <label className="text-xs font-semibold text-[#65676b]">
                Latitude
                <input
                  id="marketplace-latitude"
                  name="latitude"
                  type="number"
                  step="any"
                  min="-90"
                  max="90"
                  value={form.latitude}
                  onChange={(event) => update('latitude', event.target.value)}
                  placeholder="Optional"
                  className="mt-1 h-10 w-full rounded-lg border bg-white px-2 text-sm font-normal"
                />
              </label>

              <label className="text-xs font-semibold text-[#65676b]">
                Longitude
                <input
                  id="marketplace-longitude"
                  name="longitude"
                  type="number"
                  step="any"
                  min="-180"
                  max="180"
                  value={form.longitude}
                  onChange={(event) => update('longitude', event.target.value)}
                  placeholder="Optional"
                  className="mt-1 h-10 w-full rounded-lg border bg-white px-2 text-sm font-normal"
                />
              </label>

              <p className="self-end pb-2 text-[10px] font-normal text-[#65676b]">
                Both coordinates are required for radius search.
              </p>
            </div>
          </div>

          {error && (
            <p
              role="alert"
              className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700"
            >
              {error}
            </p>
          )}

          <footer className="flex flex-col-reverse gap-2 border-t border-[#e4e6eb] pt-4 sm:flex-row sm:justify-end">
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg px-5 py-2.5 text-sm font-semibold text-[#4b5563] hover:bg-[#f0f2f5]"
            >
              Cancel
            </button>

            <button
              type="submit"
              disabled={isPending}
              className="inline-flex items-center justify-center gap-2 rounded-lg bg-[#c2410c] px-6 py-2.5 text-sm font-semibold text-white disabled:opacity-60"
            >
              {isPending && (
                <LoaderCircle size={16} className="animate-spin" />
              )}
              {listing ? 'Save changes' : 'Publish listing'}
            </button>
          </footer>
        </form>
      </section>
    </div>
  );
}

export default ListingFormModal;
