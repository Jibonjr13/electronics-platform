import { useEffect, useState } from 'react';
import { ImageOff } from 'lucide-react';
import { fetchMarketplaceChatImage } from '../../../api/marketplaceApi';

const PRIVATE_PREFIX = '/api/marketplace/chat-images/';
const cache = new Map();

/**
 * Renders chat images. Private chat images need the Authorization header, which a plain <img src> cannot send,
 * so they are downloaded with the API client and shown from a local object URL.
 * Older public URLs (/uploads/...) keep working as normal images.
 */
export default function ProtectedImage({ src, alt = '', className = '', onLoaded }) {
  const isPrivate = typeof src === 'string' && src.startsWith(PRIVATE_PREFIX);
  const [state, setState] = useState(() => (isPrivate && cache.has(src) ? { url: cache.get(src) } : { url: null }));

  useEffect(() => {
    if (!isPrivate) return undefined;
    if (cache.has(src)) { setState({ url: cache.get(src) }); return undefined; }
    let cancelled = false;
    setState({ url: null });
    fetchMarketplaceChatImage(src)
      .then((blob) => {
        const objectUrl = URL.createObjectURL(blob);
        cache.set(src, objectUrl);
        if (!cancelled) setState({ url: objectUrl });
      })
      .catch(() => { if (!cancelled) setState({ url: null, error: true }); });
    return () => { cancelled = true; };
  }, [src, isPrivate]);

  if (!isPrivate) return <img src={src} alt={alt} width={640} height={480} loading="lazy" decoding="async" className={className} onLoad={onLoaded} />;
  if (state.error) return <span className="flex h-32 w-40 items-center justify-center gap-1 rounded-2xl bg-[#f3f4f6] text-xs text-[#9ca3af]"><ImageOff size={16} aria-hidden="true" /> Image unavailable</span>;
  if (!state.url) return <span className="block h-40 w-40 animate-pulse rounded-2xl bg-[#eceff4]" aria-label="Loading image" />;
  return <img src={state.url} alt={alt} className={className} onLoad={onLoaded} />;
}
