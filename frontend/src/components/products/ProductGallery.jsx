import { useState } from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';

const FALLBACK_IMAGE =
  'https://placehold.co/800x600/f5f5fa/707584?text=Product';

function getImageUrl(image) {
  if (typeof image === 'string') return image;

  return (
    image?.imageUrl ||
    image?.url ||
    image?.image ||
    FALLBACK_IMAGE
  );
}

function ProductGallery({ images = [], productName = 'Product' }) {
  const validImages = images
    .map(getImageUrl)
    .filter(Boolean);

  const galleryImages = validImages.length
    ? [...new Set(validImages)]
    : [FALLBACK_IMAGE];

  const [activeIndex, setActiveIndex] = useState(0);

  const showPrevious = () => {
    setActiveIndex((current) =>
      current === 0 ? galleryImages.length - 1 : current - 1
    );
  };

  const showNext = () => {
    setActiveIndex((current) =>
      current === galleryImages.length - 1 ? 0 : current + 1
    );
  };

  return (
    <div className="min-w-0">
      <div className="group relative flex aspect-square items-center justify-center overflow-hidden rounded-2xl border border-brand-border bg-white p-5 sm:p-8">
        <img width={800} height={800}
          src={galleryImages[activeIndex]}
          alt={productName}
          className="h-full w-full object-contain"
          onError={(event) => {
            event.currentTarget.src = FALLBACK_IMAGE;
          }}
        />

        {galleryImages.length > 1 && (
          <>
            <button
              type="button"
              onClick={showPrevious}
              aria-label="Previous image"
              className="absolute left-3 top-1/2 flex size-9 -translate-y-1/2 items-center justify-center rounded-full border border-brand-border bg-white/95 text-brand-dark shadow-sm transition-colors hover:border-brand-orange hover:text-brand-orange sm:opacity-0 sm:group-hover:opacity-100"
            >
              <ChevronLeft size={19} />
            </button>

            <button
              type="button"
              onClick={showNext}
              aria-label="Next image"
              className="absolute right-3 top-1/2 flex size-9 -translate-y-1/2 items-center justify-center rounded-full border border-brand-border bg-white/95 text-brand-dark shadow-sm transition-colors hover:border-brand-orange hover:text-brand-orange sm:opacity-0 sm:group-hover:opacity-100"
            >
              <ChevronRight size={19} />
            </button>
          </>
        )}

        <span className="absolute bottom-3 right-3 rounded-full bg-brand-dark/75 px-3 py-1 text-xs font-medium text-white">
          {activeIndex + 1} / {galleryImages.length}
        </span>
      </div>

      {galleryImages.length > 1 && (
        <div className="mt-4 flex gap-3 overflow-x-auto pb-1">
          {galleryImages.map((image, index) => (
            <button
              key={`${image}-${index}`}
              type="button"
              onClick={() => setActiveIndex(index)}
              aria-label={`Show image ${index + 1}`}
              aria-pressed={activeIndex === index}
              className={`size-20 shrink-0 overflow-hidden rounded-lg border-2 bg-white p-2 transition-colors ${
                activeIndex === index
                  ? 'border-brand-orange'
                  : 'border-brand-border hover:border-brand-orange/50'
              }`}
            >
              <img width={800} height={800}
                src={image}
                alt={`${productName} view ${index + 1}`}
                className="h-full w-full object-contain"
                onError={(event) => {
                  event.currentTarget.src = FALLBACK_IMAGE;
                }}
              />
            </button>
          ))}
        </div>
      )}
    </div>
  );
}

export default ProductGallery;
