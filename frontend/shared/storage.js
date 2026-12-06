// Move only the requested key, in its original storage scope. This preserves guest carts,
// receipt capabilities and conversations without copying session data into persistent storage.
const currentKey = (key) => `zcommerce:${key}`;
const previousKey = (key) => `fruitpop:${key}`;

export function read(key, fallback, session = false) {
  try {
    const storage = session ? sessionStorage : localStorage;
    const raw = storage.getItem(currentKey(key));
    if (raw !== null) return JSON.parse(raw) ?? fallback;
    const old = storage.getItem(previousKey(key));
    if (old === null) return fallback;
    const value = JSON.parse(old);
    try {
      storage.setItem(currentKey(key), old);
      storage.removeItem(previousKey(key));
    } catch {
      // A full or read-only store must not cost the customer their saved receipt.
    }
    return value ?? fallback;
  } catch {
    return fallback;
  }
}

export function save(key, value, session = false) {
  try {
    const storage = session ? sessionStorage : localStorage;
    storage.setItem(currentKey(key), JSON.stringify(value));
    storage.removeItem(previousKey(key));
  } catch {
    /* Private browsing may disable storage. */
  }
}
