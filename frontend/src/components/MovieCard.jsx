import { Link } from 'react-router-dom';
import Poster from './Poster';
import { duration, fullDate } from '../utils/format';

export default function MovieCard({ movie }) {
  const comingSoon = movie.status === 'COMING_SOON';
  return (
    <Link to={`/movies/${movie.id}`} className="movie-card">
      <Poster movie={movie} />
      <div className="movie-card-body">
        <h3>{movie.title}</h3>
        <p className="muted small">{movie.genre}</p>
        <p className="muted small">
          {comingSoon ? `Khởi chiếu ${fullDate(movie.releaseDate)}` : duration(movie.duration)}
        </p>
      </div>
      <span className="btn btn-sm movie-card-cta">{comingSoon ? 'Xem chi tiết' : 'Đặt vé'}</span>
    </Link>
  );
}
