const store = new Map();

export function cached(key, ttlMs, load) {
  const hit = store.get(key);
  if (hit && hit.expires > Date.now()) return hit.promise;
  const promise = load().catch((e) => {
    store.delete(key);
    throw e;
  });
  store.set(key, { promise, expires: Date.now() + ttlMs });
  return promise;
}

const BUST_KEY = 'cineticket:data-changed';

export function clearCache() {
  store.clear();
  try { localStorage.setItem(BUST_KEY, String(Date.now())); } catch { store.clear(); }
}

export function onDataChanged(listener) {
  const handler = (e) => {
    if (e.key !== BUST_KEY) return;
    store.clear();
    listener();
  };
  window.addEventListener('storage', handler);
  return () => window.removeEventListener('storage', handler);
}
