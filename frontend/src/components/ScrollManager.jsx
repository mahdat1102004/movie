import { useEffect } from 'react';
import { useLocation } from 'react-router-dom';

export default function ScrollManager() {
  const { pathname, search, hash } = useLocation();

  useEffect(() => {
    if (!hash) window.scrollTo({ top: 0 });
  }, [pathname, hash]);

  useEffect(() => {
    if (!hash) return;
    let tries = 0;
    const timer = setInterval(() => {
      const el = document.getElementById(hash.slice(1));
      tries += 1;
      if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' });
      if (el || tries > 30) clearInterval(timer);
    }, 100);
    return () => clearInterval(timer);
  }, [pathname, search, hash]);

  return null;
}
