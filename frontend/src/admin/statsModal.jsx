import { Suspense, lazy, useCallback } from 'react';
import { useSearchParams } from 'react-router-dom';

const BreakdownModal = lazy(() => import('./BreakdownModal'));

export function useStatsModal() {
  const [params, setParams] = useSearchParams();
  const movieId = params.get('movie');
  const cinemaName = params.get('cinema');

  const open = useCallback((kind, value) => {
    setParams((p) => {
      const next = new URLSearchParams(p);
      next.delete('movie');
      next.delete('cinema');
      next.set(kind, value);
      return next;
    });
  }, [setParams]);

  const close = useCallback(() => {
    setParams((p) => {
      const next = new URLSearchParams(p);
      next.delete('movie');
      next.delete('cinema');
      return next;
    });
  }, [setParams]);

  const openMovie = useCallback((id) => open('movie', id), [open]);
  const openCinema = useCallback((name) => open('cinema', name), [open]);

  const modal = (movieId || cinemaName) ? (
    <Suspense fallback={null}>
      <BreakdownModal movieId={movieId} cinemaName={movieId ? null : cinemaName}
        onMovie={openMovie} onCinema={openCinema} onClose={close} />
    </Suspense>
  ) : null;

  return { openMovie, openCinema, modal };
}
