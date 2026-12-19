import { useEffect, useState } from 'react';
import { adminApi } from '../api/admin';

const EVENT = 'admin:incidents-changed';

export function notifyIncidentsChanged() {
  window.dispatchEvent(new Event(EVENT));
}

export function useOpenIncidents() {
  const [count, setCount] = useState(0);
  useEffect(() => {
    let alive = true;
    const load = () => adminApi.incidentOpenCount().then((r) => alive && setCount(r.count)).catch(() => null);
    load();
    const timer = setInterval(() => document.visibilityState === 'visible' && load(), 30000);
    window.addEventListener(EVENT, load);
    document.addEventListener('visibilitychange', load);
    return () => {
      alive = false;
      clearInterval(timer);
      window.removeEventListener(EVENT, load);
      document.removeEventListener('visibilitychange', load);
    };
  }, []);
  return count;
}
