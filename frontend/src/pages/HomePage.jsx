import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { catalogApi } from '../api/catalog';
import { errorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import MovieCard from '../components/MovieCard';
import Poster from '../components/Poster';
import { posterBackground } from '../utils/poster';
import { duration, shortDate, timeOf, toIsoDate, weekdayLabel } from '../utils/format';
import { ChevronLeft, ChevronRight, CirclePlay, Clock, Info, Tag, Ticket } from 'lucide-react';

const TABS = [
  { key: 'NOW_SHOWING', label: 'Phim đang chiếu' },
  { key: 'COMING_SOON', label: 'Phim sắp chiếu' },
];
const PAGE_SIZE = 12;
const SLIDE_MS = 6000;
const QUICK_DAYS = 7;

export default function HomePage() {
  const [params, setParams] = useSearchParams();
  const status = params.get('tab') === 'COMING_SOON' ? 'COMING_SOON' : 'NOW_SHOWING';
  const keyword = params.get('q') || '';
  const [nowShowing, setNowShowing] = useState([]);

  useEffect(() => {
    catalogApi.movies({ status: 'NOW_SHOWING', size: 50 })
      .then((r) => setNowShowing(r.content || []))
      .catch(() => {});
  }, []);

  const update = (next) => {
    const p = new URLSearchParams(params);
    Object.entries(next).forEach(([k, v]) => (v ? p.set(k, v) : p.delete(k)));
    setParams(p, { replace: true });
  };

  return (
    <>
      {!keyword && nowShowing.length > 0 && <HeroCarousel movies={nowShowing.slice(0, 5)} />}
      <QuickBooking />

      <section className="movies-section" id="phim">
        <div className="section-tabs">
          {TABS.map((t) => (
            <button key={t.key} className={`section-tab ${status === t.key ? 'active' : ''}`}
              onClick={() => update({ tab: t.key === 'NOW_SHOWING' ? '' : t.key })}>
              {t.label}
            </button>
          ))}
        </div>

        {keyword && (
          <p className="search-result">
            Kết quả tìm kiếm cho “<b>{keyword}</b>” · <button className="link" onClick={() => update({ q: '' })}>Xóa tìm kiếm</button>
          </p>
        )}
        <MovieList key={`${status}|${keyword}`} status={status} keyword={keyword} />
      </section>

      <MemberBanner />
    </>
  );
}

function HeroCarousel({ movies }) {
  const [index, setIndex] = useState(0);
  const [paused, setPaused] = useState(false);
  const count = movies.length;

  useEffect(() => {
    if (paused || count < 2) return;
    const timer = setTimeout(() => setIndex((i) => (i + 1) % count), SLIDE_MS);
    return () => clearTimeout(timer);
  }, [paused, count, index]);

  const go = (step) => setIndex((i) => (i + step + count) % count);

  return (
    <section className={`hero-carousel ${paused ? 'paused' : ''}`} style={{ '--slide-ms': `${SLIDE_MS}ms` }} onMouseEnter={() => setPaused(true)} onMouseLeave={() => setPaused(false)}>
      {movies.map((m, i) => (
        <div key={m.id} className={`hero-slide ${i === index ? 'active' : ''}`} aria-hidden={i !== index}>
          <div className="hero-bg"
            style={m.posterUrl ? { backgroundImage: `url(${m.posterUrl})` } : { background: posterBackground(m) }} />
          <div className="hero-shade" />
          <div className="hero-content">
            <Poster movie={m} className="hero-poster" />
            <div className="hero-info">
              <span className="hero-badge">Đang chiếu</span>
              <h1>{m.title}</h1>
              <p className="hero-meta">
                {m.genre && <span><Tag size={16} /> {m.genre}</span>}
                {m.duration > 0 && <span><Clock size={16} /> {duration(m.duration)}</span>}
                {m.ageRating && <span className={`age-inline age-${m.ageRating}`}>{m.ageRating}</span>}
              </p>
              {m.description && <p className="hero-desc">{m.description}</p>}
              <div className="hero-actions">
                <Link to={`/movies/${m.id}#lich-chieu`} className="btn btn-yellow btn-lg"><Ticket size={20} /> Đặt vé ngay</Link>
                {m.trailerUrl
                  ? <a href={m.trailerUrl} target="_blank" rel="noreferrer" className="btn btn-outline btn-lg"><CirclePlay size={20} /> Xem trailer</a>
                  : <Link to={`/movies/${m.id}`} className="btn btn-outline btn-lg"><Info size={20} /> Chi tiết phim</Link>}
              </div>
            </div>
          </div>
        </div>
      ))}
      {count > 1 && (
        <>
          <button className="hero-arrow prev" onClick={() => go(-1)} aria-label="Phim trước"><ChevronLeft size={26} /></button>
          <button className="hero-arrow next" onClick={() => go(1)} aria-label="Phim sau"><ChevronRight size={26} /></button>
          <div className="hero-dots">
            {movies.map((m, i) => (
              <button key={m.id} className={i === index ? 'active' : ''} onClick={() => setIndex(i)} aria-label={m.title} />
            ))}
          </div>
        </>
      )}
    </section>
  );
}

function QuickBooking() {
  const navigate = useNavigate();
  const [cinemas, setCinemas] = useState([]);
  const [cinemaId, setCinemaId] = useState('');
  const [showtimes, setShowtimes] = useState(null);
  const [movieId, setMovieId] = useState('');
  const [date, setDate] = useState('');
  const [showtimeId, setShowtimeId] = useState('');

  useEffect(() => {
    catalogApi.cinemas().then(setCinemas).catch(() => {});
  }, []);

  useEffect(() => {
    setShowtimes(null);
    if (!cinemaId) return;
    let cancelled = false;
    const today = new Date();
    const days = Array.from({ length: QUICK_DAYS }, (_, i) => {
      const d = new Date(today);
      d.setDate(today.getDate() + i);
      return toIsoDate(d);
    });
    Promise.all(days.map((d) => catalogApi.showtimesByCinema(cinemaId, d).catch(() => [])))
      .then((lists) => {
        if (cancelled) return;
        const now = Date.now();
        setShowtimes(lists.flat().filter((s) => new Date(s.startTime).getTime() > now)
          .sort((a, b) => a.startTime.localeCompare(b.startTime)));
      });
    return () => { cancelled = true; };
  }, [cinemaId]);

  const movies = useMemo(() => {
    const map = new Map();
    (showtimes ?? []).forEach((s) => { if (!map.has(s.movieId)) map.set(s.movieId, s.movieTitle); });
    return [...map.entries()].sort((a, b) => a[1].localeCompare(b[1], 'vi'));
  }, [showtimes]);
  const dates = useMemo(
    () => [...new Set((showtimes ?? []).filter((s) => s.movieId === movieId).map((s) => s.startTime.slice(0, 10)))],
    [showtimes, movieId]
  );
  const times = date ? (showtimes ?? []).filter((s) => s.movieId === movieId && s.startTime.startsWith(date)) : [];

  const pickCinema = (id) => { setCinemaId(id); setMovieId(''); setDate(''); setShowtimeId(''); };
  const pickMovie = (id) => { setMovieId(id); setDate(''); setShowtimeId(''); };
  const pickDate = (d) => { setDate(d); setShowtimeId(''); };

  const submit = (e) => {
    e.preventDefault();
    if (showtimeId) navigate(`/booking/${showtimeId}`);
  };

  const loading = cinemaId && showtimes === null;

  return (
    <form className="quick-booking" onSubmit={submit}>
      <h2><Ticket size={22} /> Đặt vé nhanh</h2>
      <select value={cinemaId} onChange={(e) => pickCinema(e.target.value)}>
        <option value="">1. Chọn rạp</option>
        {cinemas.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
      </select>
      <select value={movieId} onChange={(e) => pickMovie(e.target.value)} disabled={!cinemaId || !movies.length}>
        <option value="">{loading ? 'Đang tải phim...' : cinemaId && !movies.length ? 'Rạp chưa có suất chiếu' : '2. Chọn phim'}</option>
        {movies.map(([id, title]) => <option key={id} value={id}>{title}</option>)}
      </select>
      <select value={date} onChange={(e) => pickDate(e.target.value)} disabled={!movieId}>
        <option value="">3. Chọn ngày</option>
        {dates.map((d) => <option key={d} value={d}>{weekdayLabel(d)}, {shortDate(d)}</option>)}
      </select>
      <select value={showtimeId} onChange={(e) => setShowtimeId(e.target.value)} disabled={!date}>
        <option value="">4. Chọn suất</option>
        {times.map((s) => (
          <option key={s.id} value={s.id}>{timeOf(s.startTime)} · {s.format} · {s.roomName}</option>
        ))}
      </select>
      <button className="btn btn-purple" disabled={!showtimeId}>Đặt ngay</button>
    </form>
  );
}

function MemberBanner() {
  const { user } = useAuth();
  return (
    <section className="member-banner">
      <div>
        <h2>Thành viên CineTicket</h2>
        <p>Đăng ký tài khoản để giữ ghế, thanh toán nhanh và xem lại lịch sử đặt vé của bạn.</p>
      </div>
      {user
        ? <Link to="/profile" className="btn btn-yellow btn-lg">Vé của tôi</Link>
        : <Link to="/register" className="btn btn-yellow btn-lg">Đăng ký ngay</Link>}
    </section>
  );
}

function MovieList({ status, keyword }) {
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    let cancelled = false;
    catalogApi.movies({ status, keyword: keyword || undefined, page, size: PAGE_SIZE })
      .then((r) => {
        if (cancelled) return;
        setData((prev) => (page > 0 && prev ? { ...r, content: [...prev.content, ...r.content] } : r));
      })
      .catch((err) => !cancelled && setError(errorMessage(err)));
    return () => { cancelled = true; };
  }, [status, keyword, page]);

  if (error) return <p className="alert error">{error}</p>;
  if (!data) return <p className="muted center">Đang tải phim...</p>;
  if (data.content.length === 0) return <p className="muted center">Không có phim nào.</p>;
  return (
    <>
      <div className="movie-grid">
        {data.content.map((m) => <MovieCard key={m.id} movie={m} />)}
      </div>
      {!data.last && (
        <div className="center">
          <button className="btn btn-outline" onClick={() => setPage((p) => p + 1)}>Xem thêm</button>
        </div>
      )}
    </>
  );
}
