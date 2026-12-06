import { useState } from 'react';
import { posterBackground } from '../utils/poster';
import { Film } from 'lucide-react';

export default function Poster({ movie, className = '' }) {
  const [broken, setBroken] = useState(false);
  const age = movie.ageRating && <span className={`age age-${movie.ageRating}`}>{movie.ageRating}</span>;

  if (movie.posterUrl && !broken) {
    return (
      <div className={`poster poster-photo ${className}`}>
        <img src={movie.posterUrl} alt={movie.title} loading="lazy" onError={() => setBroken(true)} />
        <span className="poster-title">{movie.title}</span>
        {age}
      </div>
    );
  }
  return (
    <div className={`poster poster-fallback ${className}`} style={{ background: posterBackground(movie) }}>
      <Film className="poster-icon" size={56} strokeWidth={1.25} />
      <span className="poster-title">{movie.title}</span>
      {age}
    </div>
  );
}
