import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { Ban, Plus, ReceiptText, X } from 'lucide-react';
import { adminApi } from '../../api/admin';
import { errorMessage } from '../../api/client';
import { addDays, fullDate, money, timeOf, toIsoDate } from '../../utils/format';
import { Alert, FormatBadge, Modal, PageHead, ShowtimeStatusBadge } from '../ui';
import { useStatsModal } from '../statsModal';


function ShowtimeForm({ movies, cinemas, rooms, initialCinemaId, initialMovieId, onClose, onSaved }) {
  const [form, setForm] = useState({
    movieId: (movies.some((m) => m.id === initialMovieId) ? initialMovieId : movies[0]?.id) || '',
    cinemaId: (cinemas.some((c) => c.id === initialCinemaId) ? initialCinemaId : cinemas[0]?.id) || '',
    roomId: '',
    date: addDays(toIsoDate(new Date()), 1),
    format: '2D',
    basePrice: 75000,
  });
  const [times, setTimes] = useState(['10:00']);
  const [time, setTime] = useState('');
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  const cinemaRooms = rooms.filter((r) => r.cinemaId === form.cinemaId && r.active);
  const roomId = cinemaRooms.some((r) => r.id === form.roomId) ? form.roomId : cinemaRooms[0]?.id || '';

  const addTime = () => {
    if (time && !times.includes(time)) setTimes((t) => [...t, time].sort());
    setTime('');
  };

  const submit = async (e) => {
    e.preventDefault();
    if (!times.length) {
      setError('Thêm ít nhất một giờ chiếu');
      return;
    }
    setError('');
    setSaving(true);
    const failed = [];
    let created = 0;
    for (const t of times) {
      try {
        await adminApi.createShowtime({
          movieId: form.movieId,
          roomId,
          startTime: `${form.date}T${t}:00`,
          basePrice: Number(form.basePrice),
          format: form.format,
        });
        created += 1;
      } catch (err) {
        failed.push(`${t}: ${errorMessage(err)}`);
      }
    }
    setSaving(false);
    if (failed.length) {
      setError(`Đã tạo ${created}/${times.length} suất. Lỗi: ${failed.join('; ')}`);
      if (created) onSaved(null);
      setTimes((ts) => ts.filter((t) => failed.some((f) => f.startsWith(t))));
    } else {
      onSaved(`Đã tạo ${created} suất chiếu ngày ${fullDate(form.date)}`);
    }
  };

  return (
    <Modal
      title="Thêm suất chiếu"
      subtitle="Có thể thêm nhiều giờ chiếu trong cùng một ngày, hệ thống tự chặn trùng giờ trong phòng"
      onClose={onClose}
      footer={(
        <>
          <button type="button" className="a-btn outline" onClick={onClose}>Đóng</button>
          <button type="submit" form="showtime-form" className="a-btn" disabled={saving || !roomId}>
            {saving ? 'Đang tạo...' : `Tạo ${times.length} suất`}
          </button>
        </>
      )}
    >
      <Alert error={error} />
      <form id="showtime-form" className="a-form-grid" onSubmit={submit}>
        <label className="full">Phim
          <select value={form.movieId} onChange={set('movieId')} required>
            {movies.map((m) => <option key={m.id} value={m.id}>{m.title} ({m.duration} phút)</option>)}
          </select>
        </label>
        <label>Rạp
          <select value={form.cinemaId} onChange={set('cinemaId')} required>
            {cinemas.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </select>
        </label>
        <label>Phòng chiếu
          <select value={roomId} onChange={set('roomId')} required>
            {cinemaRooms.map((r) => <option key={r.id} value={r.id}>{r.name} ({r.totalSeats} ghế)</option>)}
          </select>
          {!cinemaRooms.length && <div className="a-hint">Rạp này chưa có phòng nào đang hoạt động</div>}
        </label>
        <label>Ngày chiếu<input type="date" min={toIsoDate(new Date())} value={form.date} onChange={set('date')} required /></label>
        <label>Định dạng
          <select value={form.format} onChange={set('format')}>
            {['2D', '3D', 'IMAX'].map((f) => <option key={f}>{f}</option>)}
          </select>
        </label>
        <label>Giá vé cơ bản (đ)
          <input type="number" min="10000" step="5000" value={form.basePrice} onChange={set('basePrice')} required />
          <div className="a-hint">Ghế VIP và ghế đôi được cộng phụ thu tự động</div>
        </label>
        <div>
          <label>Giờ chiếu</label>
          <div style={{ display: 'flex', gap: 8, marginTop: 6 }}>
            <input type="time" value={time} onChange={(e) => setTime(e.target.value)} />
            <button type="button" className="a-btn outline" onClick={addTime}><Plus size={16} /></button>
          </div>
        </div>
        <div className="full a-chip-input">
          {times.map((t) => (
            <span key={t} className="a-chip">{t}
              <button type="button" onClick={() => setTimes((ts) => ts.filter((x) => x !== t))} aria-label={`Bỏ ${t}`}><X size={14} /></button>
            </span>
          ))}
        </div>
      </form>
    </Modal>
  );
}

export default function Showtimes() {
  const today = toIsoDate(new Date());
  const [params, setParams] = useSearchParams();
  const filter = {
    from: params.get('from') || today,
    to: params.get('to') || addDays(params.get('from') || today, 6),
    movieId: params.get('movieId') || '',
    cinemaId: params.get('cinemaId') || '',
    status: params.has('status') ? params.get('status') : 'SCHEDULED',
  };
  const filterKey = JSON.stringify(filter);
  const { openMovie, openCinema, modal } = useStatsModal();
  const [list, setList] = useState(null);
  const [movies, setMovies] = useState([]);
  const [cinemas, setCinemas] = useState([]);
  const [rooms, setRooms] = useState([]);
  const [creating, setCreating] = useState(params.get('new') === '1');
  const [cancelling, setCancelling] = useState(null);
  const [msg, setMsg] = useState({});

  useEffect(() => {
    adminApi.movies({ size: 100 }).then((p) => setMovies(p.content));
    adminApi.cinemas().then((c) => setCinemas(c.filter((x) => x.active)));
    adminApi.rooms().then(setRooms);
  }, []);

  const load = useCallback(() => {
    const query = Object.fromEntries(Object.entries(JSON.parse(filterKey)).filter(([, v]) => v));
    adminApi.showtimes(query).then(setList).catch((e) => setMsg({ error: errorMessage(e) }));
  }, [filterKey]);

  useEffect(() => { load(); }, [load]);

  const byDay = useMemo(() => {
    const groups = new Map();
    (list || []).forEach((s) => {
      const day = s.startTime.slice(0, 10);
      if (!groups.has(day)) groups.set(day, []);
      groups.get(day).push(s);
    });
    return [...groups.entries()];
  }, [list]);

  const set = (k) => (e) => setParams((p) => {
    const next = new URLSearchParams(p);
    next.set(k, e.target.value);
    return next;
  }, { replace: true });

  const confirmCancel = async () => {
    try {
      await adminApi.cancelShowtime(cancelling.id);
      setMsg({ success: 'Đã hủy suất chiếu' });
      load();
    } catch (e) {
      setMsg({ error: errorMessage(e) });
    }
    setCancelling(null);
  };

  return (
    <>
      <PageHead title="Suất chiếu" />
      <Alert {...msg} />
      <div className="a-card">
        <div className="a-card-head">
          <div>
            <h3>Lịch chiếu</h3>
            <p>{list ? `${list.length} suất trong khoảng đã chọn` : 'Đang tải...'}</p>
          </div>
          <button className="a-btn" onClick={() => setCreating(true)} disabled={!movies.some((m) => m.status !== 'ENDED')}><Plus size={18} /> Thêm suất chiếu</button>
        </div>
        <div className="a-card-body">
          <div className="a-toolbar">
            <input type="date" value={filter.from} onChange={set('from')} />
            <input type="date" value={filter.to} onChange={set('to')} />
            <select value={filter.movieId} onChange={set('movieId')}>
              <option value="">Tất cả phim</option>
              {movies.map((m) => <option key={m.id} value={m.id}>{m.title}</option>)}
            </select>
            <select value={filter.cinemaId} onChange={set('cinemaId')}>
              <option value="">Tất cả rạp</option>
              {cinemas.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
            <select value={filter.status} onChange={set('status')}>
              <option value="">Mọi trạng thái</option>
              <option value="SCHEDULED">Đang bán</option>
              <option value="CANCELLED">Đã hủy</option>
            </select>
          </div>
        </div>
        <div className="a-table-wrap">
          <table className="a-table">
            <thead>
              <tr><th>Giờ chiếu</th><th>Phim</th><th>Rạp / phòng</th><th>Định dạng</th><th className="num">Giá vé</th><th>Trạng thái</th><th /></tr>
            </thead>
            <tbody>
              {byDay.map(([day, items]) => [
                <tr key={day} className="a-day-head"><td colSpan={7}>{fullDate(day)} · {items.length} suất</td></tr>,
                ...items.map((s) => (
                  <tr key={s.id}>
                    <td className="a-strong">{timeOf(s.startTime)} <span className="a-sub">→ {timeOf(s.endTime)}</span></td>
                    <td><button type="button" className="a-link-text" title="Xem doanh thu phim theo rạp" onClick={() => openMovie(s.movieId)}>{s.movieTitle}</button></td>
                    <td>
                      <button type="button" className="a-link-text" title="Xem tỷ trọng phim ở rạp" onClick={() => openCinema(s.cinemaName)}>{s.cinemaName}</button>
                      <div className="a-sub"><Link to={`/admin/cinemas?id=${s.cinemaId}&room=${s.roomId}`} className="a-link-text" title="Xem sơ đồ ghế phòng">{s.roomName}</Link></div>
                    </td>
                    <td><FormatBadge value={s.format} /></td>
                    <td className="num">{money(s.basePrice)}</td>
                    <td><ShowtimeStatusBadge value={s.status} /></td>
                    <td className="num">
                      <div className="a-actions">
                      <Link className="a-act" title="Xem đơn đặt vé của phim" to={`/admin/bookings?keyword=${encodeURIComponent(s.movieTitle)}`}><ReceiptText size={16} /></Link>
                      <button className="a-act danger" title="Hủy suất" disabled={s.status !== 'SCHEDULED' || new Date(s.startTime) < new Date()}
                        onClick={() => setCancelling(s)}><Ban size={16} /></button>
                      </div>
                    </td>
                  </tr>
                )),
              ])}
              {list && !list.length && <tr><td colSpan={7} className="a-empty">Không có suất chiếu nào</td></tr>}
            </tbody>
          </table>
        </div>
      </div>

      {creating && movies.length > 0 && cinemas.length > 0 && rooms.length > 0 && (
        <ShowtimeForm initialCinemaId={filter.cinemaId} initialMovieId={filter.movieId} movies={movies.filter((m) => m.status !== 'ENDED')} cinemas={cinemas} rooms={rooms} onClose={() => { setCreating(false); setParams((p) => { const n = new URLSearchParams(p); n.delete('new'); return n; }, { replace: true }); }}
          onSaved={(text) => { if (text) { setCreating(false); setMsg({ success: text }); } load(); }} />
      )}
      {cancelling && (
        <Modal size="sm" title="Hủy suất chiếu?" onClose={() => setCancelling(null)}
          footer={(
            <>
              <button className="a-btn outline" onClick={() => setCancelling(null)}>Không</button>
              <button className="a-btn danger" onClick={confirmCancel}>Hủy suất</button>
            </>
          )}
        >
          <p style={{ margin: 0, color: 'var(--a-gray-600)' }}>
            Suất <b>{cancelling.movieTitle}</b> lúc {timeOf(cancelling.startTime)} ngày {fullDate(cancelling.startTime)} tại {cancelling.cinemaName}, {cancelling.roomName} sẽ ngừng bán vé.
          </p>
        </Modal>
      )}
      {modal}
    </>
  );
}
