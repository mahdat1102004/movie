import { useEffect, useState } from 'react';
import { onDataChanged } from '../api/cache';

export function useLiveRefresh() {
  const [tick, setTick] = useState(0);
  useEffect(() => {
    const bump = () => setTick((t) => t + 1);
    const onVisible = () => document.visibilityState === 'visible' && bump();
    const stop = onDataChanged(bump);
    document.addEventListener('visibilitychange', onVisible);
    const timer = setInterval(() => document.visibilityState === 'visible' && bump(), 60000);
    return () => {
      stop();
      document.removeEventListener('visibilitychange', onVisible);
      clearInterval(timer);
    };
  }, []);
  return tick;
}
