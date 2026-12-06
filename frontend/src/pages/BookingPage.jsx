import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { catalogApi } from '../api/catalog';
import { bookingApi } from '../api/booking';
import { errorMessage } from '../api/client';
import Poster from '../components/Poster';
import { duration, fullDate, money, timeOf } from '../utils/format';

const REFRESH_MS = 15000;

export default function BookingPage() {
  const { showtimeId } = useParams();
  const navigate = useNavigate();
  const [st, setSt] = useState(null);
  const [seatMap, setSeatMap] = useState(null);
  const [selected, setSelected] = useState([]);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [holding, setHolding] = useState(false);

  const loadSeats = useCallback(
    () => bookingApi.seatMap(showtimeId).then((m) => {
      setSeatMap(m);
      const free = new Set(m.seats.filter((s) => s.status === 'AVAILABLE').map((s) => s.id));
      setSelected((prev) => {
        const kept = prev.filter((id) => free.has(id));
        if (kept.length < prev.length) setNotice('Một số ghế bạn chọn vừa có người khác giữ, đã bỏ chọn.');
        return kept;
      });
    }),
    [showtimeId]
  );

  useEffect(() => {
    catalogApi.showtime(showtimeId).then(setSt).catch((err) => setError(errorMessage(err)));
    loadSeats().catch((err) => setError(errorMessage(err)));
    const timer = setInterval(() => loadSeats().catch(() => null), REFRESH_MS);
    return () => clearInterval(timer);
  }, [showtimeId, loadSeats]);

  const seatById = useMemo(
    () => Object.fromEntries((seatMap?.seats ?? []).map((s) => [s.id, s])),
    [seatMap]
  );
  const rows = useMemo(() => {
    const byRow = new Map();
    for (const s of seatMap?.seats ?? []) {
      if (!byRow.has(s.gridRow)) byRow.set(s.gridRow, { name: s.rowName, seats: [] });
      byRow.get(s.gridRow).seats.push(s);
    }
    return [...byRow.entries()].sort((a, b) => a[0] - b[0]).map(([, r]) => r);
  }, [seatMap]);

  const chosen = selected.map((id) => seatById[id]).filter(Boolean);
  const total = chosen.reduce((sum, s) => sum + s.price, 0);
  const max = seatMap?.maxSeatsPerBooking ?? 8;

  const toggle = (seat) => {
    if (seat.status !== 'AVAILABLE') return;
    setNotice('');
    setSelected((prev) => {
      if (prev.includes(seat.id)) return prev.filter((id) => id !== seat.id);
      if (prev.length >= max) {
        setNotice(`Mỗi lần chỉ được chọn tối đa ${max} ghế.`);
        return prev;
      }
      return [...prev, seat.id];
    });
  };

  const hold = async () => {
    setHolding(true);
    setNotice('');
    try {
      const booking = await bookingApi.hold(showtimeId, selected);
      navigate(`/checkout/${booking.id}`);
    } catch (err) {
      setNotice(errorMessage(err));
      loadSeats().catch(() => null);
    } finally {
      setHolding(false);
    }
  };

  if (error) return <p className="alert error">{error}</p>;
  if (!st || !seatMap) return <p className="muted">Đang tải...</p>;

  const vipSeat = seatMap.seats.find((s) => s.seatType === 'VIP');
  const normalSeat = seatMap.seats.find((s) => s.seatType !== 'VIP');

  return (
    <div className="booking">
      <aside className="card booking-summary">
        <Poster movie={{ title: st.movieTitle, posterUrl: st.moviePosterUrl, ageRating: st.movieAgeRating }} />
        <h2>{st.movieTitle}</h2>
        <table className="info">
          <tbody>
            <tr><th>Rạp</th><td>{st.cinemaName}</td></tr>
            <tr><th>Phòng</th><td>{st.roomName}</td></tr>
            <tr><th>Suất</th><td><b>{timeOf(st.startTime)}</b> · {fullDate(st.startTime)}</td></tr>
            <tr><th>Thời lượng</th><td>{duration(st.movieDuration)}</td></tr>
            {normalSeat && <tr><th>Ghế thường</th><td>{money(normalSeat.price)}</td></tr>}
            {vipSeat && <tr><th>Ghế VIP</th><td>{money(vipSeat.price)}</td></tr>}
          </tbody>
        </table>
        <div className="picked">
          <p className="muted small">Ghế đã chọn ({chosen.length}/{max})</p>
          <p className="picked-seats">{chosen.length ? chosen.map((s) => s.seatLabel).join(', ') : 'Chưa chọn ghế'}</p>
          <p className="picked-total">Tạm tính <b>{money(total)}</b></p>
        </div>
        {notice && <p className="alert error">{notice}</p>}
        <button className="btn btn-block" disabled={!chosen.length || holding || !seatMap.bookable} onClick={hold}>
          {holding ? 'Đang giữ ghế...' : `Giữ ghế ${seatMap.holdMinutes} phút`}
        </button>
        <Link to={`/movies/${st.movieId}`} className="btn btn-ghost btn-block">← Chọn suất khác</Link>
      </aside>

      <section className="card seat-section">
        <h1>Chọn ghế</h1>
        {!seatMap.bookable && <p className="alert error">Suất chiếu này đã ngừng bán vé.</p>}
        <div className="screen">MÀN HÌNH</div>
        <div className="seat-map">
          {rows.map((row) => (
            <div className="seat-row" key={row.name}>
              <span className="row-label">{row.name}</span>
              {row.seats.map((s) => {
                const isSelected = selected.includes(s.id);
                const cls = ['seat', s.seatType === 'VIP' ? 'seat-vip' : '',
                  isSelected ? 'seat-selected' : `seat-${s.status.toLowerCase()}`].join(' ');
                return (
                  <button
                    key={s.id}
                    className={cls}
                    title={`${s.seatLabel} · ${money(s.price)}`}
                    disabled={s.status !== 'AVAILABLE' || !seatMap.bookable}
                    onClick={() => toggle(s)}
                  >
                    {s.seatLabel.slice(row.name.length)}
                  </button>
                );
              })}
              <span className="row-label">{row.name}</span>
            </div>
          ))}
        </div>
        <div className="seat-legend">
          <span><i className="seat seat-available" /> Ghế trống</span>
          <span><i className="seat seat-vip seat-available" /> Ghế VIP</span>
          <span><i className="seat seat-selected" /> Đang chọn</span>
          <span><i className="seat seat-held" /> Người khác đang giữ</span>
          <span><i className="seat seat-booked" /> Đã bán</span>
        </div>
      </section>
    </div>
  );
}
