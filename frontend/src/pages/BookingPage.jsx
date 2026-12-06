import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { catalogApi } from '../api/catalog';
import { bookingApi } from '../api/booking';
import { errorMessage } from '../api/client';
import Poster from '../components/Poster';
import FormatBadge from '../components/FormatBadge';
import SeatMap from '../components/SeatMap';
import { duration, fullDate, money, timeOf } from '../utils/format';
import { Armchair, ArrowLeft, Minus, MonitorPlay, Plus, Sofa, Ticket } from 'lucide-react';

const REFRESH_MS = 15000;
const isCouple = (seat) => seat.seatType === 'COUPLE';

export default function BookingPage() {
  const { showtimeId } = useParams();
  const navigate = useNavigate();
  const [st, setSt] = useState(null);
  const [seatMap, setSeatMap] = useState(null);
  const [selected, setSelected] = useState([]);
  const [counts, setCounts] = useState({});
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
  const chosen = selected.map((id) => seatById[id]).filter(Boolean);
  const max = seatMap?.maxSeatsPerBooking ?? 8;
  const ticketTypes = useMemo(() => {
    const seats = seatMap?.seats ?? [];
    const hasCouple = seats.some(isCouple);
    const hasSingle = seats.some((s) => !isCouple(s));
    return (seatMap?.ticketTypes ?? []).filter((t) => (t.couple ? hasCouple : hasSingle));
  }, [seatMap]);
  const countOf = (code) => counts[code] ?? 0;
  const singleNeed = ticketTypes.filter((t) => !t.couple).reduce((n, t) => n + countOf(t.code), 0);
  const coupleNeed = ticketTypes.filter((t) => t.couple).reduce((n, t) => n + countOf(t.code), 0);
  const ticketCount = singleNeed + coupleNeed;
  const singlePicked = chosen.filter((s) => !isCouple(s)).length;
  const couplePicked = chosen.filter(isCouple).length;
  const vipPicked = chosen.filter((s) => s.seatType === 'VIP').length;
  const total = ticketTypes.reduce((sum, t) => sum + t.price * countOf(t.code), 0) + vipPicked * (seatMap?.vipSurcharge ?? 0);
  const ready = ticketCount > 0 && singlePicked === singleNeed && couplePicked === coupleNeed;

  const changeCount = (type, delta) => {
    setNotice('');
    const next = countOf(type.code) + delta;
    if (next < 0) return;
    if (delta > 0 && ticketCount >= max) {
      setNotice(`Mỗi lần chỉ được mua tối đa ${max} vé.`);
      return;
    }
    const nextCounts = { ...counts, [type.code]: next };
    setCounts(nextCounts);
    const need = ticketTypes.filter((t) => t.couple === type.couple).reduce((n, t) => n + (nextCounts[t.code] ?? 0), 0);
    setSelected((prev) => {
      const sameKind = prev.filter((id) => seatById[id] && isCouple(seatById[id]) === type.couple);
      if (sameKind.length <= need) return prev;
      const drop = new Set(sameKind.slice(need));
      return prev.filter((id) => !drop.has(id));
    });
  };

  const toggle = (seat) => {
    if (seat.status !== 'AVAILABLE') return;
    setNotice('');
    if (selected.includes(seat.id)) {
      setSelected((prev) => prev.filter((id) => id !== seat.id));
      return;
    }
    if (!ticketCount) {
      setNotice('Vui lòng chọn loại vé và số lượng trước khi chọn ghế.');
      return;
    }
    if (isCouple(seat) && couplePicked >= coupleNeed) {
      setNotice(coupleNeed ? `Bạn đã chọn đủ ${coupleNeed} ghế đôi.` : 'Ghế đôi cần vé Người lớn - Đôi, hãy chọn loại vé này trước.');
      return;
    }
    if (!isCouple(seat) && singlePicked >= singleNeed) {
      setNotice(singleNeed ? `Bạn đã chọn đủ ${singleNeed} ghế đơn.` : 'Ghế đơn cần vé đơn, hãy chọn loại vé Người lớn, HSSV hoặc Người cao tuổi.');
      return;
    }
    setSelected((prev) => [...prev, seat.id]);
  };

  const hold = async () => {
    setHolding(true);
    setNotice('');
    try {
      const tickets = Object.fromEntries(Object.entries(counts).filter(([, n]) => n > 0));
      const booking = await bookingApi.hold(showtimeId, selected, tickets);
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

  return (
    <div className="booking">
      <aside className="card booking-summary">
        <Poster movie={{ title: st.movieTitle, posterUrl: st.moviePosterUrl, ageRating: st.movieAgeRating }} />
        <h2>{st.movieTitle}</h2>
        <table className="info">
          <tbody>
            <tr><th>Rạp</th><td>{st.cinemaName}</td></tr>
            <tr><th>Phòng</th><td>{st.roomName} <FormatBadge format={st.format} /></td></tr>
            <tr><th>Suất</th><td><b>{timeOf(st.startTime)}</b> · {fullDate(st.startTime)}</td></tr>
            <tr><th>Thời lượng</th><td>{duration(st.movieDuration)}</td></tr>
          </tbody>
        </table>
        <div className="picked">
          {ticketCount > 0 && (
            <ul className="picked-tickets">
              {ticketTypes.filter((t) => countOf(t.code) > 0).map((t) => (
                <li key={t.code}><span>{countOf(t.code)} x {t.label}</span><b>{money(t.price * countOf(t.code))}</b></li>
              ))}
              {vipPicked > 0 && <li><span>Phụ thu {vipPicked} ghế VIP</span><b>{money(vipPicked * seatMap.vipSurcharge)}</b></li>}
            </ul>
          )}
          <p className="muted small">Ghế đã chọn ({chosen.length}/{ticketCount})</p>
          <p className="picked-seats">{chosen.length ? chosen.map((s) => s.seatLabel).join(', ') : 'Chưa chọn ghế'}</p>
          <p className="picked-total">Tạm tính <b>{money(total)}</b></p>
        </div>
        {notice && <p className="alert error">{notice}</p>}
        <button className="btn btn-yellow btn-block" disabled={!ready || holding || !seatMap.bookable} onClick={hold}>
          {holding ? 'Đang giữ ghế...' : <><Armchair size={18} /> Giữ ghế {seatMap.holdMinutes} phút</>}
        </button>
        <Link to={`/movies/${st.movieId}#lich-chieu`} className="btn btn-outline btn-block"><ArrowLeft size={17} /> Chọn suất khác</Link>
      </aside>

      <section className="card seat-section">
        {!seatMap.bookable && <p className="alert error">Suất chiếu này đã ngừng bán vé.</p>}
        <h1>Chọn loại vé</h1>
        <div className="ticket-types">
          {ticketTypes.map((t) => (
            <div key={t.code} className={`ticket-type ${countOf(t.code) ? 'on' : ''}`}>
              <div className="ticket-type-name">
                {t.couple ? <Sofa size={18} /> : <Ticket size={18} />}
                <div>
                  <b>{t.label}</b>
                  <span>{t.couple ? 'Đôi' : 'Đơn'}</span>
                </div>
              </div>
              <div className="ticket-type-price">{money(t.price)}</div>
              <div className="stepper">
                <button type="button" aria-label={`Bớt vé ${t.label}`} disabled={!countOf(t.code) || !seatMap.bookable}
                  onClick={() => changeCount(t, -1)}><Minus size={16} /></button>
                <span>{countOf(t.code)}</span>
                <button type="button" aria-label={`Thêm vé ${t.label}`} disabled={!seatMap.bookable}
                  onClick={() => changeCount(t, 1)}><Plus size={16} /></button>
              </div>
            </div>
          ))}
        </div>
        {seatMap.vipSurcharge > 0 && <p className="muted small ticket-note">Ghế VIP phụ thu {money(seatMap.vipSurcharge)} mỗi vé đơn. Vé HSSV-U22-GV và Người cao tuổi cần xuất trình giấy tờ khi vào rạp.</p>}

        <h1>Chọn ghế</h1>
        {ticketCount > 0 && (
          <p className="muted small ticket-note">
            Cần chọn {[singleNeed && `${singleNeed} ghế đơn`, coupleNeed && `${coupleNeed} ghế đôi`].filter(Boolean).join(' và ')}
            {' '}(đã chọn {chosen.length}/{ticketCount})
          </p>
        )}
        <div className="screen"><MonitorPlay size={14} /> MÀN HÌNH</div>
        <SeatMap seats={seatMap.seats} columnCount={seatMap.columnCount} selected={selected}
          bookable={seatMap.bookable} onToggle={toggle} />
        <div className="seat-legend">
          <span><i className="seat seat-normal seat-available" /> Ghế thường</span>
          <span><i className="seat seat-vip seat-available" /> Ghế VIP</span>
          <span><i className="seat seat-couple seat-available legend-couple"><Sofa size={12} /></i> Ghế đôi</span>
          <span><i className="seat seat-selected" /> Đang chọn</span>
          <span><i className="seat seat-held" /> Đang được giữ</span>
          <span><i className="seat seat-paying" /> Đang thanh toán</span>
          <span><i className="seat seat-booked" /> Đã bán</span>
        </div>
      </section>
    </div>
  );
}
