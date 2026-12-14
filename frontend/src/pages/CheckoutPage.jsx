import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { QRCodeSVG } from 'qrcode.react';
import { CheckCircle2, Clock3, Copy, CreditCard, Landmark, QrCode, RefreshCcw, ShieldCheck, Ticket } from 'lucide-react';
import { bookingApi } from '../api/booking';
import { paymentApi, redirectToGateway, ticketQrValue } from '../api/payment';
import { errorMessage } from '../api/client';
import Poster from '../components/Poster';
import { BOOKING_STATUS_TEXT as STATUS_TEXT, REFUND_TEXT, SEAT_TYPE_LABEL, fullDate, money, timeOf } from '../utils/format';

function mmss(seconds) {
  const m = Math.floor(seconds / 60);
  const s = seconds % 60;
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}

export default function CheckoutPage() {
  const { bookingId } = useParams();
  const [search] = useSearchParams();
  const navigate = useNavigate();
  const [booking, setBooking] = useState(null);
  const [left, setLeft] = useState(0);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState('');
  const [transfer, setTransfer] = useState(null);
  const [copied, setCopied] = useState('');
  const lost = search.get('lost') === '1';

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

  useEffect(() => {
    if (!paying) {
      setTransfer(null);
      return;
    }
    paymentApi.latest(bookingId).then((p) => setTransfer(p.transfer || null)).catch(() => null);
  }, [paying, bookingId]);

  const copy = (label, value) => {
    navigator.clipboard?.writeText(String(value)).then(() => {
      setCopied(label);
      setTimeout(() => setCopied(''), 1500);
    }).catch(() => null);
  };

  useEffect(() => {
    if (!paying) return undefined;
    const poll = setInterval(() => load().catch(() => null), 5000);
    return () => clearInterval(poll);
  }, [paying, load]);

  const goToVnpay = async () => {
    if (busy) return;
    setBusy(true);
    setNotice('');
    try {
      const payment = await paymentApi.create(bookingId);
      if (payment.transfer) {
        setTransfer(payment.transfer);
        await load();
        setBusy(false);
        return;
      }
      redirectToGateway(payment);
    } catch (err) {
      setNotice(errorMessage(err));
      await load().catch(() => null);
      setBusy(false);
    }
  };

  const cancel = async () => {
    if (busy) return;
    setBusy(true);
    setNotice('');
    try {
      const b = await bookingApi.cancel(bookingId);
      setBooking(b);
      setLeft(b.secondsLeft);
    } catch (err) {
      setNotice(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  if (error) return <p className="alert error">{error}</p>;
  if (!booking) return <p className="muted">Đang tải...</p>;
  const paid = booking.status === 'PAID';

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
        <h1>{paid ? 'Vé của bạn' : 'Xác nhận đặt vé'}</h1>
        <p>
          Trạng thái: <span className={`status status-${booking.status.toLowerCase()}`}>{STATUS_TEXT[booking.status]}</span>
          {booking.refundStatus && <span className={`status refund-${booking.refundStatus.toLowerCase()}`}>{REFUND_TEXT[booking.refundStatus]}</span>}
        </p>
        {pending && (
          <p className="countdown">
            Ghế được giữ trong <b>{mmss(left)}</b>. Hết thời gian ghế sẽ được mở lại cho người khác.
          </p>
        )}
        {paying && (
          <p className="countdown">
            {transfer ? 'Đang chờ nhận chuyển khoản' : 'Bạn đang thanh toán trên cổng thanh toán'}, còn <b>{mmss(left)}</b>. Trang này tự cập nhật khi có kết quả.
          </p>
        )}
        {paying && transfer && (
          <div className="transfer-box">
            <img className="transfer-qr" src={transfer.qrUrl} alt="Mã QR chuyển khoản" width={220} height={220} />
            <div className="transfer-info">
              <b><QrCode size={16} /> Quét mã bằng app ngân hàng</b>
              <span>Hoặc chuyển khoản thủ công đúng thông tin dưới đây. Ghi đúng nội dung để vé được xác nhận tự động.</span>
              <dl>
                <dt>Ngân hàng</dt><dd>{transfer.bankName}</dd>
                <dt>Số tài khoản</dt>
                <dd>{transfer.accountNumber} <button type="button" className="link-btn" onClick={() => copy('acc', transfer.accountNumber)}><Copy size={13} /> {copied === 'acc' ? 'Đã chép' : 'Chép'}</button></dd>
                {transfer.accountHolder && <><dt>Chủ tài khoản</dt><dd>{transfer.accountHolder}</dd></>}
                <dt>Số tiền</dt><dd className="price">{money(transfer.amount)}</dd>
                <dt>Nội dung</dt>
                <dd><b>{transfer.content}</b> <button type="button" className="link-btn" onClick={() => copy('content', transfer.content)}><Copy size={13} /> {copied === 'content' ? 'Đã chép' : 'Chép'}</button></dd>
              </dl>
            </div>
          </div>
        )}
        {paying && lost && (
          <p className="alert info"><Clock3 size={16} /> Chưa nhận được kết quả từ cổng thanh toán. Nếu bạn đã trả tiền, hệ thống sẽ tự tra cứu và xác nhận vé trong tối đa 5 phút, email vé sẽ gửi tới bạn.</p>
        )}
        {notice && <p className="alert error">{notice}</p>}
        {booking.cancelReason && !counting && <p className="muted">{booking.cancelReason}</p>}
        {booking.refundStatus === 'PENDING' && (
          <p className="alert info"><RefreshCcw size={16} /> Đơn đã được trừ tiền nhưng không xuất vé được, CineTicket đang hoàn {money(booking.totalPrice)} về tài khoản của bạn.</p>
        )}
        {paid && (
          <div className="pay-done">
            <CheckCircle2 size={28} />
            <div>
              <b>Đặt vé thành công</b>
              <span>Mã giao dịch {booking.paymentRef} · {timeOf(booking.paidAt)} {fullDate(booking.paidAt)}</span>
            </div>
          </div>
        )}
        {paid && booking.ticketCode && (
          <div className="ticket-qr">
            <div className="ticket-qr-code"><QRCodeSVG value={ticketQrValue(booking)} size={168} marginSize={1} /></div>
            <div>
              <b>{booking.ticketCode}</b>
              <span>Đưa mã QR này cho nhân viên soát vé. Email vé kèm mã QR đã được gửi tới hộp thư của bạn.</span>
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
          {counting ? (
            <div className="pay-box">
              <div className="pay-gateway">
                <span className="pay-gateway-mark"><Landmark size={22} /></span>
                <div>
                  <b>Thanh toán trực tuyến</b>
                  <span>Chuyển khoản QR ngân hàng, thẻ ATM nội địa, thẻ quốc tế</span>
                </div>
              </div>
              <p className="muted small"><ShieldCheck size={14} /> Bạn sẽ được chuyển sang cổng thanh toán. CineTicket không lưu thông tin thẻ của bạn.</p>
              <div className="actions">
                <button className="btn" disabled={busy} onClick={goToVnpay}>
                  <CreditCard size={16} /> {busy ? 'Đang xử lý...' : paying ? (transfer ? 'Lấy lại mã QR' : 'Tiếp tục thanh toán') : `Thanh toán ${money(booking.totalPrice)}`}
                </button>
                <button className="btn btn-ghost" disabled={busy} onClick={cancel}>{paying ? 'Hủy đơn' : 'Hủy giữ ghế'}</button>
                {pending && <Link className="btn btn-ghost" to={`/booking/${booking.showtimeId}`}>Đổi ghế</Link>}
              </div>
            </div>
          ) : paid ? (
            <>
              <Link className="btn" to="/tickets"><Ticket size={16} /> Vé của tôi</Link>
              <Link className="btn btn-ghost" to={`/movies/${booking.movieId}`}>Về trang phim</Link>
            </>
          ) : (
            <>
              <button className="btn" onClick={() => navigate(`/booking/${booking.showtimeId}`)}>Chọn lại ghế</button>
              <Link className="btn btn-ghost" to="/tickets">Vé của tôi</Link>
            </>
          )}
        </div>
      </section>
    </div>
  );
}
