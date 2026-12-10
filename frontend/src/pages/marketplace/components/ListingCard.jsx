import { memo } from 'react';
import { Link } from 'react-router-dom';
import { Heart, Package } from 'lucide-react';
import { formatPrice, timeAgo } from '../marketplaceUtils';

const ghostButton = 'rounded-lg px-2.5 py-1.5 text-xs font-semibold transition focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#c2410c]';

function ListingCard({ listing, saved, onSave, currentUserId, isSelling, onEdit, onStatus, onDelete, onRenew, onInsights }) {
  const isOwner = currentUserId != null && Number(currentUserId) === Number(listing.sellerId);
  const editable = ['ACTIVE', 'HIDDEN'].includes(listing.status);
  const place = [listing.city, listing.district].filter(Boolean).join(', ');
  const posted = timeAgo(listing.createdAt);

  return (
    <article className="group flex min-w-0 flex-col overflow-hidden rounded-2xl border border-[#e8eaf0] bg-white transition hover:-translate-y-0.5 hover:shadow-lg">
      <div className="relative">
        <Link to={`/marketplace/listing/${listing.id}`} className="block" aria-label={`${listing.title}, ${formatPrice(listing.price)}`}>
          <div className="relative aspect-4/3 overflow-hidden bg-[#eceff4]">
            {listing.imageUrl ? (
              <img src={listing.imageUrl} alt="" width={640} height={480} loading="lazy" decoding="async" className="h-full w-full object-cover transition duration-300 group-hover:scale-[1.03]" />
            ) : (
              <div className="flex h-full items-center justify-center text-[#9aa3b2]"><Package size={40} strokeWidth={1.4} /></div>
            )}
          </div>
        </Link>
        <span className="pointer-events-none absolute left-3 top-3 rounded-md bg-white px-2 py-0.5 text-xs font-semibold text-[#374151] shadow-sm">
          {listing.condition === 'NEW' ? 'New' : 'Used'}
        </span>
        {!isSelling && !isOwner && (
          <button
            type="button"
            onClick={() => onSave(listing)}
            aria-pressed={saved}
            aria-label={saved ? 'Remove from saved' : 'Save listing'}
            className="absolute right-3 top-3 flex size-9 items-center justify-center rounded-full bg-white text-[#374151] shadow-sm transition hover:scale-105 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#c2410c]"
          >
            <Heart size={18} className={saved ? 'text-[#c2410c]' : ''} fill={saved ? 'currentColor' : 'none'} />
          </button>
        )}
        {isSelling && listing.status !== 'ACTIVE' && (
          <span className="absolute right-3 top-3 rounded-md bg-[#111827]/85 px-2 py-0.5 text-xs font-semibold text-white">{listing.status}</span>
        )}
      </div>

      <Link to={`/marketplace/listing/${listing.id}`} className="block flex-1 px-4 pb-4 pt-3">
        <p className="text-xl font-bold leading-tight text-[#111827]">{formatPrice(listing.price)}</p>
        <h3 className="mt-1 line-clamp-2 text-[15px] font-medium leading-snug text-[#1f2937]">{listing.title}</h3>
        <p className="mt-1 truncate text-sm text-[#6b7280]">{[place, posted].filter(Boolean).join(' · ')}</p>
      </Link>

      {isSelling && (
        <div className="border-t border-[#eef0f4] p-3">
          <p className="mb-2 text-xs text-[#6b7280]">{listing.viewCount ?? 0} views</p>
          <div className="flex flex-wrap gap-1.5">
            {editable && <button type="button" onClick={() => onEdit(listing)} className={`${ghostButton} bg-[#fff1e6] text-[#c2410c] hover:bg-[#ffe4cf]`}>Edit</button>}
            {editable && <button type="button" onClick={() => onStatus(listing.id, listing.status === 'HIDDEN' ? 'ACTIVE' : 'HIDDEN')} className={`${ghostButton} bg-[#f3f4f6] text-[#1f2937] hover:bg-[#e5e7eb]`}>{listing.status === 'HIDDEN' ? 'Unhide' : 'Hide'}</button>}
            {editable && <button type="button" onClick={() => onStatus(listing.id, 'SOLD')} className={`${ghostButton} bg-[#f3f4f6] text-[#1f2937] hover:bg-[#e5e7eb]`}>Mark sold</button>}
            {listing.status === 'EXPIRED' && <button type="button" onClick={() => onRenew(listing.id)} className={`${ghostButton} bg-[#fff1e6] text-[#c2410c] hover:bg-[#ffe4cf]`}>Renew</button>}
            <button type="button" onClick={() => onInsights(listing.id)} className={`${ghostButton} bg-[#f3f4f6] text-[#1f2937] hover:bg-[#e5e7eb]`}>Insights</button>
            <button type="button" onClick={() => onDelete(listing)} className={`${ghostButton} bg-red-50 text-red-600 hover:bg-red-100`}>Delete</button>
          </div>
        </div>
      )}
    </article>
  );
}

export default memo(ListingCard);
