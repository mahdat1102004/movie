import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { CheckCircle2, CreditCard, Landmark, ShieldCheck, Wallet } from 'lucide-react';
import { bookingApi } from '../api/booking';
import { errorMessage } from '../api/client';
import Poster from '../components/Poster';
import { SEAT_TYPE_LABEL, fullDate, money, timeOf } from '../utils/format';

const METHODS = [
  { code: 'MOMO', label: 'Ví MoMo', icon: Wallet },
  { code: 'VNPAY', label: 'VNPay QR', icon: Landmark },
  { code: 'CARD', label: 'Thẻ ngân hàng', icon: CreditCard },
];

const STATUS_TEXT = {
  PENDING: 'Đang giữ ghế',
  PAYING: 'Đang thanh toán',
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
  const [notice, setNotice] = useState('');
  const [method, setMethod] = useState('MOMO');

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
  const paying = booking?.status === 'PAYING';
  const counting = pending || paying;

  useEffect(() => {
    if (!counting) return undefined;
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
  }, [counting, load]);

  const run = async (action) => {
    if (busy) return;
    setBusy(true);
    setNotice('');
    try {
      const b = await action();
      setBooking(b);
      setLeft(b.secondsLeft);
    } catch (err) {
      setNotice(errorMessage(err));
      await load().catch(() => null);
    } finally {
      setBusy(false);
    }
  };

  const cancel = () => run(() => bookingApi.cancel(bookingId));
  const startPayment = () => run(() => bookingApi.startPayment(bookingId));
  const confirmPayment = () => run(() => bookingApi.confirmPayment(bookingId, `${method}-${Date.now().toString(36).toUpperCase()}`));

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
        <h1>{booking.status === 'PAID' ? 'Vé của bạn' : 'Xác nhận đặt vé'}</h1>
        <p>
          Trạng thái: <span className={`status status-${booking.status.toLowerCase()}`}>{STATUS_TEXT[booking.status]}</span>
        </p>
        {pending && (
          <p className="countdown">
            Ghế được giữ trong <b>{mmss(left)}</b>. Hết thời gian ghế sẽ được mở lại cho người khác.
          </p>
        )}
        {paying && (
          <p className="countdown">
            Hoàn tất thanh toán trong <b>{mmss(left)}</b>. Trong lúc này người khác thấy ghế của bạn là "Đang thanh toán" và không chọn được.
          </p>
        )}
        {notice && <p className="alert error">{notice}</p>}
        {booking.cancelReason && !counting && <p className="muted">{booking.cancelReason}</p>}
        {booking.status === 'PAID' && (
          <div className="pay-done">
            <CheckCircle2 size={28} />
            <div>
              <b>Đặt vé thành công</b>
              <span>Mã giao dịch {booking.paymentRef} · {timeOf(booking.paidAt)} {fullDate(booking.paidAt)}</span>
            </div>
          </div>
        )}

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
              <button className="btn" disabled={busy} onClick={startPayment}><CreditCard size={16} /> Thanh toán</button>
              <button className="btn btn-ghost" disabled={busy} onClick={cancel}>Hủy giữ ghế</button>
              <Link className="btn btn-ghost" to={`/booking/${booking.showtimeId}`}>Đổi ghế</Link>
            </>
          ) : paying ? (
            <div className="pay-box">
              <div className="pay-methods" role="radiogroup" aria-label="Phương thức thanh toán">
                {METHODS.map((m) => (
                  <button key={m.code} type="button" role="radio" aria-checked={method === m.code}
                    className={`pay-method ${method === m.code ? 'on' : ''}`} onClick={() => setMethod(m.code)}>
                    <m.icon size={18} /> {m.label}
                  </button>
                ))}
              </div>
              <p className="muted small"><ShieldCheck size={14} /> Bản demo: không trừ tiền thật, bấm xác nhận để giả lập cổng thanh toán báo thành công.</p>
              <div className="actions">
                <button className="btn" disabled={busy} onClick={confirmPayment}>{busy ? 'Đang xác nhận...' : `Xác nhận thanh toán ${money(booking.totalPrice)}`}</button>
                <button className="btn btn-ghost" disabled={busy} onClick={cancel}>Hủy đơn</button>
              </div>
            </div>
          ) : booking.status === 'PAID' ? (
            <>
              <Link className="btn" to="/profile">Vé của tôi</Link>
              <Link className="btn btn-ghost" to={`/movies/${booking.movieId}`}>Về trang phim</Link>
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
