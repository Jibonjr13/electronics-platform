export const formatPrice = (value) => {
  const amount = Number(value);
  if (!Number.isFinite(amount)) return '৳ —';
  return `৳ ${amount.toLocaleString('en-BD', { maximumFractionDigits: 0 })}`;
};

export const timeAgo = (value) => {
  if (!value) return '';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '';
  const seconds = Math.max(0, Math.floor((Date.now() - date.getTime()) / 1000));
  if (seconds < 60) return 'Just now';
  const minutes = Math.floor(seconds / 60);
  if (minutes < 60) return `${minutes} ${minutes === 1 ? 'minute' : 'minutes'} ago`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours} ${hours === 1 ? 'hour' : 'hours'} ago`;
  const days = Math.floor(hours / 24);
  if (days === 1) return 'Yesterday';
  if (days < 7) return `${days} days ago`;
  if (days < 30) { const weeks = Math.floor(days / 7); return `${weeks} ${weeks === 1 ? 'week' : 'weeks'} ago`; }
  return date.toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });
};

export const apiErrorMessage = (error, fallback) =>
  error?.response?.data?.detail || error?.response?.data?.message || fallback;

// Major Bangladeshi cities used by the location picker (centre-point coordinates).
export const CITY_PRESETS = [
  { name: 'Dhaka', latitude: 23.8103, longitude: 90.4125 },
  { name: 'Chattogram', latitude: 22.3569, longitude: 91.7832 },
  { name: 'Sylhet', latitude: 24.8949, longitude: 91.8687 },
  { name: 'Rajshahi', latitude: 24.3745, longitude: 88.6042 },
  { name: 'Khulna', latitude: 22.8456, longitude: 89.5403 },
  { name: 'Barishal', latitude: 22.701, longitude: 90.3535 },
  { name: 'Rangpur', latitude: 25.7439, longitude: 89.2752 },
  { name: 'Mymensingh', latitude: 24.7471, longitude: 90.4203 },
  { name: 'Cumilla', latitude: 23.4607, longitude: 91.1809 },
  { name: 'Gazipur', latitude: 23.9999, longitude: 90.4203 },
];

export const RADIUS_OPTIONS = [5, 10, 25, 50, 100];
export const DEFAULT_LOCATION = { name: 'Dhaka', latitude: '23.8103', longitude: '90.4125', radiusKm: '10' };

export const SORT_OPTIONS = [
  { value: 'newest', label: 'Newest' },
  { value: 'price_asc', label: 'Price: low to high' },
  { value: 'price_desc', label: 'Price: high to low' },
  { value: 'recommended', label: 'Recommended' },
];

export const CONDITION_OPTIONS = [
  { value: '', label: 'Any' },
  { value: 'NEW', label: 'New' },
  { value: 'USED', label: 'Used' },
];

export const ORDER_STATUS_STYLES = {
  REQUESTED: 'bg-amber-50 text-amber-700',
  ACCEPTED: 'bg-sky-50 text-sky-700',
  COMPLETED: 'bg-green-50 text-green-700',
  REJECTED: 'bg-red-50 text-red-600',
  CANCELLED: 'bg-slate-100 text-slate-600',
};

export const shortTime = (value) => {
  if (!value) return '';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '';
  const minutes = Math.floor(Math.max(0, Date.now() - date.getTime()) / 60000);
  if (minutes < 1) return 'now';
  if (minutes < 60) return `${minutes}m`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours}h`;
  const days = Math.floor(hours / 24);
  if (days < 7) return `${days}d`;
  return date.toLocaleDateString('en-GB', { day: 'numeric', month: 'short' });
};

export const profilePath = (username) => (username ? `/users/${encodeURIComponent(username)}` : null);
