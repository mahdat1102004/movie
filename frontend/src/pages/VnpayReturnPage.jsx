import { useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { CheckCircle2, CircleX, Clock3, LoaderCircle } from 'lucide-react';
import { paymentApi } from '../api/payment';
import { bookingApi } from '../api/booking';
import { errorMessage } from '../api/client';
import { money } from '../utils/format';

export default function VnpayReturnPage({ provider = 'vnpay' }) {
  const { search } = useLocation();
  const [result, setResult] = useState(null);
  const [booking, setBooking] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    if (provider !== 'sepay') {
      paymentApi.vnpayReturn(search).then(setResult).catch((e) => setError(errorMessage(e)));
      return undefined;
    }
    const params = new URLSearchParams(search);
    let tries = 0;
    let timer;
    const ask = () => paymentApi.sepayReturn(params.get('txnRef'), params.get('result') || 'success').then((r) => {
      setResult(r);
      tries += 1;
      if (r.status === 'PENDING' && tries < 10) timer = setTimeout(ask, 3000);
    }).catch((e) => setError(errorMessage(e)));
    ask();
    return () => clearTimeout(timer);
  }, [search, provider]);

  useEffect(() => {
    if (!result?.bookingId) return undefined;
    let tries = 0;
    let stop = false;
    const tick = () => bookingApi.get(result.bookingId).then((b) => {
      if (stop) return;
      setBooking(b);
      tries += 1;
      const waiting = result.status === 'SUCCESS' && b.status !== 'PAID' && !b.refundStatus;
      if (waiting && tries < 15) setTimeout(tick, 1500);
    }).catch(() => null);
    tick();
    return () => { stop = true; };
  }, [result]);

  if (error) return <div className="card result-card"><CircleX size={42} className="bad" /><h1>Không đọc được kết quả</h1><p>{error}</p><Link className="btn" to="/tickets">Vé của tôi</Link></div>;
  if (!result) return <div className="card result-card"><LoaderCircle size={42} className="spin" /><h1>Đang kiểm tra kết quả thanh toán</h1></div>;
  if (!result.valid) {
    return (
      <div className="card result-card">
        <CircleX size={42} className="bad" />
        <h1>Kết quả không hợp lệ</h1>
        <p>{result.message || 'Chữ ký giao dịch không đúng.'} Nếu bạn đã bị trừ tiền, hệ thống sẽ tự đối soát với cổng thanh toán trong vài phút.</p>
        <Link className="btn" to="/tickets">Vé của tôi</Link>
      </div>
    );
  }

  if (result.status === 'PENDING') {
    return (
      <div className="card result-card">
        <LoaderCircle size={42} className="spin" />
        <h1>Đang chờ cổng thanh toán xác nhận</h1>
        <p>Nếu bạn đã chuyển khoản, vé sẽ được xác nhận trong ít phút và gửi qua email. Bạn có thể đóng trang này.</p>
        <p className="muted small">Mã giao dịch: {result.txnRef}</p>
        <div className="actions center">
          {result.bookingId && <Link className="btn" to={`/checkout/${result.bookingId}`}>Xem đơn</Link>}
          <Link className="btn btn-ghost" to="/tickets">Vé của tôi</Link>
        </div>
      </div>
    );
  }

  const paidOk = result.status === 'SUCCESS';
  const confirmed = booking?.status === 'PAID';
  return (
    <div className="card result-card">
      {paidOk ? (confirmed ? <CheckCircle2 size={42} className="good" /> : booking?.refundStatus ? <Clock3 size={42} className="warn" /> : <LoaderCircle size={42} className="spin" />) : <CircleX size={42} className="bad" />}
      <h1>
        {!paidOk ? 'Thanh toán không thành công'
          : confirmed ? 'Đặt vé thành công'
          : booking?.refundStatus ? 'Đã nhận tiền nhưng không xuất được vé'
          : 'Đã nhận tiền, đang xuất vé'}
      </h1>
      <p>
        {!paidOk ? `${result.message}. Ghế đã được mở lại, bạn có thể chọn lại suất chiếu.`
          : confirmed ? `Vé ${booking.movieTitle} đã được gửi qua email kèm mã QR.`
          : booking?.refundStatus ? `${booking.refundReason || 'Ghế không còn trống'}. CineTicket đang hoàn ${money(booking.totalPrice)} cho bạn.`
          : 'Vui lòng đợi vài giây...'}
      </p>
      <p className="muted small">Mã giao dịch: {result.txnRef}</p>
      <div className="actions center">
        {result.bookingId && <Link className="btn" to={confirmed ? '/tickets' : `/checkout/${result.bookingId}`}>{confirmed ? 'Xem vé' : 'Xem đơn'}</Link>}
        <Link className="btn btn-ghost" to="/">Về trang chủ</Link>
      </div>
    </div>
  );
}
