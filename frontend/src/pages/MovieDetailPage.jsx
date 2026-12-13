import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { catalogApi } from '../api/catalog';
import { errorMessage } from '../api/client';
import Poster from '../components/Poster';
import {
  AGE_LABEL, STATUS_LABEL, duration, fullDate, money, shortDate, timeOf, toIsoDate, weekdayLabel,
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
      <section className="detail">
        <Poster movie={movie} className="detail-poster" />
        <div className="detail-body">
          <span className={`chip ${movie.status === 'NOW_SHOWING' ? 'chip-active' : ''}`}>{STATUS_LABEL[movie.status]}</span>
          <h1>{movie.title}</h1>
          <p className="muted">{movie.genre} · {duration(movie.duration)}</p>
          <table className="info">
            <tbody>
              <tr><th>Khởi chiếu</th><td>{fullDate(movie.releaseDate)}</td></tr>
              <tr><th>Quốc gia</th><td>{movie.country || 'Đang cập nhật'}</td></tr>
              <tr><th>Ngôn ngữ</th><td>{movie.language || 'Đang cập nhật'}</td></tr>
              <tr><th>Đạo diễn</th><td>{movie.director || 'Đang cập nhật'}</td></tr>
              <tr><th>Diễn viên</th><td>{movie.actors || 'Đang cập nhật'}</td></tr>
              {movie.ageRating && (
                <tr><th>Phân loại</th><td><b>{movie.ageRating}</b> · {AGE_LABEL[movie.ageRating]}</td></tr>
              )}
            </tbody>
          </table>
          <h3>Nội dung</h3>
          <p className="desc">{movie.description || 'Đang cập nhật.'}</p>
          {movie.trailerUrl && (
            <a className="btn btn-ghost" href={movie.trailerUrl} target="_blank" rel="noreferrer">▶ Xem trailer</a>
          )}
        </div>
      </section>

      <ShowtimePicker movieId={movie.id} />
    </>
  );
}

function ShowtimePicker({ movieId }) {
  const navigate = useNavigate();
  const [dates, setDates] = useState(null);       // ngày có suất chiếu (yyyy-MM-dd)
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

  // 7 ngày tới (+ các ngày xa hơn nếu có suất), ngày không có suất thì làm mờ
  const days = useMemo(() => {
    const list = [];
    const today = new Date();
    for (let i = 0; i < DAYS_SHOWN; i++) {
      list.push(toIsoDate(new Date(today.getFullYear(), today.getMonth(), today.getDate() + i)));
    }
    (dates || []).forEach((d) => !list.includes(d) && list.push(d));
    return list;
  }, [dates]);

  // Gom suất chiếu theo rạp
  const byCinema = useMemo(() => {
    const map = new Map();
    (showtimes || []).forEach((s) => {
      if (!map.has(s.cinemaId)) map.set(s.cinemaId, { name: s.cinemaName, address: s.cinemaAddress, items: [] });
      map.get(s.cinemaId).items.push(s);
    });
    return [...map.values()];
  }, [showtimes]);

  return (
    <section className="card showtimes" id="lich-chieu">
      <h2>Lịch chiếu</h2>
      {error && <p className="alert error">{error}</p>}
      {dates && dates.length === 0 && <p className="muted">Phim chưa có lịch chiếu. Mời bạn quay lại sau.</p>}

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

          {!showtimes && <p className="muted">Đang tải suất chiếu...</p>}
          {showtimes && byCinema.length === 0 && <p className="muted">Không có suất chiếu phù hợp.</p>}
          {byCinema.map((c) => (
            <div key={c.name} className="cinema-block">
              <div>
                <h3>{c.name}</h3>
                <p className="muted small">{c.address}</p>
              </div>
              <div className="time-chips">
                {c.items.map((s) => (
                  <button key={s.id} className="time-chip" title={`${s.roomName} · ${money(s.basePrice)}`}
                    onClick={() => navigate(`/booking/${s.id}`)}>
                    <b>{timeOf(s.startTime)}</b>
                    <span className="small muted">{s.roomName}</span>
                  </button>
                ))}
              </div>
            </div>
          ))}
        </>
      )}
    </section>
  );
}
