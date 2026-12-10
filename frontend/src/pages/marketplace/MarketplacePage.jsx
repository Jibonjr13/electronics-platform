import { useEffect, useMemo, useRef, useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Bell, Bookmark, Home, LoaderCircle, MessageCircle, Package, Search, Tag, User } from 'lucide-react';
import { useAuth } from '../../context/useAuth';
import {
  createMarketplaceListing, deleteMarketplaceListing, getMarketplaceCategories, getMarketplaceConversations, getMarketplaceFeed,
  getMarketplaceListing, getMarketplaceListingInsights, getMarketplacePurchases, getMarketplaceSellerOrders,
  getMyMarketplaceListings, getSavedMarketplaceListings, marketplaceHeartbeat, placeMarketplaceOrder,
  recordMarketplaceActivity, renewMarketplaceListing, reportMarketplaceListing, saveMarketplaceListing,
  startMarketplaceConversation, unsaveMarketplaceListing, updateMarketplaceListing, updateMarketplaceListingStatus,
  updateMarketplaceOrder,
} from '../../api/marketplaceApi';
import ListingCard from './components/ListingCard';
import ListingDetails from './components/ListingDetails';
import ListingFormModal from './components/ListingFormModal';
import MarketplaceInbox from './components/MarketplaceInbox';
import { MarketplacePurchases, MarketplaceSellerOrders } from './components/OrderPanels';
import { ConditionFilter, LocationFilter, PriceFilter, SortFilter, pillClass } from './components/FilterBar';
import { DEFAULT_LOCATION, apiErrorMessage } from './marketplaceUtils';

const EMPTY = [];
const PRIVATE_TABS = ['saved', 'selling', 'inbox', 'purchases'];
const FILTER_KEYS = ['keyword', 'category', 'minPrice', 'maxPrice', 'condition', 'sort', 'location', 'latitude', 'longitude', 'radiusKm', 'loc'];
const TITLES = { home: "Today's picks", saved: 'Saved listings', selling: 'My listings', purchases: 'Buying history', inbox: 'Inbox' };

function EmptyState({ title, description, action }) {
  return (
    <div className="rounded-2xl border border-dashed border-[#d1d5db] bg-white px-5 py-14 text-center">
      <span className="mx-auto flex size-12 items-center justify-center rounded-full bg-[#f3f4f6] text-[#6b7280]"><Package size={22} aria-hidden="true" /></span>
      <h3 className="mt-3 text-base font-bold text-[#111827]">{title}</h3>
      <p className="mx-auto mt-1 max-w-sm text-sm text-[#6b7280]">{description}</p>
      {action}
    </div>
  );
}

function SkeletonGrid() {
  return (
    <div className="grid grid-cols-2 gap-4 md:grid-cols-3 xl:grid-cols-4" aria-busy="true" aria-label="Loading listings">
      {Array.from({ length: 8 }, (_, index) => (
        <div key={index} className="animate-pulse overflow-hidden rounded-2xl border border-[#e8eaf0] bg-white">
          <div className="aspect-4/3 bg-[#eceff4]" />
          <div className="space-y-2 p-4"><div className="h-5 w-1/2 rounded bg-[#eceff4]" /><div className="h-4 w-4/5 rounded bg-[#eceff4]" /><div className="h-3 w-2/3 rounded bg-[#eceff4]" /></div>
        </div>
      ))}
    </div>
  );
}

function NavItem({ active, icon: Icon, label, onClick, to }) {
  const cls = `flex w-full items-center gap-3 rounded-xl px-4 py-3 text-left text-[15px] font-medium transition ${active ? 'bg-[#fdebd9] text-[#c2410c]' : 'text-[#1f2937] hover:bg-[#eef0f5]'}`;
  const content = <>{Icon && <Icon size={20} aria-hidden="true" />}{label}</>;
  return to ? <Link to={to} className={cls}>{content}</Link> : <button type="button" onClick={onClick} aria-current={active ? 'page' : undefined} className={cls}>{content}</button>;
}

export default function MarketplacePage() {
  const { listingId } = useParams();
  const [searchParams, setSearchParams] = useSearchParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { isAuthenticated, user, accessToken } = useAuth();
  const isCustomer = Boolean(isAuthenticated && user?.roles?.includes('CUSTOMER'));
  const accountKey = user?.id ?? user?.email ?? 'anonymous';

  const tab = searchParams.get('tab') || 'home';
  const activeConversation = searchParams.get('conversation') || '';
  const [searchInput, setSearchInput] = useState(searchParams.get('keyword') || '');
  const [showForm, setShowForm] = useState(false);
  const [editingListing, setEditingListing] = useState(null);
  const [notice, setNotice] = useState('');
  const sentinelRef = useRef(null);

  const filters = useMemo(() => {
    const anywhere = searchParams.get('loc') === 'any';
    const location = anywhere ? null : {
      name: searchParams.get('location') || DEFAULT_LOCATION.name,
      latitude: searchParams.get('latitude') || DEFAULT_LOCATION.latitude,
      longitude: searchParams.get('longitude') || DEFAULT_LOCATION.longitude,
      radiusKm: searchParams.get('radiusKm') || DEFAULT_LOCATION.radiusKm,
    };
    return {
      keyword: searchParams.get('keyword') || '', category: searchParams.get('category') || '',
      minPrice: searchParams.get('minPrice') || '', maxPrice: searchParams.get('maxPrice') || '',
      condition: searchParams.get('condition') || '', sort: searchParams.get('sort') || 'newest', location,
    };
  }, [searchParams]);

  const feedParams = useMemo(() => ({
    keyword: filters.keyword || undefined, category: filters.category || undefined,
    minPrice: filters.minPrice || undefined, maxPrice: filters.maxPrice || undefined,
    condition: filters.condition || undefined, sort: filters.sort,
    location: filters.location?.name && filters.location.name !== 'Near me' && filters.location.name !== 'Selected area' ? filters.location.name : undefined,
    latitude: filters.location?.latitude, longitude: filters.location?.longitude, radiusKm: filters.location?.radiusKm,
  }), [filters]);

  const categoriesQuery = useQuery({ queryKey: ['marketplace-categories'], queryFn: getMarketplaceCategories, staleTime: 10 * 60 * 1000 });
  const categories = categoriesQuery.data || EMPTY;
  const feedQuery = useInfiniteQuery({
    queryKey: ['marketplace-feed', accountKey, feedParams], initialPageParam: null,
    queryFn: ({ pageParam }) => getMarketplaceFeed({ ...feedParams, cursor: pageParam ?? undefined, size: 20 }),
    getNextPageParam: (last) => (last.hasMore ? last.nextCursor : undefined),
    enabled: tab === 'home' && !listingId,
  });
  const savedQuery = useQuery({ queryKey: ['marketplace-saved', accountKey], queryFn: getSavedMarketplaceListings, enabled: isCustomer });
  const mineQuery = useQuery({ queryKey: ['marketplace-mine', accountKey], queryFn: getMyMarketplaceListings, enabled: isCustomer && tab === 'selling', refetchOnMount: 'always' });
  const detailQuery = useQuery({ queryKey: ['marketplace-listing', listingId], queryFn: () => getMarketplaceListing(listingId), enabled: Boolean(listingId) });
  const conversationsQuery = useQuery({ queryKey: ['marketplace-conversations', accountKey], queryFn: getMarketplaceConversations, enabled: isCustomer && tab === 'inbox', refetchInterval: tab === 'inbox' ? 8000 : false });
  const purchasesQuery = useQuery({ queryKey: ['marketplace-purchases', accountKey], queryFn: getMarketplacePurchases, enabled: isCustomer && tab === 'purchases' });
  const sellerOrdersQuery = useQuery({ queryKey: ['marketplace-seller-orders', accountKey], queryFn: getMarketplaceSellerOrders, enabled: isCustomer && tab === 'selling' });

  const savedListings = savedQuery.data || EMPTY;
  const savedIds = useMemo(() => new Set(savedListings.map((item) => item.id)), [savedListings]);
  const feedListings = useMemo(() => feedQuery.data?.pages.flatMap((page) => page.items) || EMPTY, [feedQuery.data]);
  const total = feedQuery.data?.pages?.[0]?.total;
  const myListings = mineQuery.data || EMPTY;

  const toast = (message) => setNotice(message);
  const refreshAll = () => {
    queryClient.invalidateQueries({ queryKey: ['marketplace-feed'] });
    queryClient.invalidateQueries({ queryKey: ['marketplace-mine'] });
    queryClient.invalidateQueries({ queryKey: ['marketplace-saved'] });
  };
  const onError = (fallback) => (error) => toast(apiErrorMessage(error, fallback));

  const createMutation = useMutation({ mutationFn: createMarketplaceListing, onSuccess: () => { refreshAll(); setShowForm(false); goTab('selling'); toast('Your listing has been published.'); } });
  const editMutation = useMutation({ mutationFn: ({ id, payload }) => updateMarketplaceListing(id, payload), onSuccess: () => { refreshAll(); setEditingListing(null); toast('Your listing has been updated.'); } });
  const saveMutation = useMutation({ mutationFn: ({ id, shouldSave }) => (shouldSave ? saveMarketplaceListing(id) : unsaveMarketplaceListing(id)), onSuccess: (_d, v) => { queryClient.invalidateQueries({ queryKey: ['marketplace-saved'] }); toast(v.shouldSave ? 'Saved to your list.' : 'Removed from saved.'); }, onError: onError('Could not update saved listings.') });
  const statusMutation = useMutation({ mutationFn: ({ id, status }) => updateMarketplaceListingStatus(id, status), onSuccess: () => { refreshAll(); toast('Listing status updated.'); }, onError: onError('Could not update the listing.') });
  const deleteMutation = useMutation({ mutationFn: deleteMarketplaceListing, onSuccess: () => { refreshAll(); toast('Listing deleted.'); }, onError: onError('Could not delete the listing.') });
  const renewMutation = useMutation({ mutationFn: renewMarketplaceListing, onSuccess: () => { refreshAll(); toast('Listing renewed for another 30 days.'); }, onError: onError('Could not renew the listing.') });
  const orderMutation = useMutation({
    mutationFn: ({ id, status }) => updateMarketplaceOrder(id, status),
    onSuccess: () => { ['marketplace-seller-orders', 'marketplace-purchases', 'marketplace-mine', 'marketplace-feed'].forEach((key) => queryClient.invalidateQueries({ queryKey: [key] })); toast('Order updated.'); },
    onError: onError('Could not update the order.'),
  });

  // ---- URL helpers -------------------------------------------------------------------------------------------
  const patchParams = (updates, { reset = false } = {}) => {
    const next = new URLSearchParams(reset ? undefined : searchParams);
    Object.entries(updates).forEach(([key, value]) => { if (value === '' || value == null) next.delete(key); else next.set(key, String(value)); });
    setSearchParams(next);
  };
  function goTab(nextTab) {
    if (PRIVATE_TABS.includes(nextTab) && !isCustomer) { navigate('/login', { state: { from: '/marketplace' } }); return; }
    const next = new URLSearchParams();
    if (nextTab !== 'home') next.set('tab', nextTab);
    else FILTER_KEYS.forEach((key) => { const v = searchParams.get(key); if (v) next.set(key, v); });
    if (listingId) navigate(`/marketplace?${next.toString()}`); else setSearchParams(next);
  }
  const setLocation = (location) => {
    if (!location) patchParams({ loc: 'any', location: '', latitude: '', longitude: '', radiusKm: '' });
    else patchParams({ loc: '', location: location.name, latitude: location.latitude, longitude: location.longitude, radiusKm: location.radiusKm });
  };
  const hasActiveFilters = Boolean(filters.category || filters.minPrice || filters.maxPrice || filters.condition || filters.keyword || filters.sort !== 'newest');
  const clearFilters = () => { setSearchInput(''); patchParams({ keyword: '', category: '', minPrice: '', maxPrice: '', condition: '', sort: '' }); };
  const submitSearch = (event) => {
    event.preventDefault();
    const term = searchInput.trim();
    if (isCustomer && term) recordMarketplaceActivity({ type: 'SEARCH', searchTerm: term }).catch(() => {});
    if (tab !== 'home' || listingId) { navigate(`/marketplace${term ? `?keyword=${encodeURIComponent(term)}` : ''}`); return; }
    patchParams({ keyword: term });
  };

  // ---- Actions -------------------------------------------------------------------------------------------------
  const requireCustomer = (from) => { if (isCustomer) return true; navigate('/login', { state: { from } }); return false; };
  const handleSave = (listing) => {
    if (!requireCustomer('/marketplace')) return;
    const shouldSave = !savedIds.has(listing.id);
    if (shouldSave) recordMarketplaceActivity({ type: 'SAVE', listingId: listing.id }).catch(() => {});
    saveMutation.mutate({ id: listing.id, shouldSave });
  };
  const handleDelete = (listing) => { if (window.confirm(`Delete “${listing.title}”? This cannot be undone.`)) deleteMutation.mutate(listing.id); };
  const handleInsights = async (id) => {
    try { const data = await getMarketplaceListingInsights(id); toast(`Insights — Views: ${data.views}, Saves: ${data.saves}, Messages: ${data.messages}`); }
    catch { toast('Could not load listing insights.'); }
  };
  const openSell = () => { if (requireCustomer('/marketplace')) setShowForm(true); };
  const buyListing = async (listing) => {
    if (!requireCustomer(`/marketplace/listing/${listing.id}`)) return;
    if (!window.confirm(`Send a purchase request for ${listing.title}?`)) return;
    try { await placeMarketplaceOrder(listing.id); toast('Purchase request sent to the seller.'); queryClient.invalidateQueries({ queryKey: ['marketplace-purchases'] }); }
    catch (error) { toast(apiErrorMessage(error, 'Could not place the purchase request.')); }
  };
  const messageSeller = async (listing) => {
    if (!requireCustomer(`/marketplace/listing/${listing.id}`)) return;
    try {
      const conversation = await startMarketplaceConversation(listing.id);
      queryClient.invalidateQueries({ queryKey: ['marketplace-conversations'] });
      navigate(`/marketplace?tab=inbox&conversation=${conversation.id}`);
    } catch (error) { toast(apiErrorMessage(error, 'Could not open this conversation.')); }
  };
  const reportListing = async (item) => {
    const reason = window.prompt('Why are you reporting this listing?');
    if (!reason?.trim()) return;
    try { await reportMarketplaceListing(item.id, reason.trim()); toast('Report submitted. Thank you.'); }
    catch (error) { toast(apiErrorMessage(error, 'Could not submit report.')); }
  };

  // ---- Effects ---------------------------------------------------------------------------------------------------
  useEffect(() => { setSearchInput(filters.keyword); }, [filters.keyword]);
  useEffect(() => { if (!notice) return undefined; const id = window.setTimeout(() => setNotice(''), 3500); return () => window.clearTimeout(id); }, [notice]);
  useEffect(() => { if (isCustomer && listingId) recordMarketplaceActivity({ type: 'VIEW', listingId: Number(listingId) }).catch(() => {}); }, [isCustomer, listingId]);
  useEffect(() => {
    if (!isCustomer) return undefined;
    marketplaceHeartbeat().catch(() => {});
    const id = window.setInterval(() => marketplaceHeartbeat().catch(() => {}), 60000);
    return () => window.clearInterval(id);
  }, [isCustomer, accountKey]);
  useEffect(() => {
    const node = sentinelRef.current;
    if (!node || tab !== 'home' || listingId || !feedQuery.hasNextPage) return undefined;
    const observer = new IntersectionObserver((entries) => { if (entries.some((e) => e.isIntersecting) && !feedQuery.isFetchingNextPage) feedQuery.fetchNextPage(); }, { rootMargin: '500px' });
    observer.observe(node);
    return () => observer.disconnect();
  }, [tab, listingId, feedQuery.hasNextPage, feedQuery.isFetchingNextPage, feedQuery.fetchNextPage, feedListings.length]);

  // ---- Render ----------------------------------------------------------------------------------------------------
  const cardHandlers = {
    onSave: handleSave, currentUserId: user?.id, onEdit: setEditingListing,
    onStatus: (id, status) => statusMutation.mutate({ id, status }), onDelete: handleDelete,
    onRenew: (id) => renewMutation.mutate(id), onInsights: handleInsights,
  };
  const renderGrid = (items, isSelling = false) => (
    <div className="grid grid-cols-2 gap-4 md:grid-cols-3 xl:grid-cols-4">
      {items.map((listing) => <ListingCard key={listing.id} listing={listing} saved={savedIds.has(listing.id)} isSelling={isSelling} {...cardHandlers} />)}
    </div>
  );
  const placeLabel = filters.location?.name ? `near ${filters.location.name}` : 'across Bangladesh';
  const sidebar = (
    <nav aria-label="Marketplace" className="space-y-1">
      <NavItem active={tab === 'home' && !listingId} icon={Home} label="Home" onClick={() => goTab('home')} />
      <NavItem active={tab === 'saved'} icon={Bookmark} label="Saved" onClick={() => goTab('saved')} />
      <NavItem active={tab === 'inbox'} icon={MessageCircle} label="Inbox" onClick={() => goTab('inbox')} />
      <NavItem icon={User} label="My account" to={isAuthenticated ? '/account' : '/login'} />
      <p className="px-4 pb-1 pt-6 text-xs font-semibold uppercase tracking-wider text-[#6b7280]">Quick links</p>
      <NavItem active={tab === 'selling'} icon={Tag} label="My listings" onClick={() => goTab('selling')} />
      <NavItem active={tab === 'purchases'} icon={Package} label="Buying history" onClick={() => goTab('purchases')} />
      <NavItem icon={Bell} label="Notifications" to={isAuthenticated ? '/notifications' : '/login'} />
    </nav>
  );

  let body;
  if (listingId) {
    body = <ListingDetails listing={detailQuery.data} loading={detailQuery.isLoading} error={detailQuery.isError} onBack={() => navigate('/marketplace')} onSave={handleSave} onMessage={messageSeller} onBuy={buyListing} onReport={reportListing} saved={detailQuery.data ? savedIds.has(detailQuery.data.id) : false} />;
  } else if (tab === 'inbox') {
    body = <MarketplaceInbox conversations={conversationsQuery.data || EMPTY} loading={conversationsQuery.isLoading} error={conversationsQuery.isError} activeId={activeConversation} currentUserId={user?.id} accessToken={accessToken} onSelect={(id) => patchParams({ tab: 'inbox', conversation: id })} onBack={() => patchParams({ conversation: '' })} notify={toast} />;
  } else if (tab === 'purchases') {
    body = <MarketplacePurchases orders={purchasesQuery.data || EMPTY} loading={purchasesQuery.isLoading} busy={orderMutation.isPending} onUpdate={(id, status) => orderMutation.mutate({ id, status })} onNotice={toast} />;
  } else if (tab === 'saved') {
    body = savedQuery.isLoading ? <SkeletonGrid /> : savedQuery.isError ? <EmptyState title="Could not load saved listings" description="Please refresh the page and try again." />
      : savedListings.length === 0 ? <EmptyState title="No saved listings yet" description="Tap the heart on any listing to find it here later." /> : renderGrid(savedListings);
  } else if (tab === 'selling') {
    body = (
      <>
        <MarketplaceSellerOrders orders={sellerOrdersQuery.data || EMPTY} loading={sellerOrdersQuery.isLoading} busy={orderMutation.isPending} onUpdate={(id, status) => orderMutation.mutate({ id, status })} />
        <h2 className="mb-3 text-base font-bold text-[#111827]">Your listings</h2>
        {mineQuery.isLoading ? <SkeletonGrid /> : mineQuery.isError ? <EmptyState title="Could not load your listings" description="Please refresh the page and try again." />
          : myListings.length === 0 ? <EmptyState title="You haven't listed anything yet" description="Sell something you no longer need — it only takes a minute." action={<button type="button" onClick={openSell} className="mt-4 rounded-full bg-[#c2410c] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#9a3412]">+ Sell</button>} /> : renderGrid(myListings, true)}
      </>
    );
  } else {
    body = (
      <>
        <div className="mb-5 flex flex-wrap items-center gap-2" role="group" aria-label="Categories">
          {[{ id: 'all', slug: '', name: 'All' }, ...categories].map((category) => {
            const active = filters.category === category.slug;
            return <button key={category.id} type="button" aria-pressed={active} onClick={() => patchParams({ category: category.slug })} className={`h-11 rounded-full border px-5 text-sm font-medium transition focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#c2410c] ${active ? 'border-[#c2410c] bg-[#c2410c] text-white' : 'border-[#e1e4ec] bg-white text-[#1f2937] hover:border-[#c9ced9]'}`}>{category.name}</button>;
          })}
        </div>
        <div className="mb-5 flex flex-wrap items-center gap-2">
          <PriceFilter minPrice={filters.minPrice} maxPrice={filters.maxPrice} onApply={(min, max) => patchParams({ minPrice: min, maxPrice: max })} />
          <ConditionFilter value={filters.condition} onChange={(value) => patchParams({ condition: value })} />
          <SortFilter value={filters.sort} onChange={(value) => patchParams({ sort: value === 'newest' ? '' : value })} />
          {hasActiveFilters && <button type="button" onClick={clearFilters} className={`${pillClass} border-transparent bg-transparent text-[#6b7280] hover:bg-white`}>Clear filters</button>}
          {typeof total === 'number' && <p className="ml-auto text-sm text-[#6b7280]" aria-live="polite">{total.toLocaleString()} {total === 1 ? 'listing' : 'listings'} {placeLabel}</p>}
        </div>
        {feedQuery.isLoading ? <SkeletonGrid />
          : feedQuery.isError ? <EmptyState title="Could not load listings" description="Please check your connection and try again." action={<button type="button" onClick={() => feedQuery.refetch()} className="mt-4 rounded-full bg-[#c2410c] px-5 py-2.5 text-sm font-semibold text-white">Retry</button>} />
          : feedListings.length === 0 ? <EmptyState title="No listings found" description="Try a different search, widen the distance, or clear your filters." action={hasActiveFilters ? <button type="button" onClick={clearFilters} className="mt-4 rounded-full border border-[#d1d5db] px-5 py-2.5 text-sm font-semibold hover:bg-[#f3f4f6]">Clear filters</button> : null} />
          : renderGrid(feedListings)}
        <div ref={sentinelRef} className="h-6" aria-hidden="true" />
        {feedQuery.isFetchingNextPage && <p className="flex items-center justify-center gap-2 py-4 text-sm text-[#6b7280]"><LoaderCircle size={18} className="animate-spin" aria-hidden="true" /> Loading more…</p>}
        {!feedQuery.hasNextPage && feedListings.length > 0 && <p className="py-6 text-center text-sm text-[#9ca3af]">You’re all caught up.</p>}
      </>
    );
  }

  const heading = listingId ? 'Listing details' : TITLES[tab] || TITLES.home;
  const showHomeChrome = !listingId && tab === 'home';

  return (
    <div className="marketplace-page min-h-[calc(100dvh-4.75rem)] bg-[#f6f7fb] text-[#111827]">
      <div className="mx-auto flex max-w-400 gap-0 lg:gap-8 lg:px-6">
        <aside className="sticky top-19 hidden h-[calc(100dvh-5rem)] w-60 shrink-0 self-start overflow-y-auto py-6 lg:block">{sidebar}</aside>

        <main className="min-w-0 flex-1 px-4 py-5 lg:px-0 lg:py-6">
          <div className="-mx-4 mb-4 flex gap-2 overflow-x-auto px-4 pb-1 lg:hidden" role="tablist" aria-label="Marketplace sections">
            {[['home', 'Home'], ['saved', 'Saved'], ['inbox', 'Inbox'], ['selling', 'My listings'], ['purchases', 'Buying']].map(([key, label]) => (
              <button key={key} type="button" role="tab" aria-selected={tab === key && !listingId} onClick={() => goTab(key)} className={`h-10 shrink-0 rounded-full px-4 text-sm font-semibold ${tab === key && !listingId ? 'bg-[#c2410c] text-white' : 'bg-white text-[#1f2937]'}`}>{label}</button>
            ))}
          </div>

          <div className="mb-5 flex flex-wrap items-center gap-3">
            <h1 className="mr-auto text-[28px] font-bold leading-tight tracking-tight">{heading}</h1>
            {tab !== 'inbox' && <form onSubmit={submitSearch} role="search" className="order-last flex h-12 w-full items-center gap-2 rounded-full border border-[#e1e4ec] bg-white px-4 sm:order-0 sm:w-64">
              <Search size={18} className="text-[#6b7280]" aria-hidden="true" />
              <input id="marketplace-search" name="keyword" type="search" aria-label="Search Marketplace" value={searchInput} onChange={(event) => setSearchInput(event.target.value)} placeholder="Search Marketplace" className="min-w-0 flex-1 bg-transparent text-sm outline-none" />
            </form>}
            {showHomeChrome && <LocationFilter location={filters.location} onChange={setLocation} />}
            <button type="button" onClick={openSell} className="h-12 rounded-full bg-[#c2410c] px-6 text-[15px] font-semibold text-white shadow-sm transition hover:bg-[#9a3412] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#c2410c]">+ Sell</button>
          </div>

          {body}
        </main>
      </div>

      {showForm && <ListingFormModal categories={categories} onClose={() => setShowForm(false)} onSubmit={(payload) => createMutation.mutateAsync(payload)} isPending={createMutation.isPending} />}
      {editingListing && <ListingFormModal categories={categories} listing={editingListing} onClose={() => setEditingListing(null)} onSubmit={(payload) => editMutation.mutateAsync({ id: editingListing.id, payload })} isPending={editMutation.isPending} />}
      {notice && <div role="status" className="fixed bottom-6 left-1/2 z-130 max-w-[90vw] -translate-x-1/2 rounded-xl bg-[#111827] px-4 py-3 text-sm font-medium text-white shadow-xl">{notice}</div>}
    </div>
  );
}
