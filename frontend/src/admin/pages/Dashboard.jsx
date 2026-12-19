import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  ArrowDown, ArrowUp, Building2, CalendarClock, Clapperboard, DoorOpen, Film, ReceiptText, Ticket, Users, Wallet,
} from 'lucide-react';
import { adminApi } from '../../api/admin';
import { errorMessage } from '../../api/client';
import { addDays, money, toIsoDate } from '../../utils/format';
import { AreaChart, BarList, DonutChart } from '../charts';
import { Alert, BookingStatusBadge, PageHead } from '../ui';
import { compactMoney, dateTime } from '../format';
import { useStatsModal } from '../statsModal';
import { useLiveRefresh } from '../useLiveRefresh';

const RANGES = [
  { days: 7, label: '7 ngày' },
  { days: 30, label: '30 ngày' },
  { days: 90, label: '90 ngày' },
];

const STATUS_COLORS = [
  { key: 'paidBookings', label: 'Đã thanh toán', color: '#12b76a' },
  { key: 'pendingBookings', label: 'Đang giữ ghế', color: '#f79009' },
  { key: 'cancelledBookings', label: 'Đã hủy', color: '#f04438' },
  { key: 'expiredBookings', label: 'Hết hạn', color: '#98a2b3' },
];

const num = (v) => Number(v ?? 0).toLocaleString('vi-VN');

const SEAT_LABEL = { NORMAL: 'Ghế thường', VIP: 'Ghế VIP', COUPLE: 'Ghế đôi' };

function Metric({ icon, label, value, full, change, to }) {
  const Icon = icon;
  return (
    <Link to={to} className="a-card a-metric a-metric-link" title={to.includes('/bookings') ? 'Xem danh sách đơn' : 'Xem biểu đồ chi tiết'}>
      <div className="a-metric-icon"><Icon size={24} /></div>
      <div className="a-metric-row">
        <div>
          <div className="a-metric-label">{label}</div>
          <div className="a-metric-value" title={full}>{value}</div>
        </div>
        {change != null && (
          <span className={`a-badge ${change >= 0 ? 'success' : 'error'}`}>
            {change >= 0 ? <ArrowUp size={12} /> : <ArrowDown size={12} />}
            {Math.abs(change).toFixed(1)}%
          </span>
        )}
      </div>
    </Link>
  );
}

function Mini({ icon, label, value, to }) {
  const Icon = icon;
  return (
    <Link to={to} className="a-card a-mini a-mini-link">
      <div className="a-metric-icon"><Icon size={20} /></div>
      <div><b>{value}</b><span>{label}</span></div>
    </Link>
  );
}

export default function Dashboard() {
  const [days, setDays] = useState(30);
  const [stats, setStats] = useState(null);
  const [overview, setOverview] = useState(null);
  const [recent, setRecent] = useState([]);
  const [network, setNetwork] = useState(null);
  const [error, setError] = useState('');
  const { openMovie, openCinema, modal } = useStatsModal();
  const navigate = useNavigate();
  const today = toIsoDate(new Date());
  const tick = useLiveRefresh();

  useEffect(() => {
    const to = new Date();
    const from = new Date();
    from.setDate(to.getDate() - days + 1);
    setError('');
    adminApi.stats(toIsoDate(from), toIsoDate(to)).then(setStats).catch((e) => setError(errorMessage(e)));
  }, [days, tick]);

  useEffect(() => {
    adminApi.overview().then(setOverview).catch((e) => setError(errorMessage(e)));
    adminApi.bookings({ page: 0, size: 6 }).then((p) => setRecent(p.content)).catch(() => null);
    const start = toIsoDate(new Date());
    Promise.all([adminApi.cinemas(), adminApi.rooms(), adminApi.showtimes({ from: start, to: addDays(start, 30), status: 'SCHEDULED' }), adminApi.movies({ size: 200 })])
      .then(([cinemas, rooms, showtimes, movies]) => setNetwork({ cinemas, rooms, showtimes, movies: movies.content }))
      .catch(() => null);
  }, [tick]);

  const movieRows = useMemo(() => {
    if (!stats) return [];
    const extra = (network?.movies ?? [])
      .filter((m) => m.status !== 'ENDED' && !stats.topMovies.some((x) => x.movieId === m.id))
      .map((m) => ({ movieId: m.id, movieTitle: m.title, posterUrl: m.posterUrl, bookings: 0, tickets: 0, revenue: 0 }));
    return [...stats.topMovies, ...extra];
  }, [stats, network]);

  const cinemaRows = useMemo(() => {
    if (!stats) return [];
    const sold = new Map(stats.byCinema.map((c) => [c.name, c]));
    const rows = (network?.cinemas ?? []).filter((c) => c.active || sold.has(c.name)).map((c) => ({
      id: c.id,
      name: c.name,
      revenue: sold.get(c.name)?.revenue ?? 0,
      tickets: sold.get(c.name)?.tickets ?? 0,
      rooms: network.rooms.filter((r) => r.cinemaId === c.id && r.active).length,
      upcoming: network.showtimes.filter((s) => s.cinemaId === c.id).length,
    }));
    stats.byCinema.filter((c) => !rows.some((r) => r.name === c.name)).forEach((c) => rows.push({ ...c, upcoming: null }));
    return rows.sort((a, b) => b.revenue - a.revenue || a.name.localeCompare(b.name));
  }, [stats, network]);
  const seatRows = useMemo(() => {
    const sold = new Map((stats?.bySeatType ?? []).map((t) => [t.name, t]));
    const keys = [...new Set([...Object.keys(SEAT_LABEL), ...sold.keys()])];
    return keys.map((k) => sold.get(k) ?? { name: k, tickets: 0, revenue: 0 }).sort((a, b) => b.tickets - a.tickets);
  }, [stats]);

  const change = stats && stats.previousRevenue > 0
    ? ((stats.revenue - stats.previousRevenue) / stats.previousRevenue) * 100
    : null;
  const totalBookings = stats ? STATUS_COLORS.reduce((s, c) => s + stats[c.key], 0) : 0;

  return (
    <>
      <PageHead title="Tổng quan">
        <div className="a-tabs">
          {RANGES.map((r) => (
            <button key={r.days} className={days === r.days ? 'on' : ''} onClick={() => setDays(r.days)}>{r.label}</button>
          ))}
        </div>
      </PageHead>
      <Alert error={error} />

      <div className="a-grid">
        <div className="a-col-3"><Metric icon={Wallet} label="Doanh thu" value={stats ? compactMoney(stats.revenue) : '...'} full={stats ? money(stats.revenue) : undefined} change={change} to="/admin/analytics?metric=revenue" /></div>
        <div className="a-col-3"><Metric icon={Ticket} label="Vé đã bán" value={stats ? num(stats.ticketsSold) : '...'} to="/admin/analytics?metric=tickets" /></div>
        <div className="a-col-3"><Metric icon={ReceiptText} label="Đơn đã thanh toán" value={stats ? num(stats.paidBookings) : '...'} to="/admin/bookings?status=PAID" /></div>
        <div className="a-col-3"><Metric icon={Users} label="Khách đã mua vé" value={stats ? num(stats.customers) : '...'} to="/admin/analytics?metric=customers" /></div>

        <div className="a-col-3"><Mini icon={Clapperboard} label="Phim đang chiếu" value={overview?.nowShowing ?? '...'} to="/admin/movies?status=NOW_SHOWING" /></div>
        <div className="a-col-3"><Mini icon={CalendarClock} label="Suất chiếu còn lại hôm nay" value={overview?.todayShowtimes ?? '...'} to={`/admin/showtimes?from=${today}&to=${today}`} /></div>
        <div className="a-col-3"><Mini icon={Building2} label="Rạp đang hoạt động" value={overview?.activeCinemas ?? '...'} to="/admin/cinemas" /></div>
        <div className="a-col-3"><Mini icon={DoorOpen} label="Phòng chiếu" value={overview?.activeRooms ?? '...'} to="/admin/cinemas" /></div>

        <div className="a-col-8 a-card">
          <div className="a-card-head">
            <div>
              <h3>Doanh thu theo ngày</h3>
              <p>Tính trên các đơn đã thanh toán, {days} ngày gần nhất</p>
            </div>
            {stats && <span className="a-badge brand">Tổng {money(stats.revenue)}</span>}
          </div>
          <div className="a-card-body">
            {stats ? <AreaChart points={stats.revenueByDay} /> : <div className="a-loading">Đang tải...</div>}
          </div>
        </div>

        <div className="a-col-4 a-card">
          <div className="a-card-head">
            <div>
              <h3>Trạng thái đơn</h3>
              <p>Tất cả đơn tạo trong kỳ</p>
            </div>
          </div>
          <div className="a-card-body a-donut-wrap">
            {stats && (
              <>
                <DonutChart centerLabel="đơn" centerValue={totalBookings}
                  items={STATUS_COLORS.map((c) => ({ label: c.label, value: stats[c.key], color: c.color }))} />
                <div className="a-stat-list">
                  {STATUS_COLORS.map((c) => (
                    <Link key={c.key} to={`/admin/bookings?status=${c.key.replace('Bookings', '').toUpperCase()}`} className="a-stat-link"><span><i style={{ display: 'inline-block', width: 10, height: 10, borderRadius: '50%', background: c.color, marginRight: 6 }} />{c.label}</span><b>{stats[c.key]}</b></Link>
                  ))}
                </div>
              </>
            )}
          </div>
        </div>

        <div className="a-col-8 a-card">
          <div className="a-card-head">
            <div>
              <h3>Thống kê theo phim</h3>
              <p>Xếp theo doanh thu trong kỳ. Bấm vào phim để xem từng rạp qua từng tháng.</p>
            </div>
            <Link to="/admin/movies" className="a-btn outline sm">Quản lý phim</Link>
          </div>
          <div className="a-card-body" style={{ padding: '16px 0 8px' }}>
            <div className="a-table-wrap">
              <table className="a-table">
                <thead>
                  <tr><th>Phim</th><th className="num">Số đơn</th><th className="num">Vé bán</th><th className="num">Doanh thu</th><th style={{ width: '24%' }}>Tỷ trọng</th></tr>
                </thead>
                <tbody>
                  {movieRows.map((m) => (
                    <tr key={m.movieId} className="a-row-click" tabIndex={0} title="Xem doanh thu theo rạp và tháng"
                      onClick={() => openMovie(m.movieId)} onKeyDown={(e) => e.key === 'Enter' && openMovie(m.movieId)}>
                      <td>
                        <div className="a-cell-movie">
                          <div className="a-thumb">{m.posterUrl ? <img src={m.posterUrl} alt="" loading="lazy" decoding="async" /> : <Film size={18} />}</div>
                          <span className="a-strong">{m.movieTitle}</span>
                        </div>
                      </td>
                      <td className="num">{m.bookings}</td>
                      <td className="num">{m.tickets}</td>
                      <td className="num a-strong">{money(m.revenue)}</td>
                      <td>
                        <div className="a-progress">
                          <span style={{ width: `${stats.revenue ? (m.revenue / stats.revenue) * 100 : 0}%` }} />
                        </div>
                      </td>
                    </tr>
                  ))}
                  {stats && !movieRows.length && (
                    <tr><td colSpan={5} className="a-empty">Chưa có vé nào được bán trong kỳ này</td></tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </div>

        <div className="a-col-4 a-card">
          <div className="a-card-head"><div><h3>Doanh thu theo rạp</h3><p>Bấm vào rạp để xem phim nào chiếu và tỷ trọng</p></div></div>
          <div className="a-card-body">
            {cinemaRows.length
              ? <BarList items={cinemaRows} labelOf={(c) => c.name} valueOf={(c) => c.revenue} format={compactMoney}
                onItemClick={(c) => openCinema(c.name)}
                titleOf={(c) => `${money(c.revenue)} · ${c.tickets} vé`} />
              : <div className="a-empty">{stats ? 'Chưa có dữ liệu' : 'Đang tải...'}</div>}
            <h3 style={{ marginTop: 20 }}>Loại ghế đã bán</h3>
            {stats
              ? <BarList items={seatRows} labelOf={(c) => SEAT_LABEL[c.name] || c.name} valueOf={(c) => c.tickets} format={(v) => `${v} vé`} />
              : <div className="a-empty">Chưa có dữ liệu</div>}
          </div>
        </div>

        <div className="a-col-12 a-card">
          <div className="a-card-head">
            <div><h3>Đơn đặt vé mới nhất</h3><p>6 đơn gần đây nhất</p></div>
            <Link to="/admin/bookings" className="a-btn outline sm">Xem tất cả</Link>
          </div>
          <div className="a-card-body" style={{ padding: '16px 0 8px' }}>
            <div className="a-table-wrap">
              <table className="a-table">
                <thead>
                  <tr><th>Mã đơn</th><th>Khách hàng</th><th>Phim</th><th>Suất chiếu</th><th>Ghế</th><th className="num">Tổng tiền</th><th>Trạng thái</th></tr>
                </thead>
                <tbody>
                  {recent.map((b) => (
                    <tr key={b.id} className="a-row-click" tabIndex={0} title="Xem chi tiết đơn"
                      onClick={() => navigate(`/admin/bookings?keyword=${b.id}&open=${b.id}`)}
                      onKeyDown={(e) => e.key === 'Enter' && navigate(`/admin/bookings?keyword=${b.id}&open=${b.id}`)}>
                      <td className="a-mono">{b.id.slice(0, 8).toUpperCase()}</td>
                      <td className="a-strong">{b.userName || <span className="a-sub">{b.userId.slice(0, 8)}</span>}</td>
                      <td>{b.movieTitle}</td>
                      <td>{dateTime(b.startTime)}<div className="a-sub">{b.cinemaName} · {b.roomName}</div></td>
                      <td>{b.seats.join(', ')}</td>
                      <td className="num a-strong">{money(b.totalPrice)}</td>
                      <td><BookingStatusBadge value={b.status} /></td>
                    </tr>
                  ))}
                  {!recent.length && <tr><td colSpan={7} className="a-empty">Chưa có đơn nào</td></tr>}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      </div>
      {modal}
    </>
  );
}
