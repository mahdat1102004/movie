import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { CalendarClock, ChartNoAxesCombined, ExternalLink, Film, ImageUp, Pencil, Plus, Search, Trash2 } from 'lucide-react';
import { adminApi } from '../../api/admin';
import { errorMessage } from '../../api/client';
import { duration, fullDate, toIsoDate } from '../../utils/format';
import { Alert, Modal, MovieStatusBadge, PageHead } from '../ui';
import { MOVIE_STATUS_LABEL } from '../format';
import { useStatsModal } from '../statsModal';

const monthAfter = (iso) => {
  const d = new Date(`${iso}T00:00:00`);
  d.setDate(d.getDate() + 45);
  return toIsoDate(d);
};

const EMPTY = {
  title: '', genre: '', duration: 120, releaseDate: '', country: '', language: '', ageRating: '',
  director: '', actors: '', description: '', posterUrl: '', trailerUrl: '', status: 'COMING_SOON',
};
const PAGE_SIZE = 10;

function PosterUpload({ value, onChange }) {
  const input = useRef(null);
  const [over, setOver] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const upload = async (file) => {
    if (!file) return;
    setError('');
    setBusy(true);
    try {
      const { url } = await adminApi.uploadPoster(file);
      onChange(url);
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div>
      <div className="a-upload">
        <div className="a-upload-preview">{value ? <img src={value} alt="Poster" /> : <Film size={28} />}</div>
        <div
          className={`a-drop ${over ? 'over' : ''}`}
          onClick={() => input.current?.click()}
          onDragOver={(e) => { e.preventDefault(); setOver(true); }}
          onDragLeave={() => setOver(false)}
          onDrop={(e) => { e.preventDefault(); setOver(false); upload(e.dataTransfer.files?.[0]); }}
        >
          <span className="a-drop-icon"><ImageUp size={20} /></span>
          <b>{busy ? 'Đang tải ảnh lên...' : 'Kéo thả ảnh poster vào đây'}</b>
          <span>hoặc bấm để chọn file JPG, PNG, WEBP (tối đa 5MB)</span>
          <input ref={input} type="file" accept="image/jpeg,image/png,image/webp" hidden
            onChange={(e) => { upload(e.target.files?.[0]); e.target.value = ''; }} />
        </div>
      </div>
      {error && <div className="a-hint" style={{ color: 'var(--a-error)' }}>{error}</div>}
      <label style={{ marginTop: 12 }}>
        Hoặc dán đường dẫn ảnh
        <input value={value} onChange={(e) => onChange(e.target.value)} placeholder="https://... hoặc /posters/ten-phim.jpg" />
      </label>
    </div>
  );
}

function MovieForm({ movie, onClose, onSaved }) {
  const [form, setForm] = useState(() => (movie ? Object.fromEntries(Object.keys(EMPTY).map((k) => [k, movie[k] ?? ''])) : EMPTY));
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    setSaving(true);
    const body = {
      ...form,
      duration: Number(form.duration),
      releaseDate: form.releaseDate || null,
      ageRating: form.ageRating || null,
    };
    try {
      if (movie) await adminApi.updateMovie(movie.id, body);
      else await adminApi.createMovie(body);
      onSaved(movie ? 'Đã cập nhật phim' : 'Đã thêm phim mới');
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      title={movie ? 'Sửa phim' : 'Thêm phim mới'}
      subtitle="Thông tin hiển thị cho khách ở trang chủ và trang chi tiết phim"
      onClose={onClose}
      footer={(
        <>
          <button type="button" className="a-btn outline" onClick={onClose}>Hủy</button>
          <button type="submit" form="movie-form" className="a-btn" disabled={saving}>{saving ? 'Đang lưu...' : 'Lưu phim'}</button>
        </>
      )}
    >
      <Alert error={error} />
      <form id="movie-form" className="a-form-grid" onSubmit={submit}>
        <label className="full">Tên phim *<input required value={form.title} onChange={set('title')} /></label>
        <div className="full"><PosterUpload value={form.posterUrl} onChange={(url) => setForm((f) => ({ ...f, posterUrl: url }))} /></div>
        <label>Thể loại<input value={form.genre} onChange={set('genre')} placeholder="Hành động, Phiêu lưu" /></label>
        <label>Thời lượng (phút) *<input type="number" min="30" max="300" required value={form.duration} onChange={set('duration')} /></label>
        <label>Ngày khởi chiếu<input type="date" value={form.releaseDate} onChange={set('releaseDate')} /></label>
        <label>Trạng thái
          <select value={form.status} onChange={set('status')}>
            {Object.entries(MOVIE_STATUS_LABEL).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </label>
        <label>Phân loại độ tuổi
          <select value={form.ageRating} onChange={set('ageRating')}>
            <option value="">Chưa phân loại</option>
            {['P', 'K', 'T13', 'T16', 'T18'].map((a) => <option key={a} value={a}>{a}</option>)}
          </select>
        </label>
        <label>Quốc gia<input value={form.country} onChange={set('country')} /></label>
        <label>Ngôn ngữ<input value={form.language} onChange={set('language')} /></label>
        <label>Đạo diễn<input value={form.director} onChange={set('director')} /></label>
        <label className="full">Diễn viên<input value={form.actors} onChange={set('actors')} /></label>
        <label className="full">Trailer (link YouTube)<input value={form.trailerUrl} onChange={set('trailerUrl')} /></label>
        <label className="full">Nội dung phim<textarea rows="4" value={form.description} onChange={set('description')} /></label>
      </form>
    </Modal>
  );
}

export default function Movies() {
  const [data, setData] = useState(null);
  const [params, setParams] = useSearchParams();
  const page = Number(params.get('page') || 0);
  const status = params.get('status') || '';
  const keyword = params.get('keyword') || '';
  const update = (key, value) => setParams((p) => {
    const next = new URLSearchParams(p);
    if (value === '' || value == null) next.delete(key); else next.set(key, value);
    if (key !== 'page') next.delete('page');
    return next;
  }, { replace: key === 'keyword' });
  const setPage = (fn) => update('page', fn(page) || '');
  const { openMovie, modal } = useStatsModal();
  const [editing, setEditing] = useState(null);
  const [deleting, setDeleting] = useState(null);
  const [msg, setMsg] = useState({});

  const load = useCallback(() => {
    adminApi.movies({ page, size: PAGE_SIZE, status: status || undefined, keyword: keyword || undefined })
      .then(setData)
      .catch((e) => setMsg({ error: errorMessage(e) }));
  }, [page, status, keyword]);

  useEffect(() => { load(); }, [load]);

  const onSaved = (text) => {
    setEditing(null);
    setMsg({ success: text });
    load();
  };

  const confirmDelete = async () => {
    try {
      await adminApi.deleteMovie(deleting.id);
      setMsg({ success: `Đã xóa phim ${deleting.title}` });
      load();
    } catch (e) {
      setMsg({ error: errorMessage(e) });
    }
    setDeleting(null);
  };

  return (
    <>
      <PageHead title="Phim" />
      <Alert {...msg} />
      <div className="a-card">
        <div className="a-card-head">
          <div>
            <h3>Danh sách phim</h3>
            <p>{data ? `${data.totalElements} phim` : 'Đang tải...'}</p>
          </div>
          <div className="a-toolbar">
            <div className="a-search">
              <Search size={16} />
              <input placeholder="Tìm theo tên phim" value={keyword} onChange={(e) => update('keyword', e.target.value)} />
            </div>
            <select value={status} onChange={(e) => update('status', e.target.value)}>
              <option value="">Tất cả trạng thái</option>
              {Object.entries(MOVIE_STATUS_LABEL).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </select>
            <button className="a-btn" onClick={() => setEditing({})}><Plus size={18} /> Thêm phim</button>
          </div>
        </div>
        <div className="a-card-body" style={{ padding: '16px 0 0' }}>
          <div className="a-table-wrap">
            <table className="a-table">
              <thead>
                <tr><th>Phim</th><th>Thời lượng</th><th>Khởi chiếu</th><th>Độ tuổi</th><th>Đạo diễn</th><th>Trạng thái</th><th /></tr>
              </thead>
              <tbody>
                {data?.content.map((m) => (
                  <tr key={m.id}>
                    <td>
                      <div className="a-cell-movie">
                        <div className="a-thumb">{m.posterUrl ? <img src={m.posterUrl} alt="" loading="lazy" decoding="async" /> : <Film size={18} />}</div>
                        <div>
                          <button type="button" className="a-link-text a-strong" title="Xem doanh thu theo rạp và tháng" onClick={() => openMovie(m.id)}>{m.title}</button>
                          <div className="a-sub">{m.genre || 'Chưa có thể loại'}</div>
                        </div>
                      </div>
                    </td>
                    <td>{duration(m.duration)}</td>
                    <td>{fullDate(m.releaseDate)}</td>
                    <td>{m.ageRating ? <span className="a-badge">{m.ageRating}</span> : '-'}</td>
                    <td>{m.director || '-'}</td>
                    <td><MovieStatusBadge value={m.status} /></td>
                    <td className="num">
                      <div className="a-actions">
                        <button className="a-act" title="Thống kê doanh thu" onClick={() => openMovie(m.id)}><ChartNoAxesCombined size={16} /></button>
                        <Link className="a-act" title="Suất chiếu của phim" to={`/admin/showtimes?movieId=${m.id}${m.status === 'ENDED' && m.releaseDate ? `&from=${m.releaseDate}&to=${monthAfter(m.releaseDate)}&status=` : ''}`}><CalendarClock size={16} /></Link>
                        <a className="a-act" title="Xem trang phim của khách" href={`/movies/${m.id}`} target="_blank" rel="noreferrer"><ExternalLink size={16} /></a>
                        <button className="a-act" title="Sửa" onClick={() => setEditing(m)}><Pencil size={16} /></button>
                        <button className="a-act danger" title="Xóa" onClick={() => setDeleting(m)}><Trash2 size={16} /></button>
                      </div>
                    </td>
                  </tr>
                ))}
                {data && !data.content.length && <tr><td colSpan={7} className="a-empty">Không có phim nào</td></tr>}
              </tbody>
            </table>
          </div>
          {data && data.totalPages > 1 && (
            <div className="a-pager">
              <span>Trang {data.page + 1} / {data.totalPages}</span>
              <div className="a-pager-btns">
                <button className="a-btn outline sm" disabled={page === 0} onClick={() => setPage((p) => p - 1)}>Trước</button>
                <button className="a-btn outline sm" disabled={data.last} onClick={() => setPage((p) => p + 1)}>Sau</button>
              </div>
            </div>
          )}
        </div>
      </div>

      {editing && <MovieForm movie={editing.id ? editing : null} onClose={() => setEditing(null)} onSaved={onSaved} />}
      {deleting && (
        <Modal size="sm" title="Xóa phim?" onClose={() => setDeleting(null)}
          footer={(
            <>
              <button className="a-btn outline" onClick={() => setDeleting(null)}>Hủy</button>
              <button className="a-btn danger" onClick={confirmDelete}>Xóa phim</button>
            </>
          )}
        >
          <p style={{ margin: 0, color: 'var(--a-gray-600)' }}>
            Phim <b>{deleting.title}</b> sẽ bị xóa. Phim đã có suất chiếu thì không xóa được, hãy chuyển trạng thái sang Ngừng chiếu.
          </p>
        </Modal>
      )}
      {modal}
    </>
  );
}
