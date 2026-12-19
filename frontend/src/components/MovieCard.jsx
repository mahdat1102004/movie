import { Link } from 'react-router-dom';
import Poster from './Poster';
import TrailerButton from './TrailerButton';
import { duration, fullDate } from '../utils/format';
import { CalendarDays, Clock, Globe, Info, Tag, Ticket } from 'lucide-react';

export default function MovieCard({ movie }) {
  const comingSoon = movie.status === 'COMING_SOON';
  const detail = `/movies/${movie.id}`;
  return (
    <div className="movie-card">
      <Link to={detail} className="movie-card-poster">
        <Poster movie={movie} />
        <div className="movie-card-overlay">
          <h4>{movie.title}</h4>
          {movie.genre && <p><Tag size={15} /> {movie.genre}</p>}
          {movie.duration > 0 && <p><Clock size={15} /> {duration(movie.duration)}</p>}
          {movie.country && <p><Globe size={15} /> {movie.country}</p>}
          {comingSoon && <p><CalendarDays size={15} /> Khởi chiếu {fullDate(movie.releaseDate)}</p>}
        </div>
      </Link>
      <Link to={detail} className="movie-card-title">{movie.title}</Link>
      <div className="movie-card-actions">
        {movie.trailerUrl ? (
          <TrailerButton url={movie.trailerUrl} title={movie.title} className="trailer-link" iconSize={16} />
        ) : (
          <Link to={detail} className="trailer-link"><Info size={16} /> Chi tiết</Link>
        )}
        <Link to={comingSoon ? detail : `${detail}#lich-chieu`} className="btn btn-yellow btn-sm">
          {comingSoon ? 'Tìm hiểu' : <><Ticket size={15} /> Đặt vé</>}
        </Link>
      </div>
    </div>
  );
}
