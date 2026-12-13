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

export function clearCache() {
  store.clear();
}
