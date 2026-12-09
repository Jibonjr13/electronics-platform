
import { useEffect, useMemo, useRef, useState } from 'react';
import { Bell, CheckCheck, ChevronLeft, ChevronRight, MoreHorizontal, Trash2 } from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import AuthFooter from '../../components/layout/AuthFooter';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  deleteNotification, getNotifications, getUnreadNotificationCount,
  markAllNotificationsRead, markNotificationRead, markNotificationUnread,
} from '../../api/notificationApi';

function sectionFor(value) {
  const date = new Date(value);
  const today = new Date();
  if (date.toDateString() === today.toDateString()) return 'Today';
  const yesterday = new Date(today);
  yesterday.setDate(today.getDate() - 1);
  return date.toDateString() === yesterday.toDateString() ? 'Yesterday' : 'Earlier';
}

export default function NotificationsPage() {
  const [filter, setFilter] = useState('all');
  const [page, setPage] = useState(0);
  const [menuFor, setMenuFor] = useState(null);
  const menuRef = useRef(null);
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const { data, isLoading, isError } = useQuery({
    queryKey: ['notifications', filter, page],
    queryFn: () => getNotifications({ unread: filter === 'unread', page, size: 25 }),
  });

  const { data: unreadCount = 0 } = useQuery({
    queryKey: ['notification-count'],
    queryFn: getUnreadNotificationCount,
  });

  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: ['notifications'] });
    queryClient.invalidateQueries({ queryKey: ['notification-count'] });
  };

  const readMutation = useMutation({ mutationFn: markNotificationRead, onSuccess: refresh });
  const unreadMutation = useMutation({ mutationFn: markNotificationUnread, onSuccess: refresh });
  const allMutation = useMutation({ mutationFn: markAllNotificationsRead, onSuccess: refresh });
  const deleteMutation = useMutation({ mutationFn: deleteNotification, onSuccess: refresh });

  const grouped = useMemo(() => {
    const groups = { Today: [], Yesterday: [], Earlier: [] };
    (data?.content ?? []).forEach((item) => groups[sectionFor(item.createdAt)].push(item));
    return groups;
  }, [data]);

  useEffect(() => {
    if (!menuFor) return undefined;

    const closeOutside = (event) => {
      if (!menuRef.current?.contains(event.target)) setMenuFor(null);
    };

    const closeEscape = (event) => {
      if (event.key === 'Escape') setMenuFor(null);
    };

    document.addEventListener('pointerdown', closeOutside);
    document.addEventListener('keydown', closeEscape);

    return () => {
      document.removeEventListener('pointerdown', closeOutside);
      document.removeEventListener('keydown', closeEscape);
    };
  }, [menuFor]);

  const openItem = async (item) => {
    try {
      if (!item.readAt) await readMutation.mutateAsync(item.id);
    } catch {
      return;
    }

    if (item.targetUrl?.startsWith('/')) navigate(item.targetUrl);
  };

  const handleDeleteNotification = async (item) => {
    try {
      await deleteMutation.mutateAsync(item.id);
      setMenuFor(null);
    } catch {
      // Keep notification if deletion fails.
    }
  };

  return (
    <>
    <main className="min-h-[calc(100dvh-5rem)] bg-[#f0f2f5] px-3 py-5 sm:px-5 sm:py-8">
      <section className="mx-auto w-full max-w-195 overflow-visible rounded-xl border border-[#dadde1] bg-white shadow-sm">
        <header className="flex items-center justify-between px-4 pb-2 pt-4 sm:px-5">
          <div>
            <h1 className="text-2xl font-bold tracking-tight text-[#1c1e21]">
              Notifications
            </h1>
            <p className="mt-1 text-sm text-[#65676b]">
              Stay updated on activity that matters to you
            </p>
          </div>

          <div className="relative" ref={menuRef}>
            <button
              type="button"
              aria-label="Notification settings and actions"
              aria-expanded={menuFor === 'page'}
              onClick={() => setMenuFor((v) => v === 'page' ? null : 'page')}
              className="rounded-full p-2 text-[#65676b] hover:bg-[#f0f2f5]"
            >
              <MoreHorizontal size={21} />
            </button>

            {menuFor === 'page' && (
              <div className="absolute right-0 top-11 z-30 w-56 rounded-xl border border-[#dddfe2] bg-white p-1 shadow-xl">
                <button
                  type="button"
                  disabled={!unreadCount || allMutation.isPending}
                  onClick={() => {
                    allMutation.mutate();
                    setMenuFor(null);
                  }}
                  className="flex w-full items-center gap-2 rounded-lg px-3 py-2.5 text-left text-sm font-medium text-[#1c1e21] hover:bg-[#f0f2f5] disabled:opacity-40"
                >
                  <CheckCheck size={16} />
                  Mark all as read
                </button>

                <Link
                  to="/account?section=notifications"
                  onClick={() => setMenuFor(null)}
                  className="flex items-center gap-2 rounded-lg px-3 py-2.5 text-sm font-medium text-[#1c1e21] hover:bg-[#f0f2f5]"
                >
                  <Bell size={16} />
                  Notification settings
                </Link>
              </div>
            )}
          </div>
        </header>

        <div className="flex gap-1 border-b border-[#e4e6eb] px-4 sm:px-5">
          {[['all', 'All'], ['unread', 'Unread']].map(([value, label]) => (
            <button
              key={value}
              type="button"
              onClick={() => {
                setFilter(value);
                setPage(0);
              }}
              className={`-mb-px rounded-t-lg border-b-[3px] px-4 py-3 text-sm font-semibold transition ${
                filter === value
                  ? 'border-[#0866ff] bg-[#e7f3ff] text-[#0866ff]'
                  : 'border-transparent text-[#1c1e21] hover:bg-[#f0f2f5]'
              }`}
            >
              {label}
            </button>
          ))}
        </div>

        {isLoading ? (
          <div className="px-5 py-16 text-center text-sm text-[#65676b]">
            Loading notifications...
          </div>
        ) : isError ? (
          <div role="alert" className="px-5 py-16 text-center text-sm text-red-600">
            Could not load notifications. Please refresh the page.
          </div>
        ) : data?.content?.length ? (
          <div className="px-3 pb-3 pt-4 sm:px-4">
            {Object.entries(grouped).map(([heading, items]) => items.length > 0 && (
              <section key={heading} className="mb-5 last:mb-0">
                <h2 className="mb-2 px-1 text-base font-semibold text-[#1c1e21]">
                  {heading}
                </h2>

                <div className="space-y-1">
                  {items.map((item) => (
                    <article
                      key={item.id}
                      className={`group relative flex gap-3 rounded-lg px-2 py-3 transition sm:px-3 ${
                        item.readAt
                          ? 'bg-white hover:bg-[#f0f2f5]'
                          : 'bg-[#e7f3ff] hover:bg-[#dbeafe]'
                      }`}
                    >
                      <button
                        type="button"
                        onClick={() => openItem(item)}
                        className="flex min-w-0 flex-1 gap-3 text-left"
                      >
                        <span className={`mt-0.5 flex size-12 shrink-0 items-center justify-center rounded-full ${
                          item.readAt
                            ? 'bg-[#e4e6eb] text-[#65676b]'
                            : 'bg-[#dbeafe] text-[#0866ff]'
                        }`}>
                          <Bell size={22} />
                        </span>

                        <span className="min-w-0 flex-1">
                          <span className={`block text-sm leading-5 ${
                            item.readAt
                              ? 'font-normal text-[#65676b]'
                              : 'font-semibold text-[#1c1e21]'
                          }`}>
                            {item.title}
                          </span>

                          <span className={`mt-1 block text-sm leading-5 ${
                            item.readAt ? 'text-[#65676b]' : 'text-[#3e4042]'
                          }`}>
                            {item.message}
                          </span>

                          <span className={`mt-1 block text-xs ${
                            item.readAt
                              ? 'text-[#65676b]'
                              : 'font-semibold text-[#0866ff]'
                          }`}>
                            {new Date(item.createdAt).toLocaleString()}
                          </span>
                        </span>
                      </button>

                      {!item.readAt && (
                        <span
                          className="mt-5 size-2.5 shrink-0 rounded-full bg-[#0866ff]"
                          aria-label="Unread"
                        />
                      )}

                      <div
                        className="relative shrink-0"
                        ref={menuFor === item.id ? menuRef : null}
                      >
                        <button
                          type="button"
                          aria-label="Notification actions"
                          aria-expanded={menuFor === item.id}
                          onClick={() => setMenuFor((v) => v === item.id ? null : item.id)}
                          className="rounded-full p-2 text-[#65676b] opacity-100 hover:bg-white hover:shadow-sm focus:opacity-100 sm:opacity-0 sm:group-hover:opacity-100 sm:group-focus-within:opacity-100"
                        >
                          <MoreHorizontal size={19} />
                        </button>

                        {menuFor === item.id && (
                          <div className="absolute right-0 top-10 z-30 w-52 rounded-xl border border-[#dddfe2] bg-white p-1 shadow-xl">
                            <button
                              type="button"
                              onClick={() => {
                                (item.readAt ? unreadMutation : readMutation).mutate(item.id);
                                setMenuFor(null);
                              }}
                              className="flex w-full items-center gap-2 rounded-lg px-3 py-2.5 text-left text-sm hover:bg-[#f0f2f5]"
                            >
                              {item.readAt ? <Bell size={15} /> : <CheckCheck size={15} />}
                              {item.readAt ? 'Mark as unread' : 'Mark as read'}
                            </button>

                            <button
                              type="button"
                              disabled={deleteMutation.isPending}
                              onClick={() => handleDeleteNotification(item)}
                              className="flex w-full items-center gap-2 rounded-lg px-3 py-2.5 text-left text-sm text-red-600 hover:bg-red-50 disabled:opacity-50"
                            >
                              <Trash2 size={15} />
                              Delete notification
                            </button>
                          </div>
                        )}
                      </div>
                    </article>
                  ))}
                </div>
              </section>
            ))}
          </div>
        ) : (
          <div className="px-5 py-16 text-center">
            <Bell size={30} className="mx-auto text-[#8a8d91]" />
            <p className="mt-3 font-semibold text-[#1c1e21]">
              {filter === 'unread' ? 'No unread notifications' : 'You have no notifications yet'}
            </p>
            <p className="mt-1 text-sm text-[#65676b]">
              When there is something new, it will show up here.
            </p>
          </div>
        )}

        {data?.totalPages > 1 && (
          <footer className="flex items-center justify-between border-t border-[#e4e6eb] px-4 py-3 text-sm text-[#65676b] sm:px-5">
            <button
              type="button"
              disabled={page === 0}
              onClick={() => setPage((v) => Math.max(0, v - 1))}
              className="inline-flex items-center gap-1 rounded-lg px-3 py-2 font-semibold text-[#1c1e21] hover:bg-[#f0f2f5] disabled:opacity-40"
            >
              <ChevronLeft size={17} />
              Previous
            </button>

            <span>Page {page + 1} of {data.totalPages}</span>

            <button
              type="button"
              disabled={page + 1 >= data.totalPages}
              onClick={() => setPage((v) => v + 1)}
              className="inline-flex items-center gap-1 rounded-lg px-3 py-2 font-semibold text-[#1c1e21] hover:bg-[#f0f2f5] disabled:opacity-40"
            >
              Next
              <ChevronRight size={17} />
            </button>
          </footer>
        )}
      </section>
    </main>
    <AuthFooter />
    </>
  );
}
