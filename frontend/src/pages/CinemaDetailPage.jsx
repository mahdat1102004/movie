import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { CalendarDays, Clock, MapPin, Phone } from 'lucide-react';
import { catalogApi } from '../api/catalog';
import { errorMessage } from '../api/client';
import Poster from '../components/Poster';
import FormatBadge from '../components/FormatBadge';
import { duration, shortDate, timeOf, toIsoDate, weekdayLabel } from '../utils/format';
import './cinemas.css';

const DAYS_SHOWN = 7;

export default function CinemaDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [cinema, setCinema] = useState(null);
  const [cinemas, setCinemas] = useState([]);
  const [date, setDate] = useState(() => toIsoDate(new Date()));
  const [showtimes, setShowtimes] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    catalogApi.cinemas().then(setCinemas).catch(() => {});
  }, []);

  useEffect(() => {
    setCinema(null);
    setError('');
    catalogApi.cinema(id).then(setCinema).catch((err) => setError(errorMessage(err)));
  }, [id]);

  useEffect(() => {
    let cancelled = false;
    setShowtimes(null);
    catalogApi.showtimesByCinema(id, date)
      .then((list) => !cancelled && setShowtimes(list))
      .catch((err) => !cancelled && setError(errorMessage(err)));
    return () => { cancelled = true; };
  }, [id, date]);

  const days = useMemo(() => {
    const today = new Date();
    return Array.from({ length: DAYS_SHOWN }, (_, i) =>
      toIsoDate(new Date(today.getFullYear(), today.getMonth(), today.getDate() + i)));
  }, []);

  const byMovie = useMemo(() => {
    const movies = new Map();
    (showtimes || []).forEach((s) => {
      if (!movies.has(s.movieId)) {
        movies.set(s.movieId, {
          id: s.movieId, title: s.movieTitle, posterUrl: s.moviePosterUrl,
          duration: s.movieDuration, ageRating: s.movieAgeRating, rooms: new Map(),
        });
      }
      const rooms = movies.get(s.movieId).rooms;
      const key = `${s.roomId}-${s.format}`;
      if (!rooms.has(key)) rooms.set(key, { name: s.roomName, format: s.format, items: [] });
      rooms.get(key).items.push(s);
    });
    return [...movies.values()].map((m) => ({
      ...m,
      rooms: [...m.rooms.values()]
        .sort((a, b) => a.name.localeCompare(b.name, 'vi', { numeric: true }))
        .map((r) => ({ ...r, items: r.items.sort((a, b) => a.startTime.localeCompare(b.startTime)) })),
    }));
  }, [showtimes]);

  if (error && !cinema) return <p className="alert error">{error} <Link to="/cinemas">Về danh sách rạp</Link></p>;
  if (!cinema) return <p className="muted">Đang tải...</p>;

  return (
    <>
      <section className="cinema-hero">
        <div className="cinema-hero-info">
          <h1>{cinema.name}</h1>
          <p className="cinema-line"><MapPin size={16} /> {cinema.address}, {cinema.city}</p>
          {cinema.hotline && <p className="cinema-line"><Phone size={16} /> Hotline {cinema.hotline}</p>}
        </div>
        {cinemas.length > 1 && (
          <label className="cinema-switch">
            Chọn rạp khác
            <select value={id} onChange={(e) => navigate(`/cinemas/${e.target.value}`)}>
              {cinemas.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
          </label>
        )}
      </section>

      <section className="showtimes">
        <h2 className="section-title"><CalendarDays size={28} /> Lịch chiếu tại rạp</h2>
        <div className="date-strip">
          {days.map((d) => (
            <button key={d} className={`date-chip ${d === date ? 'active' : ''}`} onClick={() => setDate(d)}>
              <span className="small">{weekdayLabel(d)}</span>
              <b>{shortDate(d)}</b>
            </button>
          ))}
        </div>

        {!showtimes && <p className="muted center">Đang tải suất chiếu...</p>}
        {showtimes && byMovie.length === 0 && <p className="muted center">Rạp chưa có suất chiếu trong ngày này.</p>}

        <div className="card" style={{ marginTop: 20, display: byMovie.length ? 'block' : 'none' }}>
          {byMovie.map((m) => (
            <div key={m.id} className="cinema-movie">
              <Link to={`/movies/${m.id}`}><Poster movie={m} /></Link>
              <div>
                <h3><Link to={`/movies/${m.id}`}>{m.title}</Link></h3>
                <div className="cinema-movie-meta">
                  {m.duration && <span><Clock size={14} /> {duration(m.duration)}</span>}
                  {m.ageRating && <span className={`age age-${m.ageRating}`} style={{ position: 'static' }}>{m.ageRating}</span>}
                </div>
                <div className="room-groups">
                  {m.rooms.map((r) => (
                    <div key={`${r.name}-${r.format}`} className="room-group">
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
            </div>
          ))}
        </div>
      </section>
    </>
  );
}
