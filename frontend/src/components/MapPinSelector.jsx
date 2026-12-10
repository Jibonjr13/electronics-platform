import { useEffect, useMemo, useRef, useState } from 'react';
import { MapPin, Minus, Plus } from 'lucide-react';

const TILE_SIZE = 256;
const MAP_HEIGHT = 190;
const DEFAULT_CENTER = { lat: 23.8103, lng: 90.4125 };
const clamp = (value, min, max) => Math.min(max, Math.max(min, value));

function project(lat, lng, zoom) {
  const scale = TILE_SIZE * (2 ** zoom);
  const safeLat = clamp(lat, -85.05112878, 85.05112878);
  const sin = Math.sin((safeLat * Math.PI) / 180);
  return {
    x: ((lng + 180) / 360) * scale,
    y: (0.5 - Math.log((1 + sin) / (1 - sin)) / (4 * Math.PI)) * scale,
  };
}

function unproject(x, y, zoom) {
  const scale = TILE_SIZE * (2 ** zoom);
  const lng = (x / scale) * 360 - 180;
  const n = Math.PI - (2 * Math.PI * y) / scale;
  const lat = (180 / Math.PI) * Math.atan(Math.sinh(n));
  return { lat: clamp(lat, -85.05112878, 85.05112878), lng: clamp(lng, -180, 180) };
}

/** Lightweight OpenStreetMap picker. Clicking the map selects its geographic point. */
export default function MapPinSelector({ latitude, longitude, onSelect }) {
  const hasCoordinates = latitude !== '' && longitude !== '' && Number.isFinite(Number(latitude)) && Number.isFinite(Number(longitude));
  const [center, setCenter] = useState(() => hasCoordinates
    ? { lat: Number(latitude), lng: Number(longitude) }
    : DEFAULT_CENTER);
  const [zoom, setZoom] = useState(12);
  const mapElementRef = useRef(null);
  const [mapWidth, setMapWidth] = useState(640);

  useEffect(() => {
    const element = mapElementRef.current;
    if (!element) return undefined;
    const updateWidth = () => setMapWidth(Math.max(280, Math.round(element.clientWidth)));
    updateWidth();
    const observer = new ResizeObserver(updateWidth);
    observer.observe(element);
    return () => observer.disconnect();
  }, []);

  useEffect(() => {
    if (hasCoordinates) setCenter({ lat: Number(latitude), lng: Number(longitude) });
  }, [latitude, longitude, hasCoordinates]);

  const map = useMemo(() => {
    const centerPixel = project(center.lat, center.lng, zoom);
    const left = centerPixel.x - mapWidth / 2;
    const top = centerPixel.y - MAP_HEIGHT / 2;
    const firstX = Math.floor(left / TILE_SIZE);
    const firstY = Math.floor(top / TILE_SIZE);
    const tiles = [];
    for (let row = 0; row < Math.ceil(MAP_HEIGHT / TILE_SIZE) + 2; row += 1) {
      for (let col = 0; col < Math.ceil(mapWidth / TILE_SIZE) + 2; col += 1) {
        const rawX = firstX + col;
        const tileY = firstY + row;
        const maxTile = 2 ** zoom;
        if (tileY < 0 || tileY >= maxTile) continue;
        const tileX = ((rawX % maxTile) + maxTile) % maxTile;
        tiles.push({
          key: `${zoom}-${rawX}-${tileY}`,
          src: `https://tile.openstreetmap.org/${zoom}/${tileX}/${tileY}.png`,
          left: rawX * TILE_SIZE - left,
          top: tileY * TILE_SIZE - top,
        });
      }
    }
    return { tiles, centerPixel, left, top };
  }, [center, zoom, mapWidth]);

  const selectPoint = (event) => {
    const bounds = event.currentTarget.getBoundingClientRect();
    const x = map.centerPixel.x + (event.clientX - bounds.left - bounds.width / 2);
    const y = map.centerPixel.y + (event.clientY - bounds.top - bounds.height / 2);
    const point = unproject(x, y, zoom);
    setCenter(point);
    onSelect?.(point.lat, point.lng);
  };

  return (
    <div className="mt-3 overflow-hidden rounded-xl border border-[#ccd0d5] bg-[#e8edf0]">
      <div ref={mapElementRef} className="relative h-47.5 w-full cursor-crosshair overflow-hidden" onClick={selectPoint} role="button" tabIndex={0} aria-label="Select a location by clicking on the map" onKeyDown={(event) => {
        if (event.key === 'Enter' || event.key === ' ') {
          event.preventDefault();
          const point = unproject(map.centerPixel.x, map.centerPixel.y, zoom);
          onSelect?.(point.lat, point.lng);
        }
      }}>
        {map.tiles.map((tile) => (
          <img key={tile.key} src={tile.src} alt="" width={256} height={256} draggable="false" loading="lazy" className="pointer-events-none absolute h-64 w-64 max-w-none select-none" style={{ left: tile.left, top: tile.top }} />
        ))}
        <div className="pointer-events-none absolute left-1/2 top-1/2 -translate-x-1/2 -translate-y-full text-[#e11d48] drop-shadow-md">
          <MapPin size={34} fill="#e11d48" stroke="white" strokeWidth={1.8} />
        </div>
        <div className="absolute right-2 top-2 z-10 flex flex-col overflow-hidden rounded-lg border border-black/10 bg-white shadow">
          <button type="button" aria-label="Zoom in" onClick={(event) => { event.stopPropagation(); setZoom((value) => Math.min(18, value + 1)); }} className="p-2 text-[#343a40] hover:bg-[#f0f2f5]"><Plus size={16} /></button>
          <div className="h-px bg-[#e4e6eb]" />
          <button type="button" aria-label="Zoom out" onClick={(event) => { event.stopPropagation(); setZoom((value) => Math.max(3, value - 1)); }} className="p-2 text-[#343a40] hover:bg-[#f0f2f5]"><Minus size={16} /></button>
        </div>
        <span className="absolute bottom-2 left-2 rounded bg-white/90 px-2 py-1 text-[10px] text-[#343a40]">Click map to place pin</span>
      </div>
      <div className="flex items-center justify-between gap-2 bg-white px-3 py-2 text-[10px] text-[#65676b]">
        <span>{hasCoordinates ? `${Number(latitude).toFixed(5)}, ${Number(longitude).toFixed(5)}` : 'Default map center: Dhaka'}</span>
        <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noreferrer" className="shrink-0 hover:underline">© OpenStreetMap</a>
      </div>
    </div>
  );
}
