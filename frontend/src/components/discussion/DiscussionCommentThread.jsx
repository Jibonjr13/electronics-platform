
import { useFeedback } from '../feedback/FeedbackProvider';
import UserProfileLink from './UserProfileLink';

import { useEffect, useId, useRef, useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';

import {
  Heart,
  MoreHorizontal,
  Pencil,
  Send,
  Trash2,
} from 'lucide-react';

import {
  createDiscussionComment,
  updateDiscussionComment,
  deleteDiscussionComment,
  likeDiscussionComment,
  unlikeDiscussionComment,
} from '../../api/productDiscussionApi';

function countReplies(comments = []) {
  return comments.reduce(
    (total, reply) =>
      total + 1 + countReplies(reply.replies ?? []),
    0,
  );
}

function DiscussionCommentThread({
  comment,
  productId,
  isAuthenticated,
  user,
  depth = 0,
}) {
  const { confirm } = useFeedback();
  const queryClient = useQueryClient();
  const fieldId = useId();
  const menuRef = useRef(null);

  const [replyOpen, setReplyOpen] = useState(false);

  const targetCommentId =
    typeof window !== 'undefined'
      ? decodeURIComponent(
          window.location.hash.replace(/^#discussion-/, ''),
        )
      : '';

  const containsTargetReply = (items = []) =>
    items.some(
      (item) =>
        String(item.id) === targetCommentId ||
        containsTargetReply(item.replies ?? []),
    );

  const [repliesOpen, setRepliesOpen] = useState(() =>
    Boolean(
      targetCommentId &&
      containsTargetReply(comment.replies ?? []),
    ),
  );

  const [replyText, setReplyText] = useState('');
  const [editing, setEditing] = useState(false);
  const [editText, setEditText] = useState(comment.content ?? '');
  const [menuOpen, setMenuOpen] = useState(false);

  // Close options menu outside click or Escape.
  useEffect(() => {
    if (!menuOpen) return undefined;

    const handleOutsideClick = (event) => {
      if (
        menuRef.current &&
        !menuRef.current.contains(event.target)
      ) {
        setMenuOpen(false);
      }
    };

    const handleEscape = (event) => {
      if (event.key === 'Escape') {
        setMenuOpen(false);
      }
    };

    document.addEventListener('pointerdown', handleOutsideClick);
    document.addEventListener('keydown', handleEscape);

    return () => {
      document.removeEventListener(
        'pointerdown',
        handleOutsideClick,
      );
      document.removeEventListener('keydown', handleEscape);
    };
  }, [menuOpen]);

  const replies = Array.isArray(comment.replies)
    ? comment.replies
    : [];

  const totalReplies = countReplies(replies);

  // Scroll to selected comment.
  useEffect(() => {
    if (
      targetCommentId &&
      String(comment.id) === targetCommentId
    ) {
      requestAnimationFrame(() => {
        document
          .getElementById(`discussion-${comment.id}`)
          ?.scrollIntoView({
            behavior: 'smooth',
            block: 'center',
          });
      });
    }
  }, [comment.id, targetCommentId]);

  const currentUserId = user?.id ?? user?.userId;

  const isOwner =
    currentUserId != null &&
    comment.authorId != null &&
    String(currentUserId) === String(comment.authorId);

  const isAdmin = user?.roles?.includes('ADMIN');
  const canDelete = isOwner || isAdmin;

  const refreshDiscussion = () =>
    queryClient.invalidateQueries({
      queryKey: ['product-discussion', String(productId)],
    });

  // Reply mutation.
  const replyMutation = useMutation({
    mutationFn: () =>
      createDiscussionComment(productId, {
        content: replyText.trim(),
        parentCommentId: comment.id,
      }),

    onSuccess: async () => {
      setReplyText('');
      setReplyOpen(false);
      setRepliesOpen(true);
      await refreshDiscussion();
    },
  });

  // Edit mutation.
  const editMutation = useMutation({
    mutationFn: () =>
      updateDiscussionComment(comment.id, {
        content: editText.trim(),
      }),

    onSuccess: async () => {
      setEditing(false);
      setMenuOpen(false);
      await refreshDiscussion();
    },
  });

  // Delete mutation.
  const deleteMutation = useMutation({
    mutationFn: () => deleteDiscussionComment(comment.id),

    onSuccess: async () => {
      setMenuOpen(false);
      await refreshDiscussion();
    },
  });

  // Like mutation.
  const likeMutation = useMutation({
    mutationFn: () =>
      comment.likedByCurrentUser
        ? unlikeDiscussionComment(comment.id)
        : likeDiscussionComment(comment.id),

    onSuccess: refreshDiscussion,
  });

  const handleReply = (event) => {
    event.preventDefault();

    if (!replyText.trim() || replyMutation.isPending) return;

    replyMutation.mutate();
  };

  const handleEdit = (event) => {
    event.preventDefault();

    if (!editText.trim() || editMutation.isPending) return;

    editMutation.mutate();
  };

  const handleDelete = () => {
    setMenuOpen(false);

    if (deleteMutation.isPending) return;

    confirm({
      title: 'Delete this comment?',
      message: 'This comment and its replies will be removed.',
      confirmLabel: 'Delete comment',
      destructive: true,
    }).then((confirmed) => {
      if (confirmed) deleteMutation.mutate();
    });
  };

  const authorName = comment.authorName || 'User';

  return (
    <div
      id={`discussion-${comment.id}`}
      className={
        depth > 0
          ? 'ml-4 border-l-2 border-brand-border pl-3 sm:ml-6 sm:pl-4'
          : ''
      }
    >
      <div className="py-2">
        <div className="flex items-start gap-2.5">

          {/* Avatar only - no duplicate name */}
          <UserProfileLink
            userId={comment.authorId}
            username={comment.authorUsername}
            name={authorName}
            avatarUrl={comment.authorAvatarUrl}
            showAvatar={true}
            showName={false}
            className="shrink-0"
          />

          <div className="min-w-0 flex-1">

            {/* Facebook-style comment bubble */}
            <div className="group relative inline-block max-w-full rounded-2xl bg-brand-surface px-3.5 py-2.5">

              {/* Author name inside bubble */}
              <div className="mb-1">
                <UserProfileLink
                  userId={comment.authorId}
                  username={comment.authorUsername}
                  name={authorName}
                  avatarUrl={comment.authorAvatarUrl}
                  showAvatar={false}
                  showName={true}
                  className="text-sm font-semibold text-brand-dark hover:underline"
                />
              </div>

              {comment.editedAt && (
                <span className="mb-1 block text-[11px] text-brand-muted">
                  Edited
                </span>
              )}

              {/* Edit form or comment text */}
              {editing ? (
                <form
                  onSubmit={handleEdit}
                  className="mt-2 min-w-0 space-y-2"
                >
                  <textarea
                    id={`${fieldId}-edit-text`}
                    name={`${fieldId}-edit-text`}
                    value={editText ?? ''}
                    onChange={(event) =>
                      setEditText(event.target.value)
                    }
                    maxLength={2000}
                    rows={3}
                    required
                    disabled={editMutation.isPending}
                    className="w-full min-w-56 rounded-lg border border-brand-border bg-white px-3 py-2 text-sm text-brand-dark outline-none focus:border-brand-orange disabled:opacity-60"
                  />

                  <div className="flex flex-wrap gap-2">
                    <button
                      type="submit"
                      disabled={
                        !editText.trim() ||
                        editMutation.isPending
                      }
                      className="rounded-md bg-brand-orange px-3 py-1.5 text-xs font-semibold text-white disabled:cursor-not-allowed disabled:opacity-50"
                    >
                      {editMutation.isPending
                        ? 'Saving...'
                        : 'Save'}
                    </button>

                    <button
                      type="button"
                      disabled={editMutation.isPending}
                      onClick={() => {
                        setEditing(false);
                        setEditText(comment.content ?? '');
                        editMutation.reset();
                      }}
                      className="rounded-md border border-brand-border px-3 py-1.5 text-xs font-semibold text-brand-muted disabled:opacity-50"
                    >
                      Cancel
                    </button>
                  </div>

                  {editMutation.isError && (
                    <p role="alert" className="text-xs text-red-600">
                      {editMutation.error.response?.data?.message ||
                        'Could not update this comment.'}
                    </p>
                  )}
                </form>
              ) : (
                <p className="whitespace-pre-line wrap-break-word text-sm leading-5 text-brand-dark">
                  {comment.content}
                </p>
              )}
            </div>

            {/* Date, Like, Reply and menu */}
            <div className="relative mt-1.5 flex flex-wrap items-center gap-x-4 gap-y-1 pl-2">

              <span className="text-[11px] text-brand-muted">
                {comment.createdAt
                  ? new Date(comment.createdAt).toLocaleDateString(
                      'en-BD',
                      {
                        day: 'numeric',
                        month: 'short',
                        year: 'numeric',
                      },
                    )
                  : ''}
              </span>

              <button
                type="button"
                onClick={() => likeMutation.mutate()}
                disabled={
                  !isAuthenticated ||
                  likeMutation.isPending ||
                  deleteMutation.isPending
                }
                aria-pressed={Boolean(comment.likedByCurrentUser)}
                className={`inline-flex items-center gap-1 text-xs font-semibold transition disabled:cursor-not-allowed disabled:opacity-50 ${
                  comment.likedByCurrentUser
                    ? 'text-brand-orange'
                    : 'text-brand-muted hover:text-brand-orange'
                }`}
              >
                <Heart
                  size={13}
                  fill={
                    comment.likedByCurrentUser
                      ? 'currentColor'
                      : 'none'
                  }
                />

                {comment.likedByCurrentUser ? 'Liked' : 'Like'}

                {Number(comment.likeCount ?? 0) > 0 &&
                  ` · ${comment.likeCount}`}
              </button>

              {isAuthenticated && (
                <button
                  type="button"
                  onClick={() => {
                    setReplyOpen((value) => !value);
                    replyMutation.reset();
                  }}
                  disabled={deleteMutation.isPending}
                  className="text-xs font-semibold text-brand-muted transition hover:text-brand-orange disabled:opacity-50"
                >
                  Reply
                </button>
              )}

              {canDelete && !editing && (
                <div ref={menuRef} className="relative">
                  <button
                    type="button"
                    onClick={() =>
                      setMenuOpen((value) => !value)
                    }
                    aria-label="Comment options"
                    aria-expanded={menuOpen}
                    aria-haspopup="menu"
                    className="flex size-7 items-center justify-center rounded-full text-brand-muted transition hover:bg-brand-surface hover:text-brand-dark"
                  >
                    <MoreHorizontal size={17} />
                  </button>

                  {menuOpen && (
                    <div
                      role="menu"
                      className="absolute left-0 top-full z-30 mt-1 w-36 overflow-hidden rounded-lg border border-brand-border bg-white py-1 shadow-lg"
                    >
                      {isOwner && (
                        <button
                          type="button"
                          role="menuitem"
                          onClick={() => {
                            setEditText(comment.content ?? '');
                            setEditing(true);
                            setMenuOpen(false);
                            editMutation.reset();
                          }}
                          className="flex w-full items-center gap-2 px-3 py-2.5 text-left text-xs font-semibold text-brand-dark transition hover:bg-brand-surface"
                        >
                          <Pencil size={14} />
                          Edit
                        </button>
                      )}

                      <button
                        type="button"
                        role="menuitem"
                        onClick={handleDelete}
                        disabled={deleteMutation.isPending}
                        className="flex w-full items-center gap-2 px-3 py-2.5 text-left text-xs font-semibold text-red-600 transition hover:bg-red-50 disabled:opacity-50"
                      >
                        <Trash2 size={14} />
                        {deleteMutation.isPending
                          ? 'Deleting...'
                          : 'Delete'}
                      </button>
                    </div>
                  )}
                </div>
              )}
            </div>

            {/* Like error */}
            {likeMutation.isError && (
              <p role="alert" className="mt-1 text-xs text-red-600">
                {likeMutation.error.response?.data?.message ||
                  'Could not update like. Please try again.'}
              </p>
            )}

            {/* Delete error */}
            {deleteMutation.isError && (
              <p role="alert" className="mt-1 text-xs text-red-600">
                {deleteMutation.error.response?.data?.message ||
                  'Could not delete this comment.'}
              </p>
            )}

            {/* Reply form */}
            {replyOpen && (
              <form
                onSubmit={handleReply}
                className="mt-3 flex items-start gap-2"
              >
                <div className="flex size-7 shrink-0 items-center justify-center rounded-full bg-brand-surface text-[10px] font-bold uppercase text-brand-dark">
                  {(user?.name || user?.fullName || 'U')
                    .trim()
                    .charAt(0)}
                </div>

                <div className="min-w-0 flex-1">
                  <textarea
                    id={`${fieldId}-reply-text`}
                    name={`${fieldId}-reply-text`}
                    value={replyText ?? ''}
                    onChange={(event) =>
                      setReplyText(event.target.value)
                    }
                    placeholder={`Reply to ${authorName}...`}
                    maxLength={2000}
                    rows={2}
                    required
                    disabled={replyMutation.isPending}
                    className="w-full resize-y rounded-xl border border-brand-border bg-brand-surface px-3 py-2.5 text-sm text-brand-dark outline-none transition focus:border-brand-orange focus:bg-white disabled:opacity-60"
                  />

                  <div className="mt-2 flex items-center justify-between gap-2">
                    <span className="text-xs text-brand-muted">
                      {replyText.length}/2000
                    </span>

                    <div className="flex gap-2">
                      <button
                        type="button"
                        disabled={replyMutation.isPending}
                        onClick={() => {
                          setReplyOpen(false);
                          setReplyText('');
                          replyMutation.reset();
                        }}
                        className="rounded-md px-3 py-1.5 text-xs font-semibold text-brand-muted hover:bg-brand-surface disabled:opacity-50"
                      >
                        Cancel
                      </button>

                      <button
                        type="submit"
                        disabled={
                          !replyText.trim() ||
                          replyMutation.isPending
                        }
                        className="inline-flex items-center gap-1.5 rounded-md bg-brand-orange px-3 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
                      >
                        <Send size={13} />

                        {replyMutation.isPending
                          ? 'Sending...'
                          : 'Reply'}
                      </button>
                    </div>
                  </div>

                  {replyMutation.isError && (
                    <p role="alert" className="mt-2 text-xs text-red-600">
                      {replyMutation.error.response?.data?.message ||
                        'Could not send your reply.'}
                    </p>
                  )}
                </div>
              </form>
            )}

            {/* Replies toggle */}
            {totalReplies > 0 && (
              <button
                type="button"
                onClick={() =>
                  setRepliesOpen((value) => !value)
                }
                aria-expanded={repliesOpen}
                className="mt-2 inline-flex items-center gap-2 pl-2 text-xs font-semibold text-brand-orange transition hover:text-brand-orange-dark"
              >
                <span className="h-px w-5 bg-brand-border" />

                {repliesOpen
                  ? 'Hide replies'
                  : `View ${totalReplies} ${
                      totalReplies === 1 ? 'reply' : 'replies'
                    }`}
              </button>
            )}
          </div>
        </div>
      </div>

      {/* Nested replies */}
      {repliesOpen && replies.length > 0 && (
        <div className="space-y-1">
          {replies.map((reply) => (
            <DiscussionCommentThread
              key={reply.id}
              comment={reply}
              productId={productId}
              isAuthenticated={isAuthenticated}
              user={user}
              depth={depth + 1}
            />
          ))}
        </div>
      )}
    </div>
  );
}

export default DiscussionCommentThread;
