import { useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowLeft, Ban, BellOff, Bell, CheckCheck, Flag, ImagePlus, Info, MessageCircle, MoreHorizontal, Pencil, UserRound,
  Search, Send, Smile, Trash2, Undo2, X, LoaderCircle, Package,
} from 'lucide-react';
import {
  blockMarketplaceUser, unblockMarketplaceUser, getMarketplaceUserBlockStatus, deleteMarketplaceConversation, deleteMarketplaceMessage, editMarketplaceMessage,
  getMarketplaceConversationMedia, getMarketplaceMessagePermission, getMarketplaceMessages, getMarketplacePresence,
  reportMarketplaceUser, sendMarketplaceMessage, setMarketplaceConversationMuted, setMarketplaceMessagePermission,
  setMarketplaceTyping, uploadMarketplaceChatImage,
} from '../../../api/marketplaceApi';
import ProtectedImage from './ProtectedImage';
import { apiErrorMessage, formatPrice, profilePath, shortTime, timeAgo } from '../marketplaceUtils';

const EMOJIS = ['😀', '😂', '😍', '🥰', '😊', '😉', '😎', '🤝', '🙏', '👍', '👌', '🔥', '💯', '🎉', '😢', '😮', '🤔', '👀', '❤️', '✅'];
const EDIT_WINDOW_MS = 15 * 60 * 1000;
const GROUP_GAP_MS = 5 * 60 * 1000;
const SEPARATOR_GAP_MS = 30 * 60 * 1000;

// Keywords that often show up in marketplace scams. This only adds a warning for the reader; nothing is blocked.
const RISKY_TEXT = /(otp|\bpin\b|password|advance|token money|bkash|nagad|rocket|western union|gift card|telegram|whatsapp|https?:\/\/|www\.)/i;

function Avatar({ name, url, size = 44 }) {
  return (
    <span style={{ width: size, height: size }} className="flex shrink-0 items-center justify-center overflow-hidden rounded-full bg-[#eceff4] text-sm font-bold text-[#6b7280]">
      {url ? <img src={url} alt="" className="size-full object-cover" /> : (name || '?').trim().charAt(0).toUpperCase()}
    </span>
  );
}

function Dialog({ title, children, onClose }) {
  useEffect(() => {
    const onKey = (event) => { if (event.key === 'Escape') onClose(); };
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [onClose]);
  return (
    <div className="fixed inset-0 z-1310 flex items-center justify-center bg-black/50 p-4" role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget) onClose(); }}>
      <section role="dialog" aria-modal="true" aria-label={title} className="w-full max-w-sm rounded-2xl bg-white p-5 shadow-2xl">
        <h2 className="text-lg font-bold text-[#111827]">{title}</h2>
        {children}
      </section>
    </div>
  );
}

function ConversationList({ conversations, loading, error, activeId, onSelect, notify }) {
  const queryClient = useQueryClient();
  const [query, setQuery] = useState('');
  const [unreadOnly, setUnreadOnly] = useState(false);
  const [openMenuId, setOpenMenuId] = useState(null);
  const [listDialog, setListDialog] = useState(null);
  const [listReason, setListReason] = useState('');
  const [listDialogBusy, setListDialogBusy] = useState(false);
  const menuTarget = conversations.find((item) => String(item.id) === String(openMenuId));
  const menuBlockQuery = useQuery({
    queryKey: ['marketplace-user-block-status', menuTarget?.other_user_id],
    queryFn: () => getMarketplaceUserBlockStatus(menuTarget.other_user_id),
    enabled: menuTarget?.other_user_id != null,
  });
  const rows = useMemo(() => conversations.filter((item) => {
    const text = `${item.other_name} ${item.listing_title} ${item.last_message || ''}`.toLowerCase();
    return text.includes(query.trim().toLowerCase()) && (!unreadOnly || Number(item.unread_count) > 0);
  }), [conversations, query, unreadOnly]);
  const totalUnread = conversations.reduce((sum, item) => sum + Number(item.unread_count || 0), 0);

  const runListDialog = async () => {
    if (!listDialog || listDialogBusy) return;
    if (listDialog.type === 'report' && !listReason.trim()) return;
    setListDialogBusy(true);
    try {
      const { item, type } = listDialog;
      if (type === 'block') await blockMarketplaceUser(item.other_user_id);
      else if (type === 'unblock') await unblockMarketplaceUser(item.other_user_id);
      else if (type === 'delete') {
        await deleteMarketplaceConversation(item.id);
        if (String(activeId) === String(item.id)) onSelect(null);
      } else if (type === 'report') {
        await reportMarketplaceUser(item.other_user_id, listReason.trim());
      }
      queryClient.invalidateQueries({ queryKey: ['marketplace-conversations'] });
      queryClient.invalidateQueries({ queryKey: ['marketplace-user-block-status'] });
      setListDialog(null);
      setListReason('');
    } catch (error) {
      notify(apiErrorMessage(error, 'Could not complete this action. Please try again.'));
    } finally {
      setListDialogBusy(false);
    }
  };

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <div className="px-5 pb-3 pt-5">
        <div className="flex items-center justify-between"><h2 className="text-xl font-bold text-[#111827]">Messages</h2>{totalUnread > 0 && <span className="rounded-full bg-[#c2410c] px-2 py-0.5 text-xs font-bold text-white">{totalUnread}</span>}</div>
        <label htmlFor="marketplace-chat-search" className="mt-3 flex h-10 items-center gap-2 rounded-xl bg-[#f3f4f6] px-3">
          <Search size={17} className="text-[#6b7280]" aria-hidden="true" />
          <input id="marketplace-chat-search" name="chatSearch" type="search" value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Search" className="min-w-0 flex-1 bg-transparent text-sm outline-none" />
        </label>
        <div className="mt-3 flex gap-2">
          {[['All', false], ['Unread', true]].map(([label, value]) => (
            <button key={label} type="button" aria-pressed={unreadOnly === value} onClick={() => setUnreadOnly(value)} className={`rounded-full px-3.5 py-1.5 text-sm font-semibold ${unreadOnly === value ? 'bg-[#fff1e6] text-[#c2410c]' : 'text-[#6b7280] hover:bg-[#f3f4f6]'}`}>{label}</button>
          ))}
        </div>
      </div>
      <ul className="min-h-0 flex-1 overflow-y-auto pb-2">
        {loading && <li className="px-5 py-4 text-sm text-[#6b7280]">Loading chats…</li>}
        {error && <li className="px-5 py-4 text-sm text-red-600">Could not load your chats. Please refresh.</li>}
        {!loading && !error && rows.length === 0 && <li className="px-5 py-10 text-center text-sm text-[#6b7280]">{query || unreadOnly ? 'No matching chats.' : 'No messages yet. Open a listing and tap “Message Seller”.'}</li>}
        {rows.map((item) => {
          const unread = Number(item.unread_count) > 0;
          const active = String(item.id) === String(activeId);
          const menuOpen = String(openMenuId) === String(item.id);
          const profile = profilePath(item.other_username);
          const menuItem = 'flex w-full items-center gap-3 px-4 py-2.5 text-left text-[15px] font-semibold text-[#202124] transition hover:bg-[#f1f2f3]';
          return (
            <li key={item.id} className="group relative">
              <button type="button" onClick={() => { setOpenMenuId(null); onSelect(item.id); }} aria-current={active ? 'true' : undefined} className={`flex w-full items-center gap-3 px-4 py-3 pr-14 text-left transition ${active ? 'bg-[#eaf3ff]' : 'hover:bg-[#f5f7fa]'}`}>
                <Avatar name={item.other_name} url={item.other_avatar_url} size={52} />
                <span className="min-w-0 flex-1">
                  <span className="flex items-baseline justify-between gap-2"><span className={`truncate text-[15px] ${unread ? 'font-bold' : 'font-semibold'} text-[#111827]`}>{item.other_name}</span><span className="shrink-0 text-xs text-[#9ca3af]">{shortTime(item.last_message_at)}</span></span>
                  <span className={`mt-0.5 flex items-center gap-1.5 text-sm ${unread ? 'font-semibold text-[#111827]' : 'text-[#6b7280]'}`}>
                    <span className="truncate">{item.last_message || item.listing_title}</span>
                    {item.muted ? <BellOff size={13} className="shrink-0" aria-label="Muted" /> : null}
                  </span>
                  <span className="mt-0.5 block truncate text-xs text-[#9ca3af]">{item.listing_title}</span>
                </span>
                {unread && <span className="flex size-5 shrink-0 items-center justify-center rounded-full bg-[#c2410c] text-[11px] font-bold text-white" aria-label={`${item.unread_count} unread`}>{item.unread_count}</span>}
              </button>
              <button type="button" aria-label={`More options for ${item.other_name}`} aria-haspopup="menu" aria-expanded={menuOpen} onClick={(event) => { event.stopPropagation(); setOpenMenuId(menuOpen ? null : item.id); }} className={`absolute right-3 top-3 z-10 flex size-10 items-center justify-center rounded-full border border-[#e5e7eb] bg-white text-[#65676b] shadow-sm transition hover:bg-[#f3f4f6] ${menuOpen ? 'opacity-100' : active ? 'pointer-events-none opacity-0' : 'opacity-0 group-hover:opacity-100 group-focus-within:opacity-100'}`}>
                <MoreHorizontal size={22} />
              </button>
              {menuOpen && <>
                <button type="button" aria-label="Close conversation menu" className="fixed inset-0 z-30 cursor-default" onClick={() => setOpenMenuId(null)} />
                <div role="menu" className="absolute right-2 top-12 z-40 w-64 overflow-hidden rounded-2xl border border-[#e5e7eb] bg-white py-2 shadow-[0_12px_35px_rgba(0,0,0,0.22)]">
                  <button type="button" role="menuitem" onClick={async () => { try { await setMarketplaceConversationMuted(item.id, !item.muted); queryClient.invalidateQueries({ queryKey: ['marketplace-conversations'] }); } finally { setOpenMenuId(null); } }} className={`${menuItem} bg-[#f1f2f3]`}>{item.muted ? <Bell size={20} /> : <BellOff size={20} />}{item.muted ? 'Unmute notifications' : 'Mute notifications'}</button>
                  {profile ? <Link role="menuitem" to={profile} onClick={() => setOpenMenuId(null)} className={menuItem}><UserRound size={20} />View profile</Link> : <button type="button" role="menuitem" onClick={() => setOpenMenuId(null)} className={menuItem}><UserRound size={20} />View profile</button>}
                  <button type="button" role="menuitem" onClick={() => {
                    const isBlocked = Boolean(menuBlockQuery.data?.blocked);
                    setOpenMenuId(null);
                    setListDialog({ type: isBlocked ? 'unblock' : 'block', item });
                  }} className={menuItem}><Ban size={20} />{menuBlockQuery.isLoading ? 'Checking…' : menuBlockQuery.data?.blocked ? 'Unblock' : 'Block'}</button>
                  <button type="button" role="menuitem" onClick={() => { setOpenMenuId(null); setListDialog({ type: 'delete', item }); }} className={menuItem}><Trash2 size={20} />Delete chat</button>
                  <button type="button" role="menuitem" onClick={() => { setOpenMenuId(null); setListReason(''); setListDialog({ type: 'report', item }); }} className={menuItem}><Flag size={20} />Report</button>
                </div>
              </>}
            </li>
          );
        })}
      </ul>
      {listDialog && (
        <Dialog
          title={{ block: `Block ${listDialog.item.other_name}?`, unblock: `Unblock ${listDialog.item.other_name}?`, delete: 'Delete this chat?', report: `Report ${listDialog.item.other_name}` }[listDialog.type]}
          onClose={() => { if (!listDialogBusy) { setListDialog(null); setListReason(''); } }}
        >
          <p className="mt-2 text-sm text-[#6b7280]">
            {listDialog.type === 'block' && 'They won’t be able to message you or send purchase requests, and you won’t be able to contact them.'}
            {listDialog.type === 'unblock' && 'This person will be able to message you again, subject to your message settings.'}
            {listDialog.type === 'delete' && 'The chat disappears from your inbox. It comes back if the other person messages you again.'}
            {listDialog.type === 'report' && 'Tell us what happened. Our moderation team reviews every report.'}
          </p>
          {listDialog.type === 'report' && (
            <>
              <label htmlFor="marketplace-list-report-reason" className="sr-only">Reason</label>
              <textarea id="marketplace-list-report-reason" name="listReportReason" value={listReason} onChange={(event) => setListReason(event.target.value)} rows={3} maxLength={1000} className="mt-3 w-full rounded-lg border border-[#d1d5db] px-3 py-2 text-sm" placeholder="Reason for report" />
            </>
          )}
          <div className="mt-5 flex justify-end gap-2">
            <button type="button" disabled={listDialogBusy} onClick={() => { setListDialog(null); setListReason(''); }} className="rounded-full px-4 py-2 text-sm font-semibold hover:bg-[#f3f4f6] disabled:opacity-50">Cancel</button>
            <button type="button" disabled={listDialogBusy || (listDialog.type === 'report' && !listReason.trim())} onClick={runListDialog} className={`rounded-full px-5 py-2 text-sm font-semibold text-white disabled:opacity-50 ${listDialog.type === 'unblock' ? 'bg-green-700' : 'bg-red-600'}`}>
              {listDialogBusy ? 'Please wait…' : { block: 'Block', unblock: 'Unblock', delete: 'Delete', report: 'Submit report' }[listDialog.type]}
            </button>
          </div>
        </Dialog>
      )}
    </div>
  );
}

function MessageBubble({ message, mine, first, last, risky, otherName, otherAvatar, seen, onEdit, onUnsend, onRemove, onOpenImage }) {
  const [menu, setMenu] = useState(null);
  const buttonRef = useRef(null);
  useEffect(() => {
    if (!menu) return undefined;
    const close = () => setMenu(null);
    const onKey = (event) => { if (event.key === 'Escape') close(); };
    const onPointer = (event) => { if (!event.target.closest?.('[data-message-menu]') && !buttonRef.current?.contains(event.target)) close(); };
    document.addEventListener('mousedown', onPointer);
    document.addEventListener('keydown', onKey);
    window.addEventListener('resize', close);
    document.addEventListener('scroll', close, true);
    return () => { document.removeEventListener('mousedown', onPointer); document.removeEventListener('keydown', onKey); window.removeEventListener('resize', close); document.removeEventListener('scroll', close, true); };
  }, [menu]);

  const openMenu = () => {
    if (menu) { setMenu(null); return; }
    const rect = buttonRef.current.getBoundingClientRect();
    const width = 176;
    const below = window.innerHeight - rect.bottom > 170;
    setMenu({
      left: Math.max(8, Math.min(rect.right - width, window.innerWidth - width - 8)),
      top: below ? rect.bottom + 4 : undefined,
      bottom: below ? undefined : window.innerHeight - rect.top + 4,
    });
  };

  const deleted = Boolean(message.deleted_at);
  const isImage = message.message_type === 'IMAGE' && message.attachment_url && !deleted;
  const canEdit = mine && !deleted && message.message_type === 'TEXT' && Date.now() - new Date(message.created_at).getTime() <= EDIT_WINDOW_MS;
  const radius = mine
    ? `rounded-3xl ${first ? '' : 'rounded-tr-lg'} ${last ? '' : 'rounded-br-lg'}`
    : `rounded-3xl ${first ? '' : 'rounded-tl-lg'} ${last ? '' : 'rounded-bl-lg'}`;
  const tone = deleted ? 'border border-[#e5e7eb] bg-white text-[#9ca3af] italic'
    : mine ? 'bg-linear-to-br from-[#c2410c] to-[#ea580c] text-white' : 'bg-[#f1f2f6] text-[#111827]';
  const timeLabel = new Date(message.created_at).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
  const runAction = (action) => { setMenu(null); action(); };

  return (
    <div className={`group ${first ? 'mt-3' : 'mt-0.5'}`}>
      <div className={`flex items-end gap-2 ${mine ? 'flex-row-reverse' : ''}`}>
        {!mine && <div className="w-7 shrink-0">{last && <Avatar name={otherName} url={otherAvatar} size={28} />}</div>}
        {/* The bubble keeps its own size: hover controls are absolutely positioned beside it, so nothing reflows. */}
        <div className="relative min-w-0 max-w-[78%]">
          {isImage ? (
            <button type="button" onClick={() => onOpenImage(message.attachment_url)} aria-label="Open image" className="block overflow-hidden rounded-2xl bg-[#eceff4]">
              <ProtectedImage src={message.attachment_url} alt="Shared photo" className="block max-h-60 w-auto max-w-full object-cover sm:max-w-60" />
            </button>
          ) : (
            <p title={timeLabel} className={`whitespace-pre-wrap wrap-break-word px-4 py-2 text-[15px] leading-snug ${radius} ${tone}`}>{deleted ? 'Message unsent' : message.body}</p>
          )}
          {!deleted && (
            <div className={`invisible absolute top-1/2 flex -translate-y-1/2 items-center gap-0.5 whitespace-nowrap group-hover:visible focus-within:visible ${mine ? 'right-full mr-1' : 'left-full ml-1'}`}>
              <span className="text-[11px] text-[#9ca3af]">{message.edited_at ? `Edited · ${timeLabel}` : timeLabel}</span>
              <button ref={buttonRef} type="button" aria-label="Message options" aria-haspopup="menu" aria-expanded={Boolean(menu)} onClick={openMenu} className="rounded-full p-1.5 text-[#6b7280] hover:bg-[#f3f4f6]"><MoreHorizontal size={16} /></button>
            </div>
          )}
        </div>
      </div>
      {menu && (
        <div data-message-menu role="menu" style={{ position: 'fixed', left: menu.left, top: menu.top, bottom: menu.bottom }} className="z-1330 w-44 overflow-hidden rounded-xl border border-[#e5e7eb] bg-white py-1 text-sm shadow-lg">
          {canEdit && <button type="button" role="menuitem" onClick={() => runAction(() => onEdit(message))} className="flex w-full items-center gap-2 px-3 py-2 hover:bg-[#f3f4f6]"><Pencil size={15} /> Edit</button>}
          {mine && <button type="button" role="menuitem" onClick={() => runAction(() => onUnsend(message))} className="flex w-full items-center gap-2 px-3 py-2 hover:bg-[#f3f4f6]"><Undo2 size={15} /> Unsend</button>}
          <button type="button" role="menuitem" onClick={() => runAction(() => onRemove(message))} className="flex w-full items-center gap-2 px-3 py-2 text-red-600 hover:bg-red-50"><Trash2 size={15} /> Remove for you</button>
        </div>
      )}
      {risky && !deleted && !mine && <p className="ml-9 mt-1 max-w-[78%] text-[11px] leading-snug text-amber-700">⚠ Be careful: never share OTP or PIN, and don’t pay in advance or move to another app before seeing the item.</p>}
      {seen && !deleted && <p className="mt-0.5 flex items-center justify-end gap-0.5 pr-1 text-[11px] font-semibold text-[#c2410c]"><CheckCheck size={13} /> Seen</p>}
    </div>
  );
}

function InfoPanel({ chat, permission, permissionLoading, permissionBusy, blocked, blockStatusLoading, onClose, onMute, onTogglePermission, onDialog, onOpenImage, conversationId }) {
  const media = useQuery({ queryKey: ['marketplace-media', conversationId], queryFn: () => getMarketplaceConversationMedia(conversationId) });
  const row = 'flex w-full items-center gap-3 rounded-xl px-3 py-3 text-left text-sm font-medium hover:bg-[#f3f4f6]';
  const profile = profilePath(chat.other_username);
  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <header className="flex h-16 shrink-0 items-center justify-between border-b border-[#eef0f4] px-4"><h3 className="font-bold">Details</h3><button type="button" onClick={onClose} aria-label="Close details" className="rounded-full p-2 hover:bg-[#f3f4f6]"><X size={19} /></button></header>
      <div className="min-h-0 flex-1 overflow-y-auto p-4">
        <div className="flex flex-col items-center py-3 text-center">
          <Avatar name={chat.other_name} url={chat.other_avatar_url} size={88} />
          <h4 className="mt-3 text-lg font-bold">{chat.other_name}</h4>
          {chat.other_username && <p className="text-sm text-[#6b7280]">@{chat.other_username}</p>}
          {profile && <Link to={profile} className="mt-3 rounded-full bg-[#f3f4f6] px-5 py-2 text-sm font-semibold hover:bg-[#e5e7eb]">View profile</Link>}
        </div>
        <Link to={`/marketplace/listing/${chat.listing_id}`} className="my-3 flex items-center gap-3 rounded-xl border border-[#e5e7eb] p-2.5 hover:bg-[#f9fafb]">
          <span className="flex size-14 shrink-0 items-center justify-center overflow-hidden rounded-lg bg-[#eceff4] text-[#9ca3af]">{chat.image_url ? <img src={chat.image_url} alt="" className="size-full object-cover" /> : <Package size={20} />}</span>
          <span className="min-w-0"><span className="block truncate text-sm font-semibold">{chat.listing_title}</span><span className="text-sm font-bold text-[#c2410c]">{formatPrice(chat.price)}</span></span>
        </Link>
        <h4 className="mb-2 mt-4 text-xs font-semibold uppercase tracking-wide text-[#6b7280]">Shared photos</h4>
        {media.isLoading ? <p className="text-xs text-[#6b7280]">Loading…</p> : (media.data || []).length === 0 ? <p className="text-xs text-[#9ca3af]">No photos shared yet.</p> : (
          <div className="grid grid-cols-3 gap-1.5">{media.data.map((item) => <button key={item.id} type="button" onClick={() => onOpenImage(item.attachment_url)} aria-label="Open photo"><ProtectedImage src={item.attachment_url} alt="" className="aspect-square w-full rounded-lg object-cover" /></button>)}</div>
        )}
        <div className="mt-5 space-y-0.5">
          <button type="button" onClick={onMute} className={row}>{chat.muted ? <Bell size={18} /> : <BellOff size={18} />}{chat.muted ? 'Unmute notifications' : 'Mute notifications'}</button>
          <button type="button" disabled={permissionLoading || permissionBusy} onClick={onTogglePermission} className={`${row} justify-between disabled:cursor-not-allowed disabled:opacity-50`}><span className="flex items-center gap-3"><MessageCircle size={18} /> Accept new messages</span><span className={`rounded-full px-2 py-0.5 text-xs font-bold ${permission ? 'bg-green-100 text-green-700' : 'bg-[#f3f4f6] text-[#6b7280]'}`}>{permissionLoading || permissionBusy ? '…' : permission ? 'On' : 'Off'}</span></button>
          <button type="button" onClick={() => onDialog({ type: 'delete' })} className={row}><Trash2 size={18} /> Delete chat</button>
          <button type="button" disabled={blockStatusLoading} onClick={() => onDialog({ type: blocked ? 'unblock' : 'block' })} className={`${row} ${blocked ? 'text-[#166534]' : 'text-red-600'} disabled:cursor-not-allowed disabled:opacity-50`}><Ban size={18} /> {blockStatusLoading ? 'Checking block status…' : blocked ? `Unblock ${chat.other_name}` : `Block ${chat.other_name}`}</button>
          <button type="button" onClick={() => onDialog({ type: 'report' })} className={`${row} text-red-600`}><Flag size={18} /> Report</button>
        </div>
      </div>
    </div>
  );
}

function ChatWindow({ activeId, listItem, currentUserId, onBack, onClosed, notify }) {
  const queryClient = useQueryClient();
  const [draft, setDraft] = useState('');
  const [editing, setEditing] = useState(null);
  const [pending, setPending] = useState([]);
  const [showInfo, setShowInfo] = useState(false);
  const [showEmoji, setShowEmoji] = useState(false);
  const [dialog, setDialog] = useState(null);
  const [reason, setReason] = useState('');
  const [lightbox, setLightbox] = useState(null);
  const [busy, setBusy] = useState(false);
  const [permissionBusy, setPermissionBusy] = useState(false);
  const endRef = useRef(null);
  const typingTimer = useRef(null);
  const lastTypingPing = useRef(0);
  const inputRef = useRef(null);
  const emojiRef = useRef(null);

  const messagesQuery = useQuery({ queryKey: ['marketplace-messages', activeId], queryFn: () => getMarketplaceMessages(activeId), refetchInterval: 6000, retry: false });
  const presenceQuery = useQuery({ queryKey: ['marketplace-presence', activeId], queryFn: () => getMarketplacePresence(activeId), refetchInterval: 8000, retry: false });
  const permissionQuery = useQuery({ queryKey: ['marketplace-message-permission'], queryFn: getMarketplaceMessagePermission });
  const blockTargetId = listItem?.other_user_id ?? messagesQuery.data?.conversation?.other_user_id;
  const blockStatusQuery = useQuery({ queryKey: ['marketplace-user-block-status', blockTargetId], queryFn: () => getMarketplaceUserBlockStatus(blockTargetId), enabled: blockTargetId != null });

  const messages = useMemo(() => messagesQuery.data?.messages || [], [messagesQuery.data]);
  const chat = { ...(messagesQuery.data?.conversation || {}), ...(listItem || {}) };
  const otherId = chat.other_user_id;
  const isMine = (message) => (otherId != null ? Number(message.sender_user_id) !== Number(otherId) : Number(message.sender_user_id) === Number(currentUserId));
  const presence = presenceQuery.data;
  const refresh = () => { queryClient.invalidateQueries({ queryKey: ['marketplace-messages', activeId] }); queryClient.invalidateQueries({ queryKey: ['marketplace-conversations'] }); };

  useEffect(() => { setDraft(''); setEditing(null); setPending([]); setShowEmoji(false); setShowInfo(false); }, [activeId]);
  useEffect(() => { if (messagesQuery.dataUpdatedAt && Number(listItem?.unread_count) > 0) queryClient.invalidateQueries({ queryKey: ['marketplace-conversations'] }); }, [messagesQuery.dataUpdatedAt]); // eslint-disable-line
  useLayoutEffect(() => { endRef.current?.scrollIntoView({ block: 'end' }); }, [messages.length, pending.length, activeId, Boolean(presence?.typing)]);
  useEffect(() => {
    if (!showEmoji) return undefined;
    const onPointer = (event) => { if (emojiRef.current && !emojiRef.current.contains(event.target)) setShowEmoji(false); };
    const onKey = (event) => { if (event.key === 'Escape') setShowEmoji(false); };
    document.addEventListener('mousedown', onPointer);
    document.addEventListener('touchstart', onPointer);
    document.addEventListener('keydown', onKey);
    return () => { document.removeEventListener('mousedown', onPointer); document.removeEventListener('touchstart', onPointer); document.removeEventListener('keydown', onKey); };
  }, [showEmoji]);
  useEffect(() => () => { if (typingTimer.current) window.clearTimeout(typingTimer.current); }, []);

  const send = async (item) => {
    setPending((list) => list.map((p) => (p.id === item.id ? { ...p, failed: false } : p)));
    try {
      await sendMarketplaceMessage(activeId, item.image ? { type: 'IMAGE', attachmentUrl: item.image } : { type: 'TEXT', body: item.body });
      setPending((list) => list.filter((p) => p.id !== item.id));
      refresh();
    } catch (error) {
      setPending((list) => list.map((p) => (p.id === item.id ? { ...p, failed: true, error: apiErrorMessage(error, 'Message not sent.') } : p)));
    }
  };
  const submit = async (event) => {
    event.preventDefault();
    const body = draft.trim();
    if (editing) {
      if (!body) return;
      try { await editMarketplaceMessage(activeId, editing.id, body); setEditing(null); setDraft(''); refresh(); }
      catch (error) { notify(apiErrorMessage(error, 'Could not edit this message.')); }
      return;
    }
    const item = body ? { id: `tmp-${Date.now()}`, body } : { id: `tmp-${Date.now()}`, body: '👍' };
    setDraft(''); setShowEmoji(false);
    setMarketplaceTyping(activeId, false).catch(() => {});
    setPending((list) => [...list, item]);
    send(item);
  };
  const onDraftChange = (event) => {
    setDraft(event.target.value);
    if (editing) return;
    if (Date.now() - lastTypingPing.current > 3000) { lastTypingPing.current = Date.now(); setMarketplaceTyping(activeId, true).catch(() => {}); }
    if (typingTimer.current) window.clearTimeout(typingTimer.current);
    typingTimer.current = window.setTimeout(() => { lastTypingPing.current = 0; setMarketplaceTyping(activeId, false).catch(() => {}); }, 2000);
  };
  const sendImage = async (event) => {
    const file = event.target.files?.[0];
    event.target.value = '';
    if (!file) return;
    if (file.size > 5 * 1024 * 1024) { notify('Image must be 5 MB or smaller.'); return; }
    const item = { id: `tmp-${Date.now()}`, image: null, body: 'Sending photo…', uploading: true };
    setPending((list) => [...list, item]);
    try {
      const uploaded = await uploadMarketplaceChatImage(activeId, file);
      setPending((list) => list.filter((p) => p.id !== item.id));
      const next = { id: `tmp-${Date.now()}-i`, image: uploaded.url, body: 'Photo' };
      setPending((list) => [...list, next]);
      await send(next);
    } catch (error) {
      setPending((list) => list.filter((p) => p.id !== item.id));
      notify(apiErrorMessage(error, 'Could not send the photo.'));
    }
  };

  const runDialog = async () => {
    if (!dialog) return;
    setBusy(true);
    try {
      if (dialog.type === 'unsend') { await deleteMarketplaceMessage(activeId, dialog.message.id, true); refresh(); }
      else if (dialog.type === 'remove') { await deleteMarketplaceMessage(activeId, dialog.message.id, false); refresh(); }
      else if (dialog.type === 'delete') { await deleteMarketplaceConversation(activeId); queryClient.invalidateQueries({ queryKey: ['marketplace-conversations'] }); onClosed(); }
      else if (dialog.type === 'block') { await blockMarketplaceUser(chat.other_user_id); await blockStatusQuery.refetch(); notify(`${chat.other_name} is blocked.`); refresh(); }
      else if (dialog.type === 'unblock') { await unblockMarketplaceUser(chat.other_user_id); await blockStatusQuery.refetch(); notify(`${chat.other_name} is unblocked.`); refresh(); }
      else if (dialog.type === 'report') {
        if (!reason.trim()) { setBusy(false); return; }
        await reportMarketplaceUser(chat.other_user_id, reason.trim()); notify('Report submitted. Thank you.'); setReason('');
      }
      setDialog(null);
    } catch (error) { notify(apiErrorMessage(error, 'Something went wrong. Please try again.')); }
    finally { setBusy(false); }
  };
  const toggleMute = async () => {
    try { await setMarketplaceConversationMuted(activeId, !chat.muted); queryClient.invalidateQueries({ queryKey: ['marketplace-conversations'] }); }
    catch (error) { notify(apiErrorMessage(error, 'Could not update mute setting.')); }
  };
  const togglePermission = async () => {
    if (permissionQuery.isLoading || permissionBusy || typeof permissionQuery.data?.allow_messages !== 'boolean') return;
    setPermissionBusy(true);
    try {
      await setMarketplaceMessagePermission(!permissionQuery.data.allow_messages);
      await permissionQuery.refetch();
    } catch (error) { notify(apiErrorMessage(error, 'Could not update message settings.')); }
    finally { setPermissionBusy(false); }
  };
  const startEdit = (message) => { setEditing(message); setDraft(message.body || ''); window.setTimeout(() => inputRef.current?.focus(), 0); };

  if (messagesQuery.isError) {
    return <div className="flex flex-1 flex-col items-center justify-center p-8 text-center"><p className="font-semibold">This conversation isn’t available.</p><p className="mt-1 text-sm text-[#6b7280]">It may have been deleted or you no longer have access.</p><button type="button" onClick={onBack} className="mt-4 rounded-full bg-[#c2410c] px-5 py-2 text-sm font-semibold text-white">Back to messages</button></div>;
  }

  const lastOwnIndex = messages.reduce((acc, message, index) => (isMine(message) ? index : acc), -1);
  const profile = profilePath(chat.other_username);
  const status = presence?.online ? 'Active now' : presence?.last_active_at ? `Active ${timeAgo(presence.last_active_at).replace('Yesterday', 'yesterday')}` : 'Marketplace member';
  const headerIdentity = (
    <>
      <Avatar name={chat.other_name} url={chat.other_avatar_url} size={42} />
      <span className="min-w-0 text-left"><span className="block truncate text-[15px] font-bold text-[#111827]">{chat.other_name || 'Marketplace chat'}</span><span className={`block truncate text-xs ${presence?.online ? 'font-medium text-green-600' : 'text-[#6b7280]'}`}>{status}</span></span>
    </>
  );

  return (
    <div className="flex min-h-0 flex-1">
      <section className="flex min-w-0 flex-1 flex-col" aria-label={`Chat with ${chat.other_name || 'seller'}`}>
        <header className="flex h-16 shrink-0 items-center gap-2 border-b border-[#eef0f4] px-3">
          <button type="button" onClick={onBack} aria-label="Back to messages" className="rounded-full p-2 hover:bg-[#f3f4f6] md:hidden"><ArrowLeft size={21} /></button>
          {profile ? <Link to={profile} className="flex min-w-0 flex-1 items-center gap-3 rounded-lg py-1 hover:opacity-80" title="View profile">{headerIdentity}</Link> : <div className="flex min-w-0 flex-1 items-center gap-3">{headerIdentity}</div>}
          <button type="button" onClick={() => setShowInfo((value) => !value)} aria-label="Conversation details" aria-pressed={showInfo} className={`rounded-full p-2 hover:bg-[#f3f4f6] ${showInfo ? 'text-[#c2410c]' : ''}`}><Info size={22} /></button>
        </header>

        {blockStatusQuery.data?.blocked ? (
          <div className="flex min-h-0 flex-1 flex-col items-center justify-center px-6 py-10 text-center">
            <Ban size={34} className="mb-4 text-[#111827]" strokeWidth={1.8} />
            <h3 className="max-w-md text-lg font-semibold leading-7 text-[#111827]">
              You blocked messages and calls from {chat.other_name}'s account
            </h3>
            <p className="mt-2 max-w-md text-sm leading-6 text-[#6b7280]">
              You can't message or call them in this chat, and you won't receive their messages or calls.
            </p>
            <button
              type="button"
              onClick={() => setDialog({ type: 'unblock' })}
              className="mt-5 w-full max-w-md rounded-xl bg-[#e5e5e8] px-5 py-3 text-base font-semibold text-[#111827] transition hover:bg-[#d9d9dd]"
            >
              Unblock
            </button>
          </div>
        ) : (
          <>
        <div className="min-h-0 flex-1 overflow-y-auto overflow-x-hidden px-4 pb-3 pt-4">
          {chat.listing_title && (
            <Link to={`/marketplace/listing/${chat.listing_id}`} className="mx-auto mb-4 flex max-w-xs items-center gap-3 rounded-2xl border border-[#e5e7eb] p-2.5 hover:bg-[#f9fafb]">
              <span className="flex size-14 shrink-0 items-center justify-center overflow-hidden rounded-xl bg-[#eceff4] text-[#9ca3af]">{chat.image_url ? <img src={chat.image_url} alt="" className="size-full object-cover" /> : <Package size={20} />}</span>
              <span className="min-w-0"><span className="block truncate text-sm font-semibold">{chat.listing_title}</span><span className="text-sm font-bold text-[#c2410c]">{formatPrice(chat.price)}</span><span className="block text-xs text-[#6b7280]">View listing</span></span>
            </Link>
          )}
          {messagesQuery.isLoading && <p className="py-10 text-center text-sm text-[#6b7280]"><LoaderCircle className="mx-auto mb-2 animate-spin" size={20} />Loading messages…</p>}
          {!messagesQuery.isLoading && messages.length === 0 && pending.length === 0 && (
            <div className="flex flex-col items-center py-10 text-center"><Avatar name={chat.other_name} url={chat.other_avatar_url} size={72} /><p className="mt-3 font-bold">{chat.other_name}</p><p className="mt-1 text-sm text-[#6b7280]">Say hello and ask about this item.</p></div>
          )}
          {messages.map((message, index) => {
            const prev = messages[index - 1]; const next = messages[index + 1];
            const time = new Date(message.created_at).getTime();
            const gapBefore = prev ? time - new Date(prev.created_at).getTime() : Infinity;
            const gapAfter = next ? new Date(next.created_at).getTime() - time : Infinity;
            const first = !prev || isMine(prev) !== isMine(message) || gapBefore > GROUP_GAP_MS;
            const last = !next || isMine(next) !== isMine(message) || gapAfter > GROUP_GAP_MS;
            const mine = isMine(message);
            return (
              <div key={message.id}>
                {gapBefore > SEPARATOR_GAP_MS && <p className="my-4 text-center text-xs font-medium text-[#9ca3af]">{new Date(message.created_at).toLocaleString([], { weekday: 'short', month: 'short', day: 'numeric', hour: 'numeric', minute: '2-digit' })}</p>}
                <MessageBubble risky={RISKY_TEXT.test(message.body || '')} message={message} mine={mine} first={first} last={last} otherName={chat.other_name} otherAvatar={chat.other_avatar_url} seen={mine && index === lastOwnIndex && Boolean(message.read_at)}
                  onEdit={startEdit} onUnsend={(m) => setDialog({ type: 'unsend', message: m })} onRemove={(m) => setDialog({ type: 'remove', message: m })} onOpenImage={setLightbox} />
              </div>
            );
          })}
          {pending.map((item) => (
            <div key={item.id} className="mt-1 flex flex-col items-end">
              <p className={`max-w-[78%] whitespace-pre-wrap wrap-break-word rounded-3xl px-4 py-2 text-[15px] ${item.failed ? 'border border-red-300 bg-red-50 text-red-700' : 'bg-linear-to-br from-[#c2410c] to-[#ea580c] text-white opacity-70'}`}>{item.image ? '📷 Photo' : item.body}</p>
              {item.failed ? <p className="mt-0.5 text-xs text-red-600">{item.error} <button type="button" onClick={() => send(item)} className="font-semibold underline">Retry</button> · <button type="button" onClick={() => setPending((list) => list.filter((p) => p.id !== item.id))} className="font-semibold underline">Remove</button></p> : <p className="mt-0.5 text-[11px] text-[#9ca3af]">Sending…</p>}
            </div>
          ))}
          {Boolean(presence?.typing) && (
            <div className="mt-3 flex items-end gap-2" aria-live="polite"><Avatar name={chat.other_name} url={chat.other_avatar_url} size={28} /><span className="flex gap-1 rounded-3xl bg-[#f1f2f6] px-4 py-3" aria-label={`${chat.other_name} is typing`}>{[0, 150, 300].map((delay) => <span key={delay} style={{ animationDelay: `${delay}ms` }} className="size-1.5 animate-bounce rounded-full bg-[#9ca3af]" />)}</span></div>
          )}
          <div ref={endRef} />
        </div>

        {editing && <div className="flex items-center justify-between border-t border-[#eef0f4] bg-[#fff7f0] px-4 py-2 text-xs"><span className="font-semibold text-[#c2410c]">Editing message</span><button type="button" onClick={() => { setEditing(null); setDraft(''); }} className="font-semibold text-[#6b7280] hover:underline">Cancel</button></div>}
        <form onSubmit={submit} className="relative shrink-0 border-t border-[#eef0f4] p-3">
          <div ref={emojiRef} className="contents">
          {showEmoji && (
            <div className="absolute bottom-full left-3 mb-2 grid w-64 grid-cols-5 gap-1 rounded-2xl border border-[#e5e7eb] bg-white p-2 shadow-lg" role="menu" aria-label="Emoji">
              {EMOJIS.map((emoji) => <button key={emoji} type="button" role="menuitem" onClick={() => { setDraft((value) => value + emoji); inputRef.current?.focus(); }} className="rounded-lg p-1.5 text-xl hover:bg-[#f3f4f6]">{emoji}</button>)}
            </div>
          )}
          <div className="flex items-center gap-1 rounded-full border border-[#e1e4ec] bg-white py-1 pl-2 pr-1.5 focus-within:border-[#c2410c]">
            <button type="button" onClick={() => setShowEmoji((value) => !value)} aria-label="Add emoji" aria-expanded={showEmoji} className="rounded-full p-2 text-[#374151] hover:bg-[#f3f4f6]"><Smile size={22} /></button>
            <input ref={inputRef} id="marketplace-chat-message" name="message" aria-label="Message" autoComplete="off" value={draft} onChange={onDraftChange} maxLength={5000} placeholder="Message…" className="h-10 min-w-0 flex-1 bg-transparent px-1 text-[15px] outline-none" />
            {draft.trim() ? (
              <button type="submit" className="flex h-9 items-center gap-1 rounded-full px-3 text-sm font-bold text-[#c2410c] hover:bg-[#fff1e6]" aria-label={editing ? 'Save edit' : 'Send message'}>{editing ? 'Save' : <Send size={20} />}</button>
            ) : (
              <>
                <label className="cursor-pointer rounded-full p-2 text-[#374151] hover:bg-[#f3f4f6]" title="Send a photo"><ImagePlus size={22} /><span className="sr-only">Send a photo</span><input id="marketplace-chat-image" name="chatImage" type="file" accept="image/jpeg,image/png,image/webp,image/avif" className="sr-only" onChange={sendImage} /></label>
                <button type="submit" aria-label="Send like" className="rounded-full p-2 text-xl hover:bg-[#f3f4f6]">👍</button>
              </>
            )}
          </div>
          </div>
        </form>
          </>
        )}
      </section>

      {showInfo && (
        <aside className="absolute inset-0 z-30 flex flex-col bg-white md:static md:inset-auto md:z-auto md:w-80 md:shrink-0 md:border-l md:border-[#eef0f4]">
          <InfoPanel chat={chat} conversationId={activeId} permission={permissionQuery.data?.allow_messages} permissionLoading={permissionQuery.isLoading || permissionQuery.isError} permissionBusy={permissionBusy} blocked={Boolean(blockStatusQuery.data?.blocked)} blockStatusLoading={blockStatusQuery.isLoading || blockStatusQuery.isError} onClose={() => setShowInfo(false)} onMute={toggleMute} onTogglePermission={togglePermission} onDialog={setDialog} onOpenImage={setLightbox} />
        </aside>
      )}

      {dialog && (
        <Dialog title={{ unsend: 'Unsend message?', remove: 'Remove for you?', delete: 'Delete this chat?', block: `Block ${chat.other_name}?`, unblock: `Unblock ${chat.other_name}?`, report: `Report ${chat.other_name}` }[dialog.type]} onClose={() => { setDialog(null); setReason(''); }}>
          <p className="mt-2 text-sm text-[#6b7280]">
            {dialog.type === 'unsend' && 'This removes the message for everyone in the chat.'}
            {dialog.type === 'remove' && 'The message is hidden from your view only. The other person can still see it.'}
            {dialog.type === 'delete' && 'The chat disappears from your inbox. It comes back if the other person messages you again.'}
            {dialog.type === 'block' && 'They won’t be able to message you or send purchase requests, and you won’t be able to contact them.'}
            {dialog.type === 'unblock' && 'This person will be able to message you again, subject to your message settings.'}
            {dialog.type === 'report' && 'Tell us what happened. Our moderation team reviews every report.'}
          </p>
          {dialog.type === 'report' && <><label htmlFor="marketplace-report-reason" className="sr-only">Reason</label><textarea id="marketplace-report-reason" name="reason" value={reason} onChange={(event) => setReason(event.target.value)} rows={3} maxLength={1000} className="mt-3 w-full rounded-lg border border-[#d1d5db] px-3 py-2 text-sm" placeholder="Reason for report" /></>}
          <div className="mt-5 flex justify-end gap-2">
            <button type="button" onClick={() => { setDialog(null); setReason(''); }} className="rounded-full px-4 py-2 text-sm font-semibold hover:bg-[#f3f4f6]">Cancel</button>
            <button type="button" disabled={busy || (dialog.type === 'report' && !reason.trim())} onClick={runDialog} className={`rounded-full px-5 py-2 text-sm font-semibold text-white disabled:opacity-50 ${dialog.type === 'unsend' ? 'bg-[#c2410c]' : dialog.type === 'unblock' ? 'bg-green-700' : 'bg-red-600'}`}>{{ unsend: 'Unsend', remove: 'Remove', delete: 'Delete', block: 'Block', unblock: 'Unblock', report: 'Submit report' }[dialog.type]}</button>
          </div>
        </Dialog>
      )}

      {lightbox && (
        <div className="fixed inset-0 z-1320 flex items-center justify-center bg-black/85 p-4" role="presentation" onMouseDown={() => setLightbox(null)}>
          <button type="button" aria-label="Close image" onClick={() => setLightbox(null)} className="absolute right-4 top-4 rounded-full bg-white/15 p-2 text-white hover:bg-white/25"><X size={22} /></button>
          <span onMouseDown={(event) => event.stopPropagation()}><ProtectedImage src={lightbox} alt="Shared photo" className="max-h-[90dvh] max-w-full rounded-xl object-contain" /></span>
        </div>
      )}
    </div>
  );
}

function MarketplaceInbox({ conversations, loading, error, activeId, currentUserId, accessToken, onSelect, onBack, notify }) {
  const queryClient = useQueryClient();
  const listItem = conversations.find((item) => String(item.id) === String(activeId));

  // Realtime push over the existing STOMP-over-WebSocket endpoint; polling above is only a fallback.
  useEffect(() => {
    if (!accessToken) return undefined;
    let disposed = false;
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    const socket = new WebSocket(`${protocol}//${window.location.host}/ws/notifications`);
    socket.onopen = () => {
      if (disposed) { socket.close(); return; }
      socket.send(`CONNECT\naccept-version:1.2\nhost:${window.location.host}\nAuthorization:Bearer ${accessToken}\n\n\u0000`);
    };
    socket.onmessage = (event) => {
      if (disposed) return;
      const frame = String(event.data || '');
      if (frame.startsWith('CONNECTED')) socket.send('SUBSCRIBE\nid:marketplace-chat\ndestination:/user/queue/marketplace\nack:auto\n\n\u0000');
      else if (frame.startsWith('MESSAGE')) {
        queryClient.invalidateQueries({ queryKey: ['marketplace-conversations'] });
        queryClient.invalidateQueries({ queryKey: ['marketplace-messages'] });
        queryClient.invalidateQueries({ queryKey: ['marketplace-presence'] });
      }
    };
    return () => { disposed = true; if (socket.readyState === WebSocket.OPEN) socket.close(); };
  }, [accessToken, queryClient]);

  return (
    <div className="relative flex h-[calc(100dvh-11rem)] min-h-130 overflow-hidden rounded-2xl border border-[#e8eaf0] bg-white">
      <aside className={`${activeId ? 'hidden md:flex' : 'flex'} w-full min-w-0 flex-col border-[#eef0f4] md:w-85 md:shrink-0 md:border-r`}>
        <ConversationList conversations={conversations} loading={loading} error={error} activeId={activeId} onSelect={onSelect} notify={notify} />
      </aside>
      <div className={`${activeId ? 'flex' : 'hidden md:flex'} relative min-w-0 flex-1`}>
        {activeId ? (
          <ChatWindow key={activeId} activeId={activeId} listItem={listItem} currentUserId={currentUserId} onBack={onBack} onClosed={onBack} notify={notify} />
        ) : (
          <div className="flex flex-1 flex-col items-center justify-center p-8 text-center">
            <span className="flex size-20 items-center justify-center rounded-full border-2 border-[#111827] text-[#111827]"><Send size={34} /></span>
            <h3 className="mt-4 text-xl font-bold">Your messages</h3>
            <p className="mt-1 max-w-xs text-sm text-[#6b7280]">Chat privately with buyers and sellers about listings. Select a conversation to start.</p>
          </div>
        )}
      </div>
    </div>
  );
}

export default MarketplaceInbox;
