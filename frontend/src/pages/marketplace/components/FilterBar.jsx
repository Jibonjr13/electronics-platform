import { useEffect, useRef, useState } from 'react';
import { ChevronDown, LocateFixed, MapPin } from 'lucide-react';
import MapPinSelector from '../../../components/MapPinSelector';
import { CITY_PRESETS, CONDITION_OPTIONS, RADIUS_OPTIONS, SORT_OPTIONS } from '../marketplaceUtils';

export const pillClass = 'inline-flex h-11 items-center gap-1.5 rounded-full border border-[#e1e4ec] bg-white px-4 text-sm font-medium text-[#1f2937] transition hover:border-[#c9ced9] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#c2410c]';

function Popover({ label, icon, buttonClassName = pillClass, align = 'left', children }) {
  const [open, setOpen] = useState(false);
  const ref = useRef(null);
  useEffect(() => {
    if (!open) return undefined;
    const onPointer = (event) => { if (ref.current && !ref.current.contains(event.target)) setOpen(false); };
    const onKey = (event) => { if (event.key === 'Escape') setOpen(false); };
    document.addEventListener('mousedown', onPointer);
    document.addEventListener('keydown', onKey);
    return () => { document.removeEventListener('mousedown', onPointer); document.removeEventListener('keydown', onKey); };
  }, [open]);
  return (
    <div ref={ref} className="relative">
      <button type="button" aria-haspopup="dialog" aria-expanded={open} onClick={() => setOpen((value) => !value)} className={buttonClassName}>
        {icon}{label}<ChevronDown size={14} className="text-[#6b7280]" aria-hidden="true" />
      </button>
      {open && (
        <div role="dialog" className={`absolute z-40 mt-2 w-[min(22rem,calc(100vw-2rem))] rounded-2xl border border-[#e1e4ec] bg-white p-4 shadow-xl ${align === 'right' ? 'right-0' : 'left-0'}`}>
          {children(() => setOpen(false))}
        </div>
      )}
    </div>
  );
}

function OptionList({ options, value, onPick }) {
  return (
    <ul role="listbox" className="-m-1">
      {options.map((option) => (
        <li key={option.value} role="option" aria-selected={option.value === value}>
          <button type="button" onClick={() => onPick(option.value)} className={`flex w-full items-center rounded-lg px-3 py-2.5 text-left text-sm ${option.value === value ? 'bg-[#fff1e6] font-semibold text-[#c2410c]' : 'hover:bg-[#f3f4f6]'}`}>{option.label}</button>
        </li>
      ))}
    </ul>
  );
}

export function LocationFilter({ location, onChange }) {
  const [custom, setCustom] = useState(false);
  const [geoError, setGeoError] = useState('');
  const label = location ? `${location.name} · within ${location.radiusKm} km` : 'Anywhere in Bangladesh';

  const useMyLocation = (close) => {
    if (!navigator.geolocation) { setGeoError('Location is not supported by this browser.'); return; }
    navigator.geolocation.getCurrentPosition(
      (pos) => { onChange({ name: 'Near me', latitude: pos.coords.latitude.toFixed(6), longitude: pos.coords.longitude.toFixed(6), radiusKm: location?.radiusKm || '10' }); close(); },
      () => setGeoError('Could not get your location. Please allow location access or pick a city.'),
      { timeout: 10000 },
    );
  };

  return (
    <Popover label={label} icon={<MapPin size={18} className="text-[#c2410c]" aria-hidden="true" />} align="right" buttonClassName={`${pillClass} h-12 px-5 text-[15px]`}>
      {(close) => (
        <div className="space-y-4">
          <div>
            <p className="mb-2 text-xs font-semibold uppercase tracking-wide text-[#6b7280]">City</p>
            <div className="flex flex-wrap gap-1.5">
              {CITY_PRESETS.map((city) => (
                <button key={city.name} type="button" onClick={() => { onChange({ name: city.name, latitude: String(city.latitude), longitude: String(city.longitude), radiusKm: location?.radiusKm || '10' }); close(); }} className={`rounded-full border px-3 py-1.5 text-xs font-semibold ${location?.name === city.name ? 'border-[#c2410c] bg-[#fff1e6] text-[#c2410c]' : 'border-[#e1e4ec] hover:bg-[#f3f4f6]'}`}>{city.name}</button>
              ))}
            </div>
          </div>
          <div>
            <label htmlFor="marketplace-radius" className="mb-2 block text-xs font-semibold uppercase tracking-wide text-[#6b7280]">Distance</label>
            <select id="marketplace-radius" name="radiusKm" value={location?.radiusKm || '10'} disabled={!location} onChange={(event) => onChange({ ...location, radiusKm: event.target.value })} className="h-10 w-full rounded-lg border border-[#d1d5db] bg-white px-3 text-sm disabled:opacity-50">
              {RADIUS_OPTIONS.map((km) => <option key={km} value={km}>Within {km} km</option>)}
            </select>
          </div>
          <button type="button" onClick={() => useMyLocation(close)} className="flex w-full items-center justify-center gap-2 rounded-lg border border-[#d1d5db] px-3 py-2.5 text-sm font-semibold hover:bg-[#f3f4f6]"><LocateFixed size={16} aria-hidden="true" /> Use my current location</button>
          {geoError && <p role="alert" className="text-xs text-red-600">{geoError}</p>}
          <button type="button" onClick={() => setCustom((value) => !value)} className="text-xs font-semibold text-[#c2410c] hover:underline">{custom ? 'Hide map' : 'Pick a spot on the map'}</button>
          {custom && <MapPinSelector latitude={location?.latitude || ''} longitude={location?.longitude || ''} onSelect={(lat, lng) => onChange({ name: 'Selected area', latitude: lat.toFixed(6), longitude: lng.toFixed(6), radiusKm: location?.radiusKm || '10' })} />}
          <button type="button" onClick={() => { onChange(null); close(); }} className="w-full rounded-lg bg-[#f3f4f6] px-3 py-2.5 text-sm font-semibold hover:bg-[#e5e7eb]">Show listings from anywhere</button>
        </div>
      )}
    </Popover>
  );
}

export function PriceFilter({ minPrice, maxPrice, onApply }) {
  const [min, setMin] = useState(minPrice);
  const [max, setMax] = useState(maxPrice);
  const [error, setError] = useState('');
  useEffect(() => { setMin(minPrice); setMax(maxPrice); }, [minPrice, maxPrice]);
  const label = `Price: ৳${minPrice || 0} – ${maxPrice ? `৳${maxPrice}` : 'Any'}`;
  const apply = (close) => {
    if (min && max && Number(min) > Number(max)) { setError('Minimum cannot be higher than maximum.'); return; }
    setError(''); onApply(min, max); close();
  };
  return (
    <Popover label={label}>
      {(close) => (
        <div>
          <div className="grid grid-cols-2 gap-3">
            <label htmlFor="marketplace-min-price" className="text-xs font-semibold text-[#6b7280]">Min (৳)<input id="marketplace-min-price" name="minPrice" type="number" inputMode="numeric" min="0" value={min} onChange={(event) => setMin(event.target.value)} placeholder="0" className="mt-1 h-10 w-full rounded-lg border border-[#d1d5db] px-3 text-sm text-[#111827]" /></label>
            <label htmlFor="marketplace-max-price" className="text-xs font-semibold text-[#6b7280]">Max (৳)<input id="marketplace-max-price" name="maxPrice" type="number" inputMode="numeric" min="0" value={max} onChange={(event) => setMax(event.target.value)} placeholder="Any" className="mt-1 h-10 w-full rounded-lg border border-[#d1d5db] px-3 text-sm text-[#111827]" /></label>
          </div>
          {error && <p role="alert" className="mt-2 text-xs text-red-600">{error}</p>}
          <div className="mt-3 flex gap-2">
            <button type="button" onClick={() => { setMin(''); setMax(''); onApply('', ''); close(); }} className="flex-1 rounded-lg border border-[#d1d5db] px-3 py-2 text-sm font-semibold hover:bg-[#f3f4f6]">Reset</button>
            <button type="button" onClick={() => apply(close)} className="flex-1 rounded-lg bg-[#c2410c] px-3 py-2 text-sm font-semibold text-white hover:bg-[#9a3412]">Apply</button>
          </div>
        </div>
      )}
    </Popover>
  );
}

export function ConditionFilter({ value, onChange }) {
  const current = CONDITION_OPTIONS.find((option) => option.value === value);
  return (
    <Popover label={value ? `Condition: ${current.label}` : 'Condition'}>
      {(close) => <OptionList options={CONDITION_OPTIONS} value={value} onPick={(next) => { onChange(next); close(); }} />}
    </Popover>
  );
}

export function SortFilter({ value, onChange }) {
  const current = SORT_OPTIONS.find((option) => option.value === value) || SORT_OPTIONS[0];
  return (
    <Popover label={`Sort: ${current.label}`}>
      {(close) => <OptionList options={SORT_OPTIONS} value={current.value} onPick={(next) => { onChange(next); close(); }} />}
    </Popover>
  );
}
