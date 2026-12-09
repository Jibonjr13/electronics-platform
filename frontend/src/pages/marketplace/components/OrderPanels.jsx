import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Package, Star } from 'lucide-react';
import { reviewMarketplaceSeller } from '../../../api/marketplaceApi';
import { ORDER_STATUS_STYLES, formatPrice, timeAgo, apiErrorMessage } from '../marketplaceUtils';

function StatusBadge({ status }) {
  return <span className={`rounded-full px-2.5 py-1 text-xs font-semibold ${ORDER_STATUS_STYLES[status] || 'bg-slate-100 text-slate-600'}`}>{status.charAt(0) + status.slice(1).toLowerCase()}</span>;
}

function Thumb({ url }) {
  return (
    <span className="flex size-16 shrink-0 items-center justify-center overflow-hidden rounded-xl bg-[#eceff4] text-[#9aa3b2]">
      {url ? <img src={url} alt="" className="size-full object-cover" /> : <Package size={22} />}
    </span>
  );
}

const primaryBtn = 'rounded-lg bg-[#c2410c] px-3 py-2 text-xs font-semibold text-white hover:bg-[#9a3412] disabled:opacity-50';
const secondaryBtn = 'rounded-lg border border-[#d1d5db] bg-white px-3 py-2 text-xs font-semibold text-[#1f2937] hover:bg-[#f3f4f6] disabled:opacity-50';

function PanelShell({ title, loading, empty, children, isEmpty }) {
  return (
    <section className="mb-6" aria-label={title}>
      <h2 className="mb-3 text-base font-bold text-[#111827]">{title}</h2>
      {loading ? <p className="rounded-2xl bg-white p-5 text-sm text-[#6b7280]">Loading…</p>
        : isEmpty ? <p className="rounded-2xl border border-dashed border-[#d1d5db] bg-white p-5 text-sm text-[#6b7280]">{empty}</p>
        : <ul className="space-y-3">{children}</ul>}
    </section>
  );
}

export function MarketplaceSellerOrders({ orders, loading, busy, onUpdate }) {
  return (
    <PanelShell title="Purchase requests" loading={loading} isEmpty={orders.length === 0} empty="No purchase requests yet. Requests from buyers will show up here.">
      {orders.map((order) => (
        <li key={order.id} className="flex flex-wrap items-center gap-3 rounded-2xl border border-[#e8eaf0] bg-white p-3">
          <Thumb url={order.image_url} />
          <div className="min-w-0 flex-1">
            <Link to={`/marketplace/listing/${order.listing_id}`} className="block truncate text-sm font-semibold text-[#111827] hover:underline">{order.listing_title}</Link>
            <p className="mt-0.5 text-sm text-[#374151]">{formatPrice(order.price)} · from {order.buyer_username ? <Link to={`/users/${encodeURIComponent(order.buyer_username)}`} className="font-medium text-[#c2410c] hover:underline">{order.buyer_name}</Link> : order.buyer_name}</p>
            {order.buyer_note && <p className="mt-1 line-clamp-2 text-xs text-[#6b7280]">“{order.buyer_note}”</p>}
            <p className="mt-0.5 text-xs text-[#9ca3af]">{timeAgo(order.created_at)}</p>
          </div>
          <div className="flex items-center gap-2">
            <StatusBadge status={order.status} />
            {order.status === 'REQUESTED' && (
              <>
                <button type="button" disabled={busy} onClick={() => onUpdate(order.id, 'ACCEPTED')} className={primaryBtn}>Accept</button>
                <button type="button" disabled={busy} onClick={() => onUpdate(order.id, 'REJECTED')} className={secondaryBtn}>Decline</button>
              </>
            )}
            {order.status === 'ACCEPTED' && <button type="button" disabled={busy} onClick={() => onUpdate(order.id, 'COMPLETED')} className={primaryBtn}>Mark completed</button>}
          </div>
        </li>
      ))}
    </PanelShell>
  );
}

function ReviewForm({ order, onDone }) {
  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState('');
  const [error, setError] = useState('');
  const [pending, setPending] = useState(false);
  const submit = async (event) => {
    event.preventDefault();
    setPending(true); setError('');
    try { await reviewMarketplaceSeller(order.listing_id, rating, comment.trim()); onDone('Thanks for your review.'); }
    catch (err) { setError(apiErrorMessage(err, 'Could not save your review.')); }
    finally { setPending(false); }
  };
  return (
    <form onSubmit={submit} className="mt-3 w-full rounded-xl bg-[#f9fafb] p-3">
      <div className="flex items-center gap-1" role="radiogroup" aria-label="Rating">
        {[1, 2, 3, 4, 5].map((value) => (
          <button key={value} type="button" role="radio" aria-checked={rating === value} aria-label={`${value} star${value > 1 ? 's' : ''}`} onClick={() => setRating(value)} className="p-0.5">
            <Star size={22} className={value <= rating ? 'text-amber-500' : 'text-[#d1d5db]'} fill={value <= rating ? 'currentColor' : 'none'} />
          </button>
        ))}
      </div>
      <label htmlFor={`review-${order.id}`} className="sr-only">Review comment</label>
      <textarea id={`review-${order.id}`} name="comment" value={comment} onChange={(event) => setComment(event.target.value)} maxLength={2000} rows={2} placeholder="How was your experience with the seller? (optional)" className="mt-2 w-full rounded-lg border border-[#d1d5db] bg-white px-3 py-2 text-sm" />
      {error && <p role="alert" className="mt-1 text-xs text-red-600">{error}</p>}
      <div className="mt-2 flex gap-2"><button type="submit" disabled={pending} className={primaryBtn}>{pending ? 'Saving…' : 'Submit review'}</button><button type="button" onClick={() => onDone('')} className={secondaryBtn}>Cancel</button></div>
    </form>
  );
}

export function MarketplacePurchases({ orders, loading, busy, onUpdate, onNotice }) {
  const [reviewing, setReviewing] = useState(null);
  return (
    <PanelShell title="Buying history" loading={loading} isEmpty={orders.length === 0} empty="You haven't requested to buy anything yet.">
      {orders.map((order) => (
        <li key={order.id} className="rounded-2xl border border-[#e8eaf0] bg-white p-3">
          <div className="flex flex-wrap items-center gap-3">
            <Thumb url={order.image_url} />
            <div className="min-w-0 flex-1">
              <Link to={`/marketplace/listing/${order.listing_id}`} className="block truncate text-sm font-semibold text-[#111827] hover:underline">{order.listing_title}</Link>
              <p className="mt-0.5 text-sm text-[#374151]">{formatPrice(order.price)}</p>
              {order.seller_note && <p className="mt-1 line-clamp-2 text-xs text-[#6b7280]">Seller: “{order.seller_note}”</p>}
              <p className="mt-0.5 text-xs text-[#9ca3af]">Requested {timeAgo(order.created_at)}</p>
            </div>
            <div className="flex items-center gap-2">
              <StatusBadge status={order.status} />
              {order.status === 'REQUESTED' && <button type="button" disabled={busy} onClick={() => onUpdate(order.id, 'CANCELLED')} className={secondaryBtn}>Cancel request</button>}
              {order.status === 'COMPLETED' && reviewing !== order.id && <button type="button" onClick={() => setReviewing(order.id)} className={secondaryBtn}>Review seller</button>}
            </div>
          </div>
          {reviewing === order.id && <ReviewForm order={order} onDone={(message) => { setReviewing(null); if (message) onNotice(message); }} />}
        </li>
      ))}
    </PanelShell>
  );
}
