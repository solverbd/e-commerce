export const categoriesOf = (products) =>
  [...new Set(products.map((p) => p.category))].sort((a, b) => a.localeCompare(b));
export const pictures = [
  'product',
  ...__MARKET_IMAGES__.filter((k) => !['hero', 'mango-editorial', 'product'].includes(k)),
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
export { api } from './api/client.js';
export const photo = (p) =>
  __MARKET_IMAGES__.includes(p) ? `/images/${p}.webp` : '/images/product.svg';
export const uid = () =>
  globalThis.crypto?.randomUUID?.() ||
  Array.from(crypto.getRandomValues(new Uint8Array(20)), (b) =>
    b.toString(16).padStart(2, '0'),
  ).join('');
export const massUnits = { kg: 1000, g: 1, '500 g': 500, '250 g': 250, মণ: 40000 };
export const units = [
  'kg',
  'piece',
  'set',
  'dozen',
  'g',
  'মণ',
  '250 g',
  '500 g',
  'box',
  'pack',
  'pair',
  'roll',
  'bottle',
];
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
