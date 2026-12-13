import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { bookingApi } from '../api/booking';
import { errorMessage } from '../api/client';
import Poster from '../components/Poster';
import { SEAT_TYPE_LABEL, fullDate, money, timeOf } from '../utils/format';

const STATUS_TEXT = {
  PENDING: 'Đang giữ ghế',
  PAID: 'Đã thanh toán',
  CANCELLED: 'Đã hủy',
  EXPIRED: 'Hết thời gian giữ ghế',
};

function mmss(seconds) {
  const m = Math.floor(seconds / 60);
  const s = seconds % 60;
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}

export default function CheckoutPage() {
  const { bookingId } = useParams();
  const navigate = useNavigate();
  const [booking, setBooking] = useState(null);
  const [left, setLeft] = useState(0);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const load = useCallback(
    () => bookingApi.get(bookingId).then((b) => {
      setBooking(b);
      setLeft(b.secondsLeft);
    }),
    [bookingId]
  );

  useEffect(() => {
    load().catch((err) => setError(errorMessage(err)));
  }, [load]);

  const pending = booking?.status === 'PENDING';

  useEffect(() => {
    if (!pending) return undefined;
    const timer = setInterval(() => {
      setLeft((s) => {
        if (s <= 1) {
          clearInterval(timer);
          load().catch(() => null);
          return 0;
        }
        return s - 1;
      });
    }, 1000);
    return () => clearInterval(timer);
  }, [pending, load]);

  const cancel = async () => {
    setBusy(true);
    try {
      const b = await bookingApi.cancel(bookingId);
      setBooking(b);
      setLeft(0);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  if (error) return <p className="alert error">{error}</p>;
  if (!booking) return <p className="muted">Đang tải...</p>;

  return (
    <div className="booking">
      <aside className="card booking-summary">
        <Poster movie={{ title: booking.movieTitle, posterUrl: booking.moviePosterUrl }} />
        <h2>{booking.movieTitle}</h2>
        <table className="info">
          <tbody>
            <tr><th>Rạp</th><td>{booking.cinemaName}</td></tr>
            <tr><th>Phòng</th><td>{booking.roomName}</td></tr>
            <tr><th>Suất</th><td><b>{timeOf(booking.startTime)}</b> · {fullDate(booking.startTime)}</td></tr>
          </tbody>
        </table>
      </aside>

      <section className="card">
        <h1>Xác nhận đặt vé</h1>
        <p>
          Trạng thái: <span className={`status status-${booking.status.toLowerCase()}`}>{STATUS_TEXT[booking.status]}</span>
        </p>
        {pending && (
          <p className="countdown">
            Ghế được giữ trong <b>{mmss(left)}</b>. Hết thời gian ghế sẽ được mở lại cho người khác.
          </p>
        )}
        {booking.cancelReason && booking.status !== 'PENDING' && <p className="muted">{booking.cancelReason}</p>}

        <table className="seat-table">
          <thead><tr><th>Ghế</th><th>Loại ghế</th><th>Loại vé</th><th className="right">Giá</th></tr></thead>
          <tbody>
            {booking.seats.map((s) => (
              <tr key={s.seatId}>
                <td>{s.seatLabel}</td>
                <td>{SEAT_TYPE_LABEL[s.seatType] || 'Thường'}</td>
                <td>{s.ticketLabel}</td>
                <td className="right">{money(s.price)}</td>
              </tr>
            ))}
          </tbody>
          <tfoot><tr><th colSpan={3}>Tổng cộng</th><th className="right">{money(booking.totalPrice)}</th></tr></tfoot>
        </table>

        <div className="actions">
          {pending ? (
            <>
              <button className="btn" disabled title="Thanh toán sẽ có ở bước tiếp theo">Thanh toán</button>
              <button className="btn btn-ghost" disabled={busy} onClick={cancel}>Hủy giữ ghế</button>
              <Link className="btn btn-ghost" to={`/booking/${booking.showtimeId}`}>Đổi ghế</Link>
            </>
          ) : (
            <>
              <button className="btn" onClick={() => navigate(`/booking/${booking.showtimeId}`)}>Chọn lại ghế</button>
              <Link className="btn btn-ghost" to={`/movies/${booking.movieId}`}>Về trang phim</Link>
            </>
          )}
        </div>
      </section>
    </div>
  );
}
