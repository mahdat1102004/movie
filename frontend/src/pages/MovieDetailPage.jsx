import { CalendarDays, Clock, Globe, Tag, Ticket } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { catalogApi } from '../api/catalog';
import { errorMessage } from '../api/client';
import Poster from '../components/Poster';
import TrailerButton from '../components/TrailerButton';
import FormatBadge from '../components/FormatBadge';
import { posterBackground } from '../utils/poster';
import {
  AGE_LABEL, STATUS_LABEL, duration, fullDate, shortDate, timeOf, toIsoDate, weekdayLabel,
} from '../utils/format';

const DAYS_SHOWN = 7;

export default function MovieDetailPage() {
  const { id } = useParams();
  const [movie, setMovie] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    setMovie(null);
    setError('');
    catalogApi.movie(id).then(setMovie).catch((err) => setError(errorMessage(err)));
  }, [id]);

  if (error) return <p className="alert error">{error} <Link to="/">Về trang chủ</Link></p>;
  if (!movie) return <p className="muted">Đang tải...</p>;

  return (
    <>
      <section className="detail-hero">
        <div className="hero-bg"
          style={movie.posterUrl ? { backgroundImage: `url(${movie.posterUrl})` } : { background: posterBackground(movie) }} />
        <div className="hero-shade" />
        <div className="detail">
          <Poster movie={movie} className="detail-poster" />
          <div className="detail-body">
            <span className={`chip ${movie.status === 'NOW_SHOWING' ? 'chip-active' : ''}`}>{STATUS_LABEL[movie.status]}</span>
            <h1>{movie.title}</h1>
            <p className="detail-meta">
              {movie.genre && <span><Tag size={16} /> {movie.genre}</span>}
              {movie.duration > 0 && <span><Clock size={16} /> {duration(movie.duration)}</span>}
              {movie.country && <span><Globe size={16} /> {movie.country}</span>}
              {movie.ageRating && <span className={`age-inline age-${movie.ageRating}`}>{movie.ageRating}</span>}
            </p>
            <table className="info">
              <tbody>
                <tr><th>Thể loại</th><td>{movie.genre || 'Đang cập nhật'}</td></tr>
                <tr><th>Quốc gia</th><td>{movie.country || 'Đang cập nhật'}</td></tr>
                <tr><th>Thời lượng</th><td>{movie.duration > 0 ? duration(movie.duration) : 'Đang cập nhật'}</td></tr>
                <tr><th>Khởi chiếu</th><td>{fullDate(movie.releaseDate)}</td></tr>
                <tr><th>Ngôn ngữ</th><td>{movie.language || 'Đang cập nhật'}</td></tr>
                <tr><th>Đạo diễn</th><td>{movie.director || 'Đang cập nhật'}</td></tr>
                <tr><th>Diễn viên</th><td>{movie.actors || 'Đang cập nhật'}</td></tr>
                {movie.ageRating && (
                  <tr><th>Phân loại</th><td><b>{movie.ageRating}</b> · {AGE_LABEL[movie.ageRating]}</td></tr>
                )}
              </tbody>
            </table>
            <h3>Nội dung phim</h3>
            <p className="desc">{movie.description || 'Đang cập nhật.'}</p>
            <div className="detail-actions">
              {movie.status === 'NOW_SHOWING' && <a href="#lich-chieu" className="btn btn-yellow btn-lg"><Ticket size={20} /> Đặt vé</a>}
              {movie.trailerUrl && (
                <TrailerButton url={movie.trailerUrl} title={movie.title} />
              )}
            </div>
          </div>
        </div>
      </section>

      <ShowtimePicker movieId={movie.id} />
    </>
  );
}

function ShowtimePicker({ movieId }) {
  const navigate = useNavigate();
  const [dates, setDates] = useState(null);
  const [date, setDate] = useState(null);
  const [city, setCity] = useState('');
  const [cities, setCities] = useState([]);
  const [showtimes, setShowtimes] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    catalogApi.showtimeDates(movieId)
      .then((d) => { setDates(d); setDate(d[0] || null); })
      .catch((err) => setError(errorMessage(err)));
    catalogApi.cinemas()
      .then((list) => setCities([...new Set(list.map((c) => c.city))]))
      .catch(() => {});
  }, [movieId]);

  useEffect(() => {
    if (!date) return;
    let cancelled = false;
    setShowtimes(null);
    catalogApi.showtimesByMovie(movieId, date, city)
      .then((list) => !cancelled && setShowtimes(list))
      .catch((err) => !cancelled && setError(errorMessage(err)));
    return () => { cancelled = true; };
  }, [movieId, date, city]);

  const days = useMemo(() => {
    const list = [];
    const today = new Date();
    for (let i = 0; i < DAYS_SHOWN; i++) {
      list.push(toIsoDate(new Date(today.getFullYear(), today.getMonth(), today.getDate() + i)));
    }
    (dates || []).forEach((d) => !list.includes(d) && list.push(d));
    return list;
  }, [dates]);

  const byCinema = useMemo(() => {
    const cinemas = new Map();
    (showtimes || []).forEach((s) => {
      if (!cinemas.has(s.cinemaId)) cinemas.set(s.cinemaId, { name: s.cinemaName, address: s.cinemaAddress, rooms: new Map() });
      const rooms = cinemas.get(s.cinemaId).rooms;
      if (!rooms.has(s.roomId)) rooms.set(s.roomId, { name: s.roomName, format: s.format, items: [] });
      rooms.get(s.roomId).items.push(s);
    });
    return [...cinemas.values()].map((c) => ({
      ...c,
      rooms: [...c.rooms.values()]
        .sort((a, b) => a.name.localeCompare(b.name, 'vi', { numeric: true }))
        .map((r) => ({ ...r, items: r.items.sort((a, b) => a.startTime.localeCompare(b.startTime)) })),
    }));
  }, [showtimes]);

  return (
    <section className="showtimes" id="lich-chieu">
      <h2 className="section-title"><CalendarDays size={28} /> Lịch chiếu</h2>
      {error && <p className="alert error">{error}</p>}
      {dates && dates.length === 0 && <p className="muted center">Phim chưa có lịch chiếu. Mời bạn quay lại sau.</p>}

      {dates && dates.length > 0 && (
        <>
          <div className="date-strip">
            {days.map((d) => {
              const enabled = dates.includes(d);
              return (
                <button key={d} disabled={!enabled}
                  className={`date-chip ${d === date ? 'active' : ''}`} onClick={() => setDate(d)}>
                  <span className="small">{weekdayLabel(d)}</span>
                  <b>{shortDate(d)}</b>
                </button>
              );
            })}
          </div>

          {cities.length > 1 && (
            <div className="chips">
              {['', ...cities].map((c) => (
                <button key={c || 'all'} className={`chip ${city === c ? 'chip-active' : ''}`} onClick={() => setCity(c)}>
                  {c || 'Tất cả'}
                </button>
              ))}
            </div>
          )}

          {!showtimes && <p className="muted center">Đang tải suất chiếu...</p>}
          {showtimes && byCinema.length === 0 && <p className="muted center">Không có suất chiếu phù hợp.</p>}
          {byCinema.map((c) => (
            <div key={c.name} className="cinema-block">
              <div>
                <h3>{c.name}</h3>
                <p className="muted small">{c.address}</p>
              </div>
              <div className="room-groups">
                {c.rooms.map((r) => (
                  <div key={r.name} className="room-group">
                    <div className="room-head">
                      <span>{r.name}</span>
                      <FormatBadge format={r.format} />
                    </div>
                    <div className="time-chips">
                      {r.items.map((s) => (
                        <button key={s.id} className="time-chip" title={`${r.name} · ${s.format}`}
                          onClick={() => navigate(`/booking/${s.id}`)}>
                          <b>{timeOf(s.startTime)}</b>
                        </button>
                      ))}
                    </div>
                  </div>
                ))}
              </div>
            </div>
          ))}
        </>
      )}
    </section>
  );
}
