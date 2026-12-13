import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { catalogApi } from '../api/catalog';
import { errorMessage } from '../api/client';
import MovieCard from '../components/MovieCard';
import Poster from '../components/Poster';
import { duration } from '../utils/format';

const TABS = [
  { key: 'NOW_SHOWING', label: 'Đang chiếu' },
  { key: 'COMING_SOON', label: 'Sắp chiếu' },
];
const PAGE_SIZE = 12;

export default function HomePage() {
  const [params, setParams] = useSearchParams();
  const status = params.get('tab') === 'COMING_SOON' ? 'COMING_SOON' : 'NOW_SHOWING';
  const keyword = params.get('q') || '';
  const [search, setSearch] = useState(keyword);
  const [featured, setFeatured] = useState(null);

  // Phim nổi bật ở banner: phim đang chiếu mới nhất
  useEffect(() => {
    catalogApi.movies({ status: 'NOW_SHOWING', size: 1 })
      .then((r) => setFeatured(r.content[0] || null))
      .catch(() => {});
  }, []);

  const update = (next) => {
    const p = new URLSearchParams(params);
    Object.entries(next).forEach(([k, v]) => (v ? p.set(k, v) : p.delete(k)));
    setParams(p, { replace: true });
  };

  const onSearch = (e) => {
    e.preventDefault();
    update({ q: search.trim() });
  };

  return (
    <>
      {featured && !keyword && (
        <section className="hero">
          <Poster movie={featured} className="hero-poster" />
          <div className="hero-body">
            <span className="chip chip-active">Nổi bật</span>
            <h1>{featured.title}</h1>
            <p className="muted">{featured.genre} · {duration(featured.duration)}</p>
            <p className="hero-desc">{featured.description}</p>
            <Link to={`/movies/${featured.id}`} className="btn">Đặt vé ngay</Link>
          </div>
        </section>
      )}

      <div className="toolbar">
        <div className="tabs">
          {TABS.map((t) => (
            <button key={t.key} className={`tab ${status === t.key ? 'active' : ''}`}
              onClick={() => update({ tab: t.key === 'NOW_SHOWING' ? '' : t.key })}>
              {t.label}
            </button>
          ))}
        </div>
        <form className="search" onSubmit={onSearch}>
          <input placeholder="Tìm tên phim..." value={search} onChange={(e) => setSearch(e.target.value)} />
          <button className="btn btn-sm">Tìm</button>
        </form>
      </div>

      {keyword && (
        <p className="muted">
          Kết quả cho “{keyword}” · <button className="link" onClick={() => { setSearch(''); update({ q: '' }); }}>Xóa tìm kiếm</button>
        </p>
      )}
      {/* key đổi khi đổi tab/từ khóa -> danh sách tải lại từ trang 0 */}
      <MovieList key={`${status}|${keyword}`} status={status} keyword={keyword} />
    </>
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
        // Trang > 0 thì nối thêm vào danh sách ("Xem thêm")
        setData((prev) => (page > 0 && prev ? { ...r, content: [...prev.content, ...r.content] } : r));
      })
      .catch((err) => !cancelled && setError(errorMessage(err)));
    return () => { cancelled = true; };
  }, [status, keyword, page]);

  if (error) return <p className="alert error">{error}</p>;
  if (!data) return <p className="muted">Đang tải phim...</p>;
  if (data.content.length === 0) return <p className="muted">Không có phim nào.</p>;
  return (
    <>
      <div className="movie-grid">
        {data.content.map((m) => <MovieCard key={m.id} movie={m} />)}
      </div>
      {!data.last && (
        <div className="center">
          <button className="btn btn-ghost" onClick={() => setPage((p) => p + 1)}>Xem thêm</button>
        </div>
      )}
    </>
  );
}
