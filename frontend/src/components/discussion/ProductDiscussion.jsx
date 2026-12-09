
import { useState } from 'react';
import {
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query';
import { MessageCircle, Send } from 'lucide-react';

import {
  getProductDiscussion,
  createDiscussionComment,
} from '../../api/productDiscussionApi';

import DiscussionCommentThread from './DiscussionCommentThread';
import UserProfileLink from './UserProfileLink';

function getDiscussionComments(data) {
  if (Array.isArray(data)) return data;
  if (Array.isArray(data?.content)) return data.content;
  if (Array.isArray(data?.comments)) return data.comments;

  return [];
}

function countComments(comments = []) {
  return comments.reduce(
    (total, comment) =>
      total + 1 + countComments(comment.replies ?? []),
    0,
  );
}

function ProductDiscussion({
  productId,
  isAuthenticated,
  user,
}) {
  const queryClient = useQueryClient();

  const [commentText, setCommentText] = useState('');

  const discussionQuery = useQuery({
    queryKey: ['product-discussion', String(productId)],
    queryFn: async () => {
      const response = await getProductDiscussion(productId);
      return response.data;
    },
    enabled: Boolean(productId),
    retry: false,
  });

  const comments = getDiscussionComments(discussionQuery.data);
  const totalComments = countComments(comments);

  const refreshDiscussion = () =>
    queryClient.invalidateQueries({
      queryKey: ['product-discussion', String(productId)],
    });

  const commentMutation = useMutation({
    mutationFn: () =>
      createDiscussionComment(productId, {
        content: commentText.trim(),
        parentCommentId: null,
      }),

    onSuccess: async () => {
      setCommentText('');
      await refreshDiscussion();
    },
  });

  const handleCommentSubmit = (event) => {
    event.preventDefault();

    if (!commentText.trim() || commentMutation.isPending) return;

    commentMutation.mutate();
  };

  const userName =
    user?.name || user?.fullName || 'You';

  return (
    <div id="discussion" className="scroll-mt-24">
      {/* Discussion heading */}
      <div className="mb-5 flex flex-wrap items-center justify-between gap-3 border-b border-brand-border pb-5">
        <div>
          <h2 className="text-xl font-bold text-brand-dark sm:text-2xl">
            Product Discussion
          </h2>

          <p className="mt-1 text-sm text-brand-muted">
            Ask questions, share thoughts, or get help from other buyers.
          </p>
        </div>

        <div className="inline-flex items-center gap-2 rounded-full bg-brand-surface px-3 py-2 text-sm font-semibold text-brand-muted">
          <MessageCircle size={17} />
          <span>
            {totalComments}{' '}
            {totalComments === 1 ? 'comment' : 'comments'}
          </span>
        </div>
      </div>

      {/* Scrollable discussion list */}
      <div
        className="max-h-110 min-h-45 overflow-y-auto overscroll-contain pr-2 scrollbar-gutter-stable"
        aria-label="Product discussion comments"
      >
        {discussionQuery.isLoading ? (
          <div className="space-y-4 py-5">
            <div className="flex animate-pulse gap-3">
              <div className="size-10 shrink-0 rounded-full bg-brand-surface" />
              <div className="flex-1 space-y-2">
                <div className="h-3 w-32 rounded bg-brand-surface" />
                <div className="h-4 w-3/4 rounded bg-brand-surface" />
                <div className="h-3 w-20 rounded bg-brand-surface" />
              </div>
            </div>

            <div className="flex animate-pulse gap-3">
              <div className="size-10 shrink-0 rounded-full bg-brand-surface" />
              <div className="flex-1 space-y-2">
                <div className="h-3 w-28 rounded bg-brand-surface" />
                <div className="h-4 w-2/3 rounded bg-brand-surface" />
                <div className="h-3 w-20 rounded bg-brand-surface" />
              </div>
            </div>
          </div>
        ) : discussionQuery.isError ? (
          <div className="rounded-xl border border-brand-border px-5 py-8 text-center">
            <p className="text-sm text-red-600">
              Could not load the discussion.
            </p>

            <button
              type="button"
              onClick={() => discussionQuery.refetch()}
              className="mt-3 text-sm font-semibold text-brand-orange transition hover:text-brand-orange-dark"
            >
              Try again
            </button>
          </div>
        ) : comments.length === 0 ? (
          <div className="flex  min-h-45 flex-col items-center justify-center px-5 py-8 text-center">
            <div className="flex size-12 items-center justify-center rounded-full bg-brand-surface text-brand-orange">
              <MessageCircle size={24} />
            </div>

            <h3 className="mt-3 font-semibold text-brand-dark">
              No discussion yet
            </h3>

            <p className="mt-1 max-w-sm text-sm leading-6 text-brand-muted">
              Be the first to ask a question or share your thoughts
              about this product.
            </p>
          </div>
        ) : (
          <div className="divide-y divide-brand-border">
            {comments.map((comment) => (
              <DiscussionCommentThread
                key={comment.id}
                comment={comment}
                productId={productId}
                isAuthenticated={isAuthenticated}
                user={user}
              />
            ))}
          </div>
        )}
      </div>

      {/* Composer — stays below the independently scrollable list */}
      <div className="mt-4 border-t border-brand-border pt-4">
        {isAuthenticated ? (
          <form
            onSubmit={handleCommentSubmit}
            className="flex items-end gap-3"
          >
            <UserProfileLink
              userId={user?.id ?? user?.userId}
              username={user?.username}
              name={userName}
              avatarUrl={user?.avatarUrl}
              className="shrink-0"
            />

            <div className="min-w-0 flex-1">
              <textarea id="productdiscussion-write_your_comment-1" name="productdiscussion_write_your_comment_1"
                value={commentText ?? ''}
                onChange={(event) =>
                  setCommentText(event.target.value)
                }
                placeholder="Write your comment..."
                maxLength={2000}
                rows={1}
                required
                disabled={commentMutation.isPending}
                className="max-h-28 min-h-11 w-full resize-y rounded-xl border border-brand-border bg-white px-4 py-3 text-sm leading-5 text-brand-dark outline-none transition placeholder:text-brand-muted focus:border-brand-orange disabled:opacity-60"
              />

              <div className="mt-1 flex items-center justify-between gap-3">
                <span className="text-xs text-brand-muted">
                  {commentText.length}/2000
                </span>

                {commentMutation.isError && (
                  <p
                    role="alert"
                    className="text-xs text-red-600"
                  >
                    {commentMutation.error.response?.data?.message ||
                      'Could not post your comment. Please try again.'}
                  </p>
                )}
              </div>
            </div>

            <button
              type="submit"
              disabled={
                !commentText.trim() || commentMutation.isPending
              }
              className="inline-flex h-11 shrink-0 items-center justify-center gap-2 rounded-xl bg-brand-orange px-4 text-sm font-bold text-white transition-colors hover:bg-brand-orange-dark disabled:cursor-not-allowed disabled:opacity-50"
            >
              <Send size={15} />

              <span className="hidden sm:inline">
                {commentMutation.isPending
                  ? 'Posting...'
                  : 'Post comment'}
              </span>
            </button>
          </form>
        ) : (
          <div className="rounded-xl border border-brand-border bg-brand-surface px-4 py-3 text-sm text-brand-muted">
            Log in to comment, reply or like a discussion.
          </div>
        )}
      </div>
    </div>
  );
}

export default ProductDiscussion;
