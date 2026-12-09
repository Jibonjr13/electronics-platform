import { useEffect, useRef, useState } from 'react';
import {
  Bell, Check, CheckCheck, ExternalLink, MoreHorizontal,
  Settings, Trash2, X,
} from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  deleteNotification, getNotifications, getUnreadNotificationCount,
  markAllNotificationsRead, markNotificationRead, markNotificationUnread,
} from '../../api/notificationApi';
import { useAuth } from '../../context/useAuth';

function formatRelativeDate(value) {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '';

  const now = new Date();
  if (date.toDateString() === now.toDateString()) return 'Today';

  const yesterday = new Date(now);
  yesterday.setDate(now.getDate() - 1);

  return date.toDateString() === yesterday.toDateString()
    ? 'Yesterday'
    : date.toLocaleDateString();
}

export default function NotificationBell({ variant = 'default' }) {
  const [open, setOpen] = useState(false);
  const [filter, setFilter] = useState('all');
  const [activeMenu, setActiveMenu] = useState(null);
  const [topMenuOpen, setTopMenuOpen] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState(null);

  const rootRef = useRef(null);
  const topMenuRef = useRef(null);
  const itemMenuRef = useRef(null);

  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { accessToken } = useAuth();

  const isMobile = variant === 'mobile';
  const isDesktop = variant === 'desktop';

  const { data: unreadCount = 0 } = useQuery({
    queryKey: ['notification-count'],
    queryFn: getUnreadNotificationCount,
    enabled: Boolean(accessToken),
    refetchInterval: accessToken ? 30000 : false,
    staleTime: 15000,
  });

  const { data, isLoading, isError } = useQuery({
    queryKey: ['notifications', 'recent'],
    queryFn: () => getNotifications({ page: 0, size: 12 }),
    enabled: Boolean(accessToken) && open,
    staleTime: 10000,
  });

  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: ['notification-count'] });
    queryClient.invalidateQueries({ queryKey: ['notifications'] });
  };

  const readMutation = useMutation({
    mutationFn: markNotificationRead,
    onSuccess: refresh,
  });

  const unreadMutation = useMutation({
    mutationFn: markNotificationUnread,
    onSuccess: refresh,
  });

  const allMutation = useMutation({
    mutationFn: markAllNotificationsRead,
    onSuccess: refresh,
  });

  const deleteMutation = useMutation({
    mutationFn: deleteNotification,
    onSuccess: refresh,
  });


  // Close the correct popover when clicking outside it.
  useEffect(() => {
    if (!open) return undefined;

    const onPointerDown = (event) => {
      if (!rootRef.current?.contains(event.target)) {
        setOpen(false);
        setActiveMenu(null);
        setTopMenuOpen(false);
        return;
      }

      if (topMenuOpen && !topMenuRef.current?.contains(event.target)) {
        setTopMenuOpen(false);
      }

      if (activeMenu && !itemMenuRef.current?.contains(event.target)) {
        setActiveMenu(null);
      }
    };

    const onKeyDown = (event) => {
      if (event.key === 'Escape' && !deleteTarget) {
        if (activeMenu) setActiveMenu(null);
        else if (topMenuOpen) setTopMenuOpen(false);
        else setOpen(false);
      }
    };

    document.addEventListener('pointerdown', onPointerDown);
    document.addEventListener('keydown', onKeyDown);

    return () => {
      document.removeEventListener('pointerdown', onPointerDown);
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [open, activeMenu, topMenuOpen, deleteTarget]);

  // Keep the confirmation dialog dismissible and lock background scrolling.
  useEffect(() => {
    if (!deleteTarget) return undefined;

    const oldOverflow = document.body.style.overflow;


    document.body.style.overflow = 'hidden';


    const onKeyDown = (event) => {
      if (event.key === 'Escape') setDeleteTarget(null);
    };

    document.addEventListener('keydown', onKeyDown);

    return () => {
      document.body.style.overflow = oldOverflow;

      document.removeEventListener('keydown', onKeyDown);
    };
  }, [deleteTarget]);

  const notifications = data?.content ?? [];

  const visibleNotifications = filter === 'unread'
    ? notifications.filter((item) => !item.readAt)
    : notifications;

  const openNotification = async (item) => {
    try {
      if (!item.readAt) await readMutation.mutateAsync(item.id);
    } catch {
      return;
    }

    setOpen(false);
    const targetUrl = item.type === 'LOGIN_SECURITY' && item.targetUrl === '/account'
      ? '/account?section=devices'
      : item.targetUrl?.startsWith('/') ? item.targetUrl : '/notifications';
    navigate(targetUrl);
  };

  const handleDeleteNotification = async (item) => {
    try {
      await deleteMutation.mutateAsync(item.id);
      setActiveMenu(null);
    } catch {
      // Keep notification if deletion fails.
    }
  };

  const buttonClass = isMobile
    ? `relative flex min-h-15.5 w-full flex-col items-center justify-center gap-1 ${
        open || variant === 'mobile-active'
          ? 'bg-brand-orange/5 text-brand-orange'
          : 'text-brand-muted'
      }`
    : isDesktop
      ? 'relative flex flex-col items-center gap-1 rounded-lg px-3 py-2 text-brand-dark transition hover:bg-brand-surface '
      : 'relative flex size-10 shrink-0 items-center justify-center rounded-lg text-brand-dark transition hover:bg-brand-surface hover:text-brand-orange';

  const dropdownClass = isMobile
    ? 'fixed bottom-[calc(4.5rem+env(safe-area-inset-bottom))] right-2 z-[100] w-[min(92vw,390px)]'
    : 'absolute right-0 top-12 z-[100] w-[min(92vw,390px)]';

  if (!accessToken) return null;

  return (
    <div
      ref={rootRef}
      className={isMobile ? 'relative min-w-0' : 'relative z-100'}
    >
      <button
        type="button"
        aria-label={`Notifications${unreadCount ? `, ${unreadCount} unread` : ''}`}
        aria-expanded={open}
        onClick={() => setOpen((v) => !v)}
        className={buttonClass}
      >
        <span className="relative inline-flex">
          <Bell size={21} />
          {unreadCount > 0 && (
            <span className="absolute -right-2 -top-2 flex min-w-4 items-center justify-center rounded-full bg-red-600 px-1 text-[10px] font-bold leading-4 text-white">
              {unreadCount > 99 ? '99+' : unreadCount}
            </span>
          )}
        </span>

        {isDesktop && <span className="text-xs font-medium">Notifications</span>}
        {isMobile && <span className="text-[10px] font-medium">Notifications</span>}
      </button>

      {open && (
        <section
          aria-label="Recent notifications"
          className={`${dropdownClass} flex max-h-[min(76dvh,620px)] min-h-0 flex-col overflow-hidden rounded-xl border border-brand-border bg-white text-brand-dark shadow-2xl`}
        >
          <header className="flex shrink-0 items-center justify-between border-b border-brand-border px-4 py-3">
            <div>
              <h2 className="text-base font-bold">Notifications</h2>
              <p className="text-xs text-brand-muted">{unreadCount} unread</p>
            </div>

            <div ref={topMenuRef} className="relative">
              <button
                type="button"
                aria-label="Notification options"
                aria-expanded={topMenuOpen}
                onClick={() => setTopMenuOpen((v) => !v)}
                className="rounded-full p-2 text-brand-muted hover:bg-brand-surface"
              >
                <MoreHorizontal size={20} />
              </button>

              {topMenuOpen && (
                <div className="absolute right-0 top-10 z-30 w-56 rounded-xl border border-brand-border bg-white p-1 shadow-xl">
                  <button
                    type="button"
                    disabled={!unreadCount || allMutation.isPending}
                    onClick={() => {
                      allMutation.mutate();
                      setTopMenuOpen(false);
                    }}
                    className="flex w-full items-center gap-2 rounded-lg px-3 py-2.5 text-left text-sm hover:bg-brand-surface disabled:opacity-40"
                  >
                    <CheckCheck size={16} />
                    Mark all as read
                  </button>

                  <button
                    type="button"
                    onClick={() => {
                      setTopMenuOpen(false);
                      setOpen(false);
                      navigate('/account?section=notifications');
                    }}
                    className="flex w-full items-center gap-2 rounded-lg px-3 py-2.5 text-left text-sm hover:bg-brand-surface"
                  >
                    <Settings size={16} />
                    Notification settings
                  </button>
                </div>
              )}
            </div>
          </header>

          <div className="flex shrink-0 gap-2 border-b border-brand-border px-4 pt-2">
            {[['all', 'All'], ['unread', 'Unread']].map(([value, label]) => (
              <button
                key={value}
                type="button"
                onClick={() => setFilter(value)}
                className={`border-b-2 px-3 py-2 text-sm font-semibold ${
                  filter === value
                    ? 'border-brand-orange text-brand-orange'
                    : 'border-transparent text-brand-muted hover:text-brand-dark'
                }`}
              >
                {label}
              </button>
            ))}
          </div>

          <div className="min-h-0 flex-1 overflow-y-auto overscroll-contain touch-pan-y">
            {isLoading ? (
              <p className="px-4 py-10 text-center text-sm text-brand-muted">
                Loading notifications...
              </p>
            ) : isError ? (
              <p role="alert" className="px-4 py-10 text-center text-sm text-red-600">
                Could not load notifications.
              </p>
            ) : visibleNotifications.length === 0 ? (
              <p className="px-4 py-10 text-center text-sm text-brand-muted">
                {filter === 'unread'
                  ? 'No unread notifications.'
                  : 'You are all caught up.'}
              </p>
            ) : (
              visibleNotifications.map((item) => (
                <article
                  key={item.id}
                  className={`group relative border-b border-brand-border/70 px-4 py-3 ${
                    item.readAt ? 'bg-white' : 'bg-[#e7f3ff]'
                  }`}
                >
                  <button
                    type="button"
                    onClick={() => openNotification(item)}
                    className="flex w-full gap-3 pr-16 text-left"
                  >
                    <span className={`mt-0.5 flex size-10 shrink-0 items-center justify-center rounded-full ${
                      item.readAt
                        ? 'bg-[#e4e6eb] text-[#65676b]'
                        : 'bg-[#dbeafe] text-[#0866ff]'
                    }`}>
                      <Bell size={19} />
                    </span>

                    <span className="min-w-0 flex-1">
                      <span className={`block text-sm ${
                        item.readAt
                          ? 'font-medium text-brand-muted'
                          : 'font-bold text-brand-dark'
                      }`}>
                        {item.title}
                      </span>

                      <span className={`mt-1 block line-clamp-2 text-xs ${
                        item.readAt
                          ? 'text-brand-muted'
                          : 'font-medium text-slate-700'
                      }`}>
                        {item.message}
                      </span>

                      <span className={`mt-2 block text-[11px] ${
                        item.readAt
                          ? 'text-brand-muted'
                          : 'font-semibold text-[#0866ff]'
                      }`}>
                        {formatRelativeDate(item.createdAt)}
                        {' · '}
                        {new Date(item.createdAt).toLocaleTimeString([], {
                          hour: '2-digit',
                          minute: '2-digit',
                        })}
                      </span>
                    </span>
                  </button>

                  {!item.readAt && (
                    <span
                      className="absolute right-[3.35rem] top-5 size-2 rounded-full bg-[#0866ff]"
                      aria-label="Unread"
                    />
                  )}

                  <div className="absolute right-3 top-3 flex items-center gap-1">
                    <div
                      ref={activeMenu === item.id ? itemMenuRef : null}
                      className="relative"
                    >
                      <button
                        type="button"
                        aria-label="Notification actions"
                        aria-expanded={activeMenu === item.id}
                        onClick={() => setActiveMenu((v) => v === item.id ? null : item.id)}
                        className={`rounded-full p-1.5 text-brand-muted hover:bg-white hover:text-brand-dark focus:opacity-100 ${
                          isMobile
                            ? 'opacity-100'
                            : 'opacity-0 group-hover:opacity-100 group-focus-within:opacity-100'
                        }`}
                      >
                        <MoreHorizontal size={17} />
                      </button>

                      {activeMenu === item.id && (
                        <div className="absolute right-0 top-9 z-30 w-48 rounded-xl border border-brand-border bg-white p-1 shadow-xl">
                          <button
                            type="button"
                            onClick={() => {
                              (item.readAt ? unreadMutation : readMutation).mutate(item.id);
                              setActiveMenu(null);
                            }}
                            className="flex w-full items-center gap-2 rounded-lg px-3 py-2.5 text-left text-sm hover:bg-brand-surface"
                          >
                            {item.readAt ? <Bell size={15} /> : <Check size={15} />}
                            {item.readAt ? 'Mark as unread' : 'Mark as read'}
                          </button>

                          <button
                            type="button"
                            onClick={() => handleDeleteNotification(item)}
                            className="flex w-full items-center gap-2 rounded-lg px-3 py-2.5 text-left text-sm text-red-600 hover:bg-red-50"
                          >
                            <Trash2 size={15} />
                            Delete notification
                          </button>
                        </div>
                      )}
                    </div>
                  </div>
                </article>
              ))
            )}
          </div>

          <Link
            to="/notifications"
            onClick={() => setOpen(false)}
            className="flex shrink-0 items-center justify-center gap-2 border-t border-brand-border px-4 py-3 text-sm font-semibold text-brand-orange hover:bg-brand-surface"
          >
            See all notifications
            <ExternalLink size={14} />
          </Link>
        </section>
      )}


    </div>
  );
}
