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
