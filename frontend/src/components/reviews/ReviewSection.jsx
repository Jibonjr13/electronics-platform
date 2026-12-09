import { useFeedback } from '../feedback/FeedbackProvider';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import {
  Heart,
  ShieldCheck,
  Star,
  Trash2,
} from 'lucide-react';

import {
  likeProductReview,
  unlikeProductReview,
  deleteProductReview,
} from '../../api/productReviewApi';

import ProductReviewForm from './ProductReviewForm';

function RatingStars({ rating, size = 15 }) {
  const safeRating = Math.min(5, Math.max(0, Number(rating ?? 0)));

  return (
    <div
      className="flex items-center gap-1"
      aria-label={`${safeRating} out of 5 stars`}
    >
      {Array.from({ length: 5 }, (_, index) => (
        <Star
          key={index}
          size={size}
          className={
            index < safeRating
              ? 'fill-amber-400 text-amber-400'
              : 'text-brand-border'
          }
        />
      ))}
    </div>
  );
}

function ReviewCard({
  review,
  isAuthenticated,
  user,
  productId,
}) {
  const queryClient = useQueryClient();

  const isAdmin = user?.roles?.includes('ADMIN');

  const refreshReviews = () => {
    queryClient.invalidateQueries({
      queryKey: ['product-reviews', String(productId)],
    });

    queryClient.invalidateQueries({
      queryKey: ['product-review-summary', String(productId)],
    });
  };

  const likeMutation = useMutation({
    mutationFn: () =>
      review.likedByCurrentUser
        ? unlikeProductReview(review.id)
        : likeProductReview(review.id),
    onSuccess: refreshReviews,
  });

  const deleteMutation = useMutation({
    mutationFn: () =>
      deleteProductReview(review.id, 'Removed by administrator'),
    onSuccess: refreshReviews,
  });

  const handleReviewDelete = () => {
    confirm({
      title: 'Remove this review?',
      message: 'Your review will no longer be visible.',
      confirmLabel: 'Remove review',
      destructive: true,
    }).then((confirmed) => {
      if (confirmed) deleteMutation.mutate();
    });
  };

  const reviewer = review.reviewerName || 'Customer';

  return (
    <article className="rounded-xl border border-brand-border bg-white p-4 transition-colors hover:border-brand-orange/40 sm:p-5">
      <div className="flex items-start justify-between gap-3">
        <div className="flex min-w-0 items-center gap-3">
          <div className="flex size-11 shrink-0 items-center justify-center rounded-full bg-brand-surface text-sm font-bold uppercase text-brand-dark">
            {reviewer.trim().charAt(0)}
          </div>

          <div className="min-w-0">
            <p className="truncate text-sm font-bold text-brand-dark">
              {reviewer}
            </p>

            <div className="mt-1 flex flex-wrap items-center gap-2">
              {review.createdAt && (
                <span className="text-xs text-brand-muted">
                  {new Date(review.createdAt).toLocaleDateString(
                    'en-BD',
                    {
                      day: 'numeric',
                      month: 'short',
                      year: 'numeric',
                    },
                  )}
                </span>
              )}

              {review.verifiedPurchase === true && (
                <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2 py-0.5 text-[11px] font-semibold text-emerald-700">
                  <ShieldCheck size={12} />
                  Verified purchase
                </span>
              )}
            </div>
          </div>
        </div>

        <RatingStars rating={review.rating} />
      </div>

      {review.title && (
        <h3 className="mt-4 text-sm font-bold text-brand-dark">
          {review.title}
        </h3>
      )}

      {review.comment && (
        <p className="mt-2 whitespace-pre-line wrap-break-word text-sm leading-7 text-brand-muted">
          {review.comment}
        </p>
      )}

      <div className="mt-4 flex flex-wrap items-center gap-5 border-t border-brand-border pt-3">
        <button
          type="button"
          onClick={() => likeMutation.mutate()}
          disabled={!isAuthenticated || likeMutation.isPending}
          aria-pressed={Boolean(review.likedByCurrentUser)}
          className={`inline-flex items-center gap-1.5 text-sm font-semibold transition disabled:cursor-not-allowed disabled:opacity-50 ${
            review.likedByCurrentUser
              ? 'text-brand-orange'
              : 'text-brand-muted hover:text-brand-orange'
          }`}
        >
          <Heart
            size={16}
            fill={
              review.likedByCurrentUser ? 'currentColor' : 'none'
            }
          />

          {review.likedByCurrentUser ? 'Liked' : 'Like'}
          <span>({review.likeCount ?? 0})</span>
        </button>

        {isAdmin && (
          <button
            type="button"
            onClick={handleReviewDelete}
            disabled={deleteMutation.isPending}
            className="ml-auto inline-flex items-center gap-1.5 text-sm font-semibold text-red-600 transition hover:text-red-700 disabled:opacity-50"
          >
            <Trash2 size={15} />
            {deleteMutation.isPending
              ? 'Removing...'
              : 'Remove review'}
          </button>
        )}
      </div>

      {likeMutation.isError && (
        <p role="alert" className="mt-2 text-xs text-red-600">
          {likeMutation.error.response?.data?.message ||
            'Could not update the like.'}
        </p>
      )}

      {deleteMutation.isError && (
        <p role="alert" className="mt-2 text-xs text-red-600">
          {deleteMutation.error.response?.data?.message ||
            'Could not remove this review.'}
        </p>
      )}
    </article>
  );
}

function ReviewSection({
  productId,
  reviews,
  summary,
  pageData,
  onPageChange,
  isAuthenticated,
  user,
  isCustomer,
  orderItemId,
  existingReview,
  onReviewSaved,
}) {
  const { confirm } = useFeedback();
  const averageRating = Number(summary?.averageRating ?? 0);

  const reviewCount = Number(
    summary?.totalReviews ?? reviews.length,
  );

  const totalPages = Number(pageData?.totalPages ?? 0);
  const currentPage = Number(pageData?.number ?? 0);

  return (
    <div className="scroll-mt-24">
      {/* Reviews heading and rating summary */}
      <div className="mb-6 flex flex-col justify-between gap-5 border-b border-brand-border pb-5 sm:flex-row sm:items-center">
        <div>
          <h2 className="text-xl font-bold text-brand-dark sm:text-2xl">
            Customer Reviews
          </h2>

          <p className="mt-1 text-sm text-brand-muted">
            See what other customers are saying about this product.
          </p>
        </div>

        <div className="flex items-center gap-3">
          <div className="text-right">
            <p className="text-3xl font-bold leading-none text-brand-dark">
              {averageRating > 0
                ? averageRating.toFixed(1)
                : '—'}
            </p>

            <p className="mt-1 text-xs text-brand-muted">
              {reviewCount}{' '}
              {reviewCount === 1 ? 'review' : 'reviews'}
            </p>
          </div>

          <div>
            <RatingStars rating={averageRating} size={19} />
            <p className="mt-1 text-xs text-brand-muted">
              Out of 5
            </p>
          </div>
        </div>
      </div>

      {/* Review form / eligibility */}
      {isCustomer && existingReview?.status === 'REJECTED' ? (
        <div
          role="status"
          className="mb-6 rounded-xl border border-red-200 bg-red-50 p-4"
        >
          <h3 className="text-sm font-semibold text-red-800">
            Your review has been removed
          </h3>

          <p className="mt-1 text-sm leading-6 text-red-700">
            This review was removed by an administrator and can no
            longer be edited or resubmitted for this product.
          </p>
        </div>
      ) : isCustomer && orderItemId ? (
        <div className="mb-6">
          <ProductReviewForm
            key={`${productId}-${existingReview?.id ?? `new-${orderItemId}`}`}
            productId={productId}
            orderItemId={orderItemId}
            existingReview={existingReview}
            onReviewSaved={onReviewSaved}
          />
        </div>
      ) : null}

      {/* Published reviews */}
      {reviews.length === 0 ? (
        <div className="rounded-xl border border-dashed border-brand-border px-5 py-10 text-center">
          <Star
            className="mx-auto text-brand-muted"
            size={32}
          />

          <h3 className="mt-3 font-semibold text-brand-dark">
            No reviews yet
          </h3>

          <p className="mt-1 text-sm text-brand-muted">
            There are no published reviews for this product yet.
          </p>
        </div>
      ) : (
        <>
          <div className="mb-4 flex items-center justify-between gap-3">
            <h3 className="text-base font-bold text-brand-dark">
              Customer feedback
            </h3>

            <span className="text-xs text-brand-muted">
              {reviewCount} total
            </span>
          </div>

          <div className="space-y-4">
            {reviews.map((review) => (
              <ReviewCard
                key={review.id}
                review={review}
                productId={productId}
                isAuthenticated={isAuthenticated}
                user={user}
              />
            ))}
          </div>

          {totalPages > 1 && (
            <div className="mt-6 flex flex-wrap items-center justify-between gap-3 border-t border-brand-border pt-4">
              <p className="text-sm text-brand-muted">
                Page {currentPage + 1} of {totalPages}
              </p>

              <div className="flex gap-2">
                <button
                  type="button"
                  onClick={() => onPageChange(currentPage - 1)}
                  disabled={currentPage <= 0}
                  className="rounded-lg border border-brand-border px-4 py-2 text-sm font-semibold text-brand-dark transition hover:border-brand-orange hover:text-brand-orange disabled:cursor-not-allowed disabled:opacity-40"
                >
                  Previous
                </button>

                <button
                  type="button"
                  onClick={() => onPageChange(currentPage + 1)}
                  disabled={currentPage >= totalPages - 1}
                  className="rounded-lg border border-brand-border px-4 py-2 text-sm font-semibold text-brand-dark transition hover:border-brand-orange hover:text-brand-orange disabled:cursor-not-allowed disabled:opacity-40"
                >
                  Next
                </button>
              </div>
            </div>
          )}
        </>
      )}
    </div>
  );
}

export default ReviewSection;
