
import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { Star } from 'lucide-react';

import { submitProductReview } from '../../api/productReviewApi';

function ProductReviewForm({
  productId,
  orderItemId,
  existingReview,
  onReviewSaved,
}) {
  const queryClient = useQueryClient();

  const [rating, setRating] = useState(
    () => existingReview?.rating ?? 5,
  );
  const [title, setTitle] = useState(
    () => existingReview?.title ?? '',
  );
  const [comment, setComment] = useState(
    () => existingReview?.comment ?? '',
  );

  const reviewMutation = useMutation({
    mutationFn: () =>
      submitProductReview(productId, {
        orderItemId: existingReview?.orderItemId ?? orderItemId,
        rating,
        title: title.trim(),
        comment: comment.trim(),
      }),

    onSuccess: () => {
      queryClient.invalidateQueries({
        queryKey: ['product-reviews', String(productId)],
      });

      queryClient.invalidateQueries({
        queryKey: ['product-review-summary', String(productId)],
      });

      queryClient.invalidateQueries({
        queryKey: ['my-product-reviews'],
      });

      onReviewSaved?.();
    },
  });

  const handleSubmit = (event) => {
    event.preventDefault();

    if (!title.trim() && !comment.trim()) return;

    reviewMutation.mutate();
  };

  return (
    <div className="mb-6 rounded-xl border border-brand-border p-4 sm:p-5">
      <h3 className="text-base font-bold text-brand-dark">
        {existingReview ? 'Edit your review' : 'Write a review'}
      </h3>

      <p className="mt-1 text-sm text-brand-muted">
        Share your experience with this product.
      </p>

      <form onSubmit={handleSubmit} className="mt-5 space-y-4">
        <div>
          <label className="mb-2 block text-sm font-semibold text-brand-dark">
            Your rating
          </label>

          <div className="flex items-center gap-1">
            {Array.from({ length: 5 }, (_, index) => {
              const value = index + 1;

              return (
                <button
                  key={value}
                  type="button"
                  onClick={() => setRating(value)}
                  aria-label={`Rate ${value} out of 5`}
                  aria-pressed={rating === value}
                  className="rounded p-1 transition hover:scale-110"
                >
                  <Star
                    size={25}
                    className={
                      value <= rating
                        ? 'fill-amber-400 text-amber-400'
                        : 'text-brand-border'
                    }
                  />
                </button>
              );
            })}

            <span className="ml-2 text-sm font-semibold text-brand-muted">
              {rating}/5
            </span>
          </div>
        </div>

        <div>
          <label
            htmlFor="product-review-title"
            className="mb-2 block text-sm font-semibold text-brand-dark"
          >
            Review title <span className="font-normal text-brand-muted">(optional)</span>
          </label>

          <input
            id="product-review-title"
            type="text"
            value={title ?? ''}
            onChange={(event) => setTitle(event.target.value)}
            maxLength={150}
            placeholder="Summarize your experience"
            className="w-full rounded-lg border border-brand-border px-4 py-3 text-sm text-brand-dark outline-none transition placeholder:text-brand-muted focus:border-brand-orange"
          />

          <p className="mt-1 text-right text-xs text-brand-muted">
            {title.length}/150
          </p>
        </div>

        <div>
          <label
            htmlFor="product-review-comment"
            className="mb-2 block text-sm font-semibold text-brand-dark"
          >
            Your review <span className="font-normal text-brand-muted">(optional)</span>
          </label>

          <textarea
            id="product-review-comment"
            value={comment ?? ''}
            onChange={(event) => setComment(event.target.value)}
            maxLength={2000}
            rows={4}
            placeholder="What did you like or dislike about this product?"
            className="w-full resize-y rounded-lg border border-brand-border px-4 py-3 text-sm text-brand-dark outline-none transition placeholder:text-brand-muted focus:border-brand-orange"
          />

          <p className="mt-1 text-right text-xs text-brand-muted">
            {comment.length}/2000
          </p>
        </div>

        {!title.trim() && !comment.trim() && (
          <p className="text-xs text-brand-muted">
            Please provide a title or a written review.
          </p>
        )}

        {reviewMutation.isError && (
          <p role="alert" className="text-sm text-red-600">
            {reviewMutation.error.response?.data?.message ||
              'Could not save your review. Please try again.'}
          </p>
        )}

        {reviewMutation.isSuccess && (
          <p role="status" className="text-sm text-emerald-600">
            Your review has been saved.
          </p>
        )}

        <button
          type="submit"
          disabled={
            (!title.trim() && !comment.trim()) ||
            reviewMutation.isPending
          }
          className="rounded-lg bg-brand-orange px-5 py-3 text-sm font-bold text-white transition hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-50"
        >
          {reviewMutation.isPending
            ? 'Saving...'
            : existingReview
              ? 'Update review'
              : 'Submit review'}
        </button>
      </form>
    </div>
  );
}

export default ProductReviewForm;
