import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link, useParams } from 'react-router-dom';
import { CalendarDays, ArrowLeft, UserRound, FileText, Info } from 'lucide-react';
import { getPublicUserProfileByUsername } from '../../api/publicProfileApi';
import { getMarketplaceSellerProfile } from '../../api/marketplaceApi';

function PublicUserProfilePage() {
  const { username } = useParams();
  const [activeTab, setActiveTab] = useState('posts');
  const profileQuery = useQuery({
    queryKey: ['public-user-profile-by-username', String(username).toLowerCase()],
    queryFn: async () => (await getPublicUserProfileByUsername(username)).data,
    enabled: Boolean(username),
    retry: false,
    staleTime: 5 * 60 * 1000,
  });
  const profile = profileQuery.data;
  const marketplaceQuery = useQuery({ queryKey: ['marketplace-public-seller', username], queryFn: () => getMarketplaceSellerProfile(username), enabled: Boolean(username), retry: false, staleTime: 60000 });
  const seller = marketplaceQuery.data;
  const joined = profile?.joinedAt
    ? new Date(profile.joinedAt).toLocaleDateString('en-BD', { month: 'long', year: 'numeric' })
    : null;

  if (profileQuery.isLoading) {
    return <main className="min-h-screen bg-[#f0f2f5] px-4 py-8"><div className="mx-auto max-w-5xl animate-pulse overflow-hidden rounded-xl bg-white"><div className="h-64 bg-slate-200"/><div className="h-36"/></div></main>;
  }
  if (profileQuery.isError || !profile) {
    return <main className="flex min-h-[75vh] items-center justify-center bg-[#f0f2f5] px-4"><div className="w-full max-w-md rounded-2xl bg-white p-8 text-center shadow-sm"><UserRound className="mx-auto text-slate-400" size={44}/><h1 className="mt-4 text-xl font-bold text-slate-900">Profile unavailable</h1><p className="mt-2 text-sm text-slate-500">This profile may not exist or may no longer be public.</p><Link to="/" className="mt-5 inline-flex items-center gap-2 font-semibold text-blue-600"><ArrowLeft size={16}/>Back to home</Link></div></main>;
  }

  return (
    <main className="min-h-screen bg-[#f0f2f5] pb-10">
      <div className="mx-auto max-w-5xl">
        <section className="overflow-hidden bg-white shadow-sm sm:rounded-b-xl">
          <div className="relative h-48 bbg-linear-to-r from-slate-300 via-slate-200 to-orange-200 sm:h-80">
            <div className="absolute inset-0 bg-linear-to-t from-black/10 to-transparent"/>
          </div>
          <div className="px-4 sm:px-8">
            <div className="flex flex-col items-center gap-4 border-b border-slate-200 pb-5 text-center sm:flex-row sm:items-end sm:text-left">
              <div className="-mt-16 flex size-32 shrink-0 items-center justify-center overflow-hidden rounded-full border-[5px] border-white bg-slate-100 text-4xl font-bold text-slate-600 shadow sm:-mt-20 sm:size-40">
                {profile.avatarUrl ? <img src={profile.avatarUrl} alt={`${profile.name}'s profile`} className="h-full w-full object-cover"/> : profile.name?.trim()?.charAt(0)?.toUpperCase() || 'U'}
              </div>
              <div className="min-w-0 flex-1 pb-1">
                <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">{profile.name}</h1>
                <p className="mt-1 text-sm text-slate-500">@{profile.username}</p>
              </div>
              <div className="pb-1">
                <Link to="/" className="inline-flex items-center gap-2 rounded-lg bg-slate-100 px-4 py-2 text-sm font-semibold text-slate-700 transition hover:bg-slate-200"><ArrowLeft size={16}/>Home</Link>
              </div>
            </div>
            <div className="flex gap-1 pt-1">
              <button type="button" onClick={() => setActiveTab('posts')} className={`inline-flex items-center gap-2 border-b-4 px-5 py-4 text-sm font-semibold ${activeTab === 'posts' ? 'border-blue-600 text-blue-600' : 'border-transparent text-slate-500 hover:bg-slate-50'}`}><FileText size={17}/>Posts</button>
              <button type="button" onClick={() => setActiveTab('about')} className={`inline-flex items-center gap-2 border-b-4 px-5 py-4 text-sm font-semibold ${activeTab === 'about' ? 'border-blue-600 text-blue-600' : 'border-transparent text-slate-500 hover:bg-slate-50'}`}><Info size={17}/>About</button>
            </div>
          </div>
        </section>

        <div className="mx-auto mt-5 grid max-w-5xl gap-5 px-3 sm:grid-cols-[minmax(260px,0.8fr)_minmax(0,1.4fr)] sm:px-0">
          <aside className="h-fit rounded-xl bg-white p-5 shadow-sm">
            <h2 className="text-xl font-bold text-slate-900">Intro</h2>
            <div className="mt-4 space-y-4 text-sm text-slate-600">
              <div className="flex items-center gap-3"><UserRound size={19} className="text-slate-400"/><span><strong className="text-slate-800">{profile.name}</strong></span></div>
              <div className="flex items-center gap-3"><span className="font-semibold text-slate-400">@</span><span>{profile.username}</span></div>
              {joined && <div className="flex items-center gap-3"><CalendarDays size={19} className="text-slate-400"/><span>Joined {joined}</span></div>}
            </div>
          </aside>
          <section className="min-h-52 rounded-xl bg-white p-5 shadow-sm">
            {activeTab === 'posts' ? <><h2 className="text-xl font-bold text-slate-900">Posts</h2><div className="flex min-h-36 flex-col items-center justify-center text-center"><div className="flex size-12 items-center justify-center rounded-full bg-slate-100 text-slate-400"><FileText size={23}/></div><p className="mt-3 font-semibold text-slate-700">No public posts yet</p><p className="mt-1 text-sm text-slate-500">Public posts from this profile will appear here.</p></div></> : <><h2 className="text-xl font-bold text-slate-900">About</h2><div className="mt-4 border-t border-slate-100 pt-4"><p className="text-xs font-semibold uppercase tracking-wide text-slate-400">Username</p><p className="mt-1 text-sm text-slate-800">@{profile.username}</p>{joined && <><p className="mt-4 text-xs font-semibold uppercase tracking-wide text-slate-400">Joined</p><p className="mt-1 text-sm text-slate-800">{joined}</p></>}</div></>}
          </section>
        </div>
        {seller && <section className="mx-3 mt-5 rounded-xl bg-white p-5 shadow-sm sm:mx-0"><h2 className="text-xl font-bold text-slate-900">Marketplace seller profile</h2>{seller.general_location && <p className="mt-1 text-sm text-slate-500">{seller.general_location}</p>}<div className="mt-3 grid grid-cols-2 gap-3 sm:grid-cols-4">{[["Member since",seller.member_since?new Date(seller.member_since).toLocaleDateString():"—"],["Rating",seller.seller_rating?`${Number(seller.seller_rating).toFixed(1)} / 5`:"No reviews"],["Reviews",seller.review_count||0],["Completed sales",seller.completed_sales||0],["Active listings",seller.active_listings||0]].map(([label,value])=><div key={label} className="rounded-lg bg-slate-50 p-3"><p className="text-xs text-slate-500">{label}</p><p className="mt-1 font-bold text-slate-900">{value}</p></div>)}</div>{seller.listings?.length>0&&<><h3 className="mt-5 font-bold">Active listings</h3><div className="mt-3 grid grid-cols-2 gap-3 sm:grid-cols-4">{seller.listings.map(item=><Link key={item.id} to={`/marketplace/listing/${item.id}`} className="overflow-hidden rounded-lg border"><div className="aspect-square bg-slate-100">{item.image_url&&<img src={item.image_url} alt={item.title} className="h-full w-full object-cover"/>}</div><div className="p-2"><p className="line-clamp-2 text-xs font-semibold">{item.title}</p><p className="mt-1 text-xs font-bold">৳{Number(item.price).toLocaleString('en-BD')}</p></div></Link>)}</div></>}{seller.reviews?.length>0&&<><h3 className="mt-5 font-bold">Seller reviews</h3><div className="mt-2 space-y-2">{seller.reviews.map((review,index)=><div key={`${review.reviewer_name}-${index}`} className="rounded-lg bg-slate-50 p-3"><p className="text-sm font-semibold">{review.reviewer_name} · {'★'.repeat(Number(review.rating))}</p>{review.comment&&<p className="mt-1 text-sm text-slate-600">{review.comment}</p>}</div>)}</div></>}</section>}
      </div>
    </main>
  );
}
export default PublicUserProfilePage;
