import { useState } from 'react';

// Màu nền ổn định theo tên phim, dùng khi phim chưa có poster
function hueOf(text = '') {
  let h = 0;
  for (const ch of text) h = (h * 31 + ch.charCodeAt(0)) % 360;
  return h;
}

export default function Poster({ movie, className = '' }) {
  const [broken, setBroken] = useState(false);
  const age = movie.ageRating && <span className={`age age-${movie.ageRating}`}>{movie.ageRating}</span>;

  if (movie.posterUrl && !broken) {
    return (
      <div className={`poster ${className}`}>
        <img src={movie.posterUrl} alt={movie.title} loading="lazy" onError={() => setBroken(true)} />
        {age}
      </div>
    );
  }
  const hue = hueOf(movie.title);
  return (
    <div
      className={`poster poster-fallback ${className}`}
      style={{ background: `linear-gradient(160deg, hsl(${hue} 55% 32%), hsl(${(hue + 60) % 360} 60% 12%))` }}
    >
      <span className="poster-title">{movie.title}</span>
      {age}
    </div>
  );
}
