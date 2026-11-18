export const categories = ['All fruits', 'Tropical', 'Berries', 'Citrus', 'Orchard', 'Exotic'];
export const pictures = [
  'mango',
  'strawberries',
  'oranges',
  'kiwi',
  'bananas',
  'apples',
  'dragon',
  'pineapple',
  'blueberries',
  'pomegranate',
];
export const money = (n) => `৳${Number(n || 0).toLocaleString('en-BD')}`;
export const date = (s) =>
  new Date(s).toLocaleString('en-GB', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    timeZone: 'Asia/Dhaka',
  });
export function read(key, fallback, session = false) {
  try {
    return (
      JSON.parse((session ? sessionStorage : localStorage).getItem(`fruitpop:${key}`)) ?? fallback
    );
  } catch {
    return fallback;
  }
}
export function save(key, value, session = false) {
  try {
    (session ? sessionStorage : localStorage).setItem(`fruitpop:${key}`, JSON.stringify(value));
  } catch {
    /* Private browsing may disable storage. */
  }
}
export async function api(path, body, token, signal) {
  let res;
  try {
    res = await fetch('/api' + path, {
      method: body === undefined ? 'GET' : 'POST',
      headers: {
        ...(body === undefined ? {} : { 'Content-Type': 'application/json' }),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: body === undefined ? undefined : JSON.stringify(body),
      signal,
      cache: 'no-store',
    });
  } catch (e) {
    if (e.name === 'AbortError') throw e;
    throw new Error('Could not reach the store. Check your connection and try again.');
  }
  const json = await res.json().catch(() => ({}));
  if (!res.ok) {
    const e = new Error(
      json.message || 'The store could not complete that request. Please try again.',
    );
    e.status = res.status;
    throw e;
  }
  return json;
}
export const photo = (p) => `/images/${p}.webp`;
export const uid = () =>
  globalThis.crypto?.randomUUID?.() ||
  Array.from(crypto.getRandomValues(new Uint8Array(20)), (b) =>
    b.toString(16).padStart(2, '0'),
  ).join('');
export const massUnits = { kg: 1000, g: 1, '500 g': 500, '250 g': 250, মণ: 40000 };
export const units = ['kg', 'piece', 'set', 'dozen', 'g', 'মণ', '250 g', '500 g'];
export const delivery = (cfg, net, grams) =>
  !net || net >= cfg.freeShipping
    ? 0
    : Number(cfg.deliveryFee) +
      Math.ceil(Math.max(0, grams - cfg.baseGrams) / cfg.stepGrams) * cfg.stepFee;
export const todayBD = () =>
  new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Dhaka',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(new Date());
