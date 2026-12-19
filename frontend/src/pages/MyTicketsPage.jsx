import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { QRCodeSVG } from 'qrcode.react';
import { Armchair, Building2, CalendarClock, Clapperboard, QrCode, RefreshCcw, Ticket, X } from 'lucide-react';
import { bookingApi } from '../api/booking';
import { ticketQrValue } from '../api/payment';
import { errorMessage } from '../api/client';
import Poster from '../components/Poster';
import { BOOKING_STATUS_TEXT as STATUS_TEXT, REFUND_TEXT, fullDate, money, timeOf } from '../utils/format';

const TABS = [
  { key: 'upcoming', label: 'Sắp chiếu' },
  { key: 'waiting', label: 'Chờ thanh toán' },
  { key: 'past', label: 'Đã xem' },
  { key: 'cancelled', label: 'Đã hủy, hoàn tiền' },
];

function groupOf(b, now) {
  if (b.status === 'PAID') return new Date(b.startTime) > now ? 'upcoming' : 'past';
  if (b.status === 'PENDING' || b.status === 'PAYING') return 'waiting';
  if (b.paidAt || b.refundStatus) return 'cancelled';
  return null;
}

export default function MyTicketsPage() {
  const [bookings, setBookings] = useState(null);
  const [error, setError] = useState('');
  const [tab, setTab] = useState('upcoming');
  const [qr, setQr] = useState(null);
  const [cancelling, setCancelling] = useState(null);
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState('');

  const load = useCallback(() => bookingApi.mine().then(setBookings).catch((e) => setError(errorMessage(e))), []);
  useEffect(() => { load(); }, [load]);

  const groups = useMemo(() => {
    const now = new Date();
    const g = { upcoming: [], waiting: [], past: [], cancelled: [] };
    (bookings || []).forEach((b) => {
      const key = groupOf(b, now);
      if (key) g[key].push(b);
    });
    g.upcoming.sort((a, b) => a.startTime.localeCompare(b.startTime));
    return g;
  }, [bookings]);

  useEffect(() => {
    if (!bookings) return;
    if (!groups[tab].length) {
      const first = TABS.find((t) => groups[t.key].length);
      if (first) setTab(first.key);
    }
  }, [bookings]);

  const confirmCancel = async () => {
    setBusy(true);
    setNotice('');
    try {
      await bookingApi.cancel(cancelling.id, reason.trim() || undefined);
      setNotice(`Đã hủy vé ${cancelling.movieTitle}. Tiền sẽ được hoàn về tài khoản đã thanh toán, email xác nhận đã được gửi.`);
      setCancelling(null);
      setReason('');
      await load();
      setTab('cancelled');
    } catch (e) {
      setNotice(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  if (error) return <p className="alert error">{error}</p>;
  if (!bookings) return <p className="muted">Đang tải...</p>;
  const list = groups[tab];

  return (
    <div className="my-tickets">
      <div className="section-head">
        <h1><Ticket size={26} /> Vé của tôi</h1>
      </div>
      <div className="tabs" role="tablist">
        {TABS.map((t) => (
          <button key={t.key} role="tab" aria-selected={tab === t.key} className={tab === t.key ? 'active' : ''} onClick={() => setTab(t.key)}>
            {t.label} <span className="tab-count">{groups[t.key].length}</span>
          </button>
        ))}
      </div>
      {notice && <p className="alert info">{notice}</p>}
      {!list.length && (
        <div className="card empty-tickets">
          <Clapperboard size={36} />
          <p>Chưa có vé nào ở mục này.</p>
          <Link className="btn" to="/#phim">Đặt vé ngay</Link>
        </div>
      )}
      <div className="ticket-list">
        {list.map((b) => (
          <article key={b.id} className={`card ticket-card ${b.status.toLowerCase()}`}>
            <Link to={`/movies/${b.movieId}`} className="ticket-poster"><Poster movie={{ title: b.movieTitle, posterUrl: b.moviePosterUrl }} /></Link>
            <div className="ticket-info">
              <h3>{b.movieTitle}</h3>
              <p><Building2 size={15} /> {b.cinemaName} · {b.roomName}</p>
              <p><CalendarClock size={15} /> <b>{timeOf(b.startTime)}</b> {fullDate(b.startTime)}</p>
              <p><Armchair size={15} /> {b.seats.map((s) => `${s.seatLabel} (${s.ticketLabel})`).join(', ')}</p>
              <p className="ticket-meta">
                <span className={`status status-${b.status.toLowerCase()}`}>{STATUS_TEXT[b.status]}</span>
                {b.refundStatus && <span className={`status refund-${b.refundStatus.toLowerCase()}`}><RefreshCcw size={13} /> {REFUND_TEXT[b.refundStatus]}</span>}
                <b className="price">{money(b.totalPrice)}</b>
              </p>
              {b.refundReason && <p className="muted small">{b.refundReason}</p>}
              <div className="actions">
                {b.status === 'PAID' && b.cancellable && (
                  <button className="btn btn-ghost" onClick={() => { setCancelling(b); setNotice(''); }}>Hủy vé, hoàn tiền</button>
                )}
                {b.status === 'PAID' && !b.cancellable && new Date(b.startTime) > new Date() && (
                  <span className="muted small">Đã quá hạn hủy vé (trước giờ chiếu 30 phút)</span>
                )}
                {(b.status === 'PENDING' || b.status === 'PAYING') && (
                  <Link className="btn" to={`/checkout/${b.id}`}>Tiếp tục thanh toán</Link>
                )}
              </div>
            </div>
            {b.status === 'PAID' && b.ticketCode && (
              <button type="button" className="ticket-qr-mini" onClick={() => setQr(b)} title="Phóng to mã QR">
                <QRCodeSVG value={ticketQrValue(b)} size={96} marginSize={1} />
                <span><QrCode size={13} /> {b.ticketCode}</span>
              </button>
            )}
          </article>
        ))}
      </div>

      {qr && (
        <div className="modal-back" onMouseDown={(e) => e.target === e.currentTarget && setQr(null)}>
          <div className="modal-box qr-modal" role="dialog" aria-modal="true">
            <button className="modal-close" onClick={() => setQr(null)} aria-label="Đóng"><X size={18} /></button>
            <h2>{qr.movieTitle}</h2>
            <p className="muted">{timeOf(qr.startTime)} {fullDate(qr.startTime)} · {qr.cinemaName} · {qr.roomName}</p>
            <div className="qr-big"><QRCodeSVG value={ticketQrValue(qr)} size={260} marginSize={2} /></div>
            <b className="qr-code-text">{qr.ticketCode}</b>
            <p className="muted small">Ghế {qr.seats.map((s) => s.seatLabel).join(', ')}</p>
          </div>
        </div>
      )}

      {cancelling && (
        <div className="modal-back" onMouseDown={(e) => e.target === e.currentTarget && !busy && setCancelling(null)}>
          <div className="modal-box" role="dialog" aria-modal="true">
            <button className="modal-close" onClick={() => setCancelling(null)} disabled={busy} aria-label="Đóng"><X size={18} /></button>
            <h2>Hủy vé {cancelling.movieTitle}?</h2>
            <p>Suất {timeOf(cancelling.startTime)} {fullDate(cancelling.startTime)}, ghế {cancelling.seats.map((s) => s.seatLabel).join(', ')}.</p>
            <p>CineTicket sẽ hoàn <b className="price">{money(cancelling.totalPrice)}</b> về tài khoản đã thanh toán. Ghế sẽ được mở bán lại ngay.</p>
            <label className="field">
              <span>Lý do (không bắt buộc)</span>
              <input maxLength={200} value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Ví dụ: bận việc đột xuất" />
            </label>
            <div className="actions">
              <button className="btn" disabled={busy} onClick={confirmCancel}>{busy ? 'Đang hủy...' : 'Xác nhận hủy vé'}</button>
              <button className="btn btn-ghost" disabled={busy} onClick={() => setCancelling(null)}>Giữ vé</button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
