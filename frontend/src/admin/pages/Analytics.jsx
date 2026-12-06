import { useEffect, useMemo, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  ArrowDown, ArrowLeft, ArrowUp, ArrowUpDown, Armchair, ChartLine, ChevronRight, Flame, Lightbulb, Repeat2, Snowflake,
  Ticket, TrendingDown, TrendingUp, UserPlus, Wallet,
} from 'lucide-react';
import { adminApi } from '../../api/admin';
import { errorMessage } from '../../api/client';
import { money, toIsoDate } from '../../utils/format';
import { BarChart, DonutChart, LineChart, Sparkline } from '../charts';
import { Alert, PageHead } from '../ui';
import { compactMoney } from '../format';
import { useLiveRefresh } from '../useLiveRefresh';

const PRESETS = [
  { days: 30, label: '30 ngày' },
  { days: 60, label: '60 ngày' },
  { days: 90, label: '90 ngày' },
];
const SLOTS = [
  { key: 'morning', label: 'Sáng', hint: 'T2 - T6, trước 12h' },
  { key: 'afternoon', label: 'Chiều', hint: 'T2 - T6, 12h - 17h' },
  { key: 'evening', label: 'Tối', hint: 'T2 - T6, từ 17h' },
  { key: 'weekend', label: 'Cuối tuần', hint: 'T7 và CN, cả ngày' },
];
const SLOT_LABEL = Object.fromEntries(SLOTS.map((s) => [s.key, s.label]));
const MIX_COLORS = { ADULT: '#465fff', STUDENT: '#12b76a', SENIOR: '#f79009', COUPLE: '#ee46bc' };
const PALETTE = ['#465fff', '#12b76a', '#f79009', '#ee46bc', '#0ba5ec', '#7a5af8', '#f04438', '#16b364', '#fb6514', '#667085'];
const HIGH = 0.6;
const LOW = 0.25;
const TREND = 0.15;
const COMPARE_DAYS = 56;

const pct = (v) => (v == null || Number.isNaN(v) ? '-' : `${(v * 100).toFixed(1)}%`);
const num = (v) => Math.round(v ?? 0).toLocaleString('vi-VN');
const growthOf = (now, before) => (before > 0 ? (now - before) / before : null);
const sum = (list, f) => list.reduce((n, x) => n + f(x), 0);
const occOf = (list) => {
  const seats = sum(list, (x) => x.seats);
  return seats ? sum(list, (x) => x.tickets) / seats : null;
};
const shortTitle = (t) => (t.length > 14 ? `${t.slice(0, 13)}…` : t);

function shift(iso, days) {
  const d = new Date(`${iso}T00:00:00`);
  d.setDate(d.getDate() + days);
  return toIsoDate(d);
}

function daysBetween(a, b) {
  return Math.round((new Date(`${b}T00:00:00`) - new Date(`${a}T00:00:00`)) / 86400000);
}

function weekOf(iso) {
  const d = new Date(`${iso}T00:00:00`);
  d.setDate(d.getDate() - ((d.getDay() + 6) % 7));
  return toIsoDate(d);
}

function dayList(from, to) {
  const out = [];
  for (let d = from; d <= to; d = shift(d, 1)) out.push(d);
  return out;
}

function weekList(from, to) {
  const out = [];
  for (let w = weekOf(from); w <= to; w = shift(w, 7)) out.push(w);
  return out;
}

const ddmm = (iso) => `${iso.slice(8, 10)}/${iso.slice(5, 7)}`;
const weekLabel = (iso, long) => (long ? `Tuần ${ddmm(iso)} - ${ddmm(shift(iso, 6))}` : ddmm(iso));
const monthLabel = (ym) => `T${Number(ym.slice(5, 7))}/${ym.slice(2, 4)}`;

function slotOf(startTime) {
  const day = new Date(`${startTime.slice(0, 10)}T00:00:00`).getDay();
  if (day === 0 || day === 6) return 'weekend';
  const hour = Number(startTime.slice(11, 13));
  if (hour < 12) return 'morning';
  if (hour < 17) return 'afternoon';
  return 'evening';
}

function heatColor(v) {
  if (v == null) return { background: '#f2f4f7', color: '#98a2b3' };
  const a = Math.min(1, Math.max(0.08, v));
  return { background: `rgba(70, 95, 255, ${a.toFixed(2)})`, color: a > 0.5 ? '#fff' : '#1d2939' };
}

function buildRows(capacity, sales) {
  const now = new Date();
  const sold = Object.fromEntries(sales.showtimes.map((s) => [s.showtimeId, s]));
  return capacity
    .filter((c) => new Date(c.startTime) <= now)
    .map((c) => ({
      ...c,
      day: c.startTime.slice(0, 10),
      week: weekOf(c.startTime.slice(0, 10)),
      slot: slotOf(c.startTime),
      tickets: sold[c.showtimeId]?.tickets ?? 0,
      revenue: sold[c.showtimeId]?.revenue ?? 0,
    }));
}

function weeklySeries(rows, weeks, value) {
  const by = new Map();
  rows.forEach((r) => by.set(r.week, [...(by.get(r.week) ?? []), r]));
  return weeks.map((w) => (by.has(w) ? value(by.get(w)) : null));
}

function trendOf(rows, from, to) {
  const lastWeek = weekOf(shift(to, -6));
  const prevWeek = shift(lastWeek, -7);
  const first = rows.reduce((m, r) => (r.day < m ? r.day : m), '9999');
  const last = rows.reduce((m, r) => (r.day > m ? r.day : m), '');
  const w1 = sum(rows.filter((r) => r.week === lastWeek), (x) => x.tickets);
  const w0 = sum(rows.filter((r) => r.week === prevWeek), (x) => x.tickets);
  const change = growthOf(w1, w0);
  if (last < shift(to, -6)) return { key: 'ended', label: 'Đã hết suất', tone: '', change: null };
  if (daysBetween(first, to) < 14 && first > from) return { key: 'new', label: 'Mới ra mắt', tone: 'brand', change };
  if (change != null && change >= TREND) return { key: 'hot', label: 'Đang hot', tone: 'success', change };
  if (change != null && change <= -TREND) return { key: 'cool', label: 'Hạ nhiệt', tone: 'warning', change };
  return { key: 'stable', label: 'Ổn định', tone: 'info', change };
}

function adviceOf(m) {
  if (m.trend.key === 'ended') return { text: 'Đã hết suất', tone: '' };
  if (m.occupancy >= HIGH || (m.trend.key === 'hot' && m.occupancy >= 0.45)) return { text: 'Nên tăng suất', tone: 'success' };
  if ((m.occupancy < LOW && m.showtimes >= 10) || (m.trend.key === 'cool' && m.occupancy < 0.3)) return { text: 'Nên giảm suất', tone: 'error' };
  return { text: 'Giữ nguyên', tone: 'info' };
}

function Growth({ value }) {
  if (value == null) return <span className="a-sub">-</span>;
  const up = value >= 0;
  return (
    <span className={`a-badge ${up ? 'success' : 'error'}`}>
      {up ? <ArrowUp size={12} /> : <ArrowDown size={12} />}{Math.abs(value * 100).toFixed(1)}%
    </span>
  );
}

function TrendBadge({ trend }) {
  const Icon = trend.key === 'hot' ? Flame : trend.key === 'cool' ? Snowflake : null;
  return <span className={`a-badge ${trend.tone}`}>{Icon && <Icon size={12} />}{trend.label}</span>;
}

function Kpi({ icon, label, value, change, sub, active, onClick }) {
  const Icon = icon;
  return (
    <button type="button" className={`a-card a-metric a-click ${active ? 'on' : ''}`} onClick={onClick}
      style={{ textAlign: 'left', width: '100%', font: 'inherit' }}>
      <div className="a-metric-icon"><Icon size={24} /></div>
      <div className="a-metric-row">
        <div>
          <div className="a-metric-label">{label}</div>
          <div className="a-metric-value">{value}</div>
        </div>
        {change !== undefined && <Growth value={change} />}
      </div>
      {sub && <div className="a-sub" style={{ marginTop: 6 }}>{sub}</div>}
      <div className="a-kpi-foot"><ChartLine size={14} /> {active ? 'Đang xem biểu đồ, bấm lần nữa để ẩn' : 'Bấm để xem biểu đồ'}</div>
    </button>
  );
}

function Stat({ label, value, sub }) {
  return (
    <div className="a-card a-metric">
      <div className="a-metric-label">{label}</div>
      <div className="a-metric-value">{value}</div>
      {sub && <div className="a-sub" style={{ marginTop: 6 }}>{sub}</div>}
    </div>
  );
}

function Card({ title, sub, right, children, flush }) {
  return (
    <div className="a-card">
      <div className="a-card-head">
        <div><h3>{title}</h3>{sub && <p>{sub}</p>}</div>
        {right}
      </div>
      <div className="a-card-body" style={flush ? { padding: '16px 0 8px' } : undefined}>{children}</div>
    </div>
  );
}

function RegistrationChart({ months, mode }) {
  const byMonth = Object.fromEntries(months.map((m) => [m.month, m.registrations]));
  const items = months.map((m, i) => {
    const [y, mo] = m.month.split('-');
    const base = mode === 'mom' ? months[i - 1]?.registrations : byMonth[`${Number(y) - 1}-${mo}`];
    const g = growthOf(m.registrations, base ?? 0);
    const running = i === months.length - 1;
    const note = running ? 'Tháng đang chạy, chưa đủ để so'
      : g == null ? (mode === 'mom' ? 'Chưa có tháng trước để so' : 'Chưa có dữ liệu cùng kỳ năm trước')
        : `${g >= 0 ? 'Tăng' : 'Giảm'} ${Math.abs(g * 100).toFixed(1)}% ${mode === 'mom' ? 'so với tháng trước' : 'so với cùng kỳ năm trước'}`;
    return { key: m.month, label: monthLabel(m.month), title: `Tháng ${Number(mo)}/${y}`, value: m.registrations, note };
  });
  return <BarChart items={items} format={(v, full) => (full ? `${num(v)} khách mới` : num(v))} detail={(it) => it.note} />;
}

function ShowtimeTable({ rows, onMovie, showCinema = true, showMovie = true, limit = 40 }) {
  const list = [...rows].sort((a, b) => b.startTime.localeCompare(a.startTime)).slice(0, limit);
  return (
    <div className="a-table-wrap">
      <table className="a-table">
        <thead>
          <tr>
            <th>Suất chiếu</th>
            {showMovie && <th>Phim</th>}
            {showCinema && <th>Rạp / phòng</th>}
            <th className="num">Vé / ghế</th>
            <th className="num">Lấp đầy</th>
            <th className="num">Doanh thu</th>
          </tr>
        </thead>
        <tbody>
          {list.map((r) => (
            <tr key={r.showtimeId} className={onMovie ? 'a-row-click' : ''} onClick={() => onMovie?.(r.movieId)}>
              <td className="a-strong">{r.startTime.slice(11, 16)} <span className="a-sub">{ddmm(r.day)} · {SLOT_LABEL[r.slot]}</span></td>
              {showMovie && <td>{r.movieTitle}</td>}
              {showCinema && <td>{r.cinemaName}<div className="a-sub">{r.roomName}</div></td>}
              <td className="num">{r.tickets} / {r.seats}</td>
              <td className="num">
                <div className="a-occ"><div className="a-progress"><span style={{ width: `${(r.tickets / r.seats) * 100}%` }} /></div>{pct(r.tickets / r.seats)}</div>
              </td>
              <td className="num a-strong">{money(r.revenue)}</td>
            </tr>
          ))}
          {!list.length && <tr><td colSpan={6} className="a-empty">Không có suất nào trong khoảng này</td></tr>}
        </tbody>
      </table>
      {rows.length > limit && <div className="a-hint" style={{ padding: '0 24px' }}>Hiện {limit} suất gần nhất trên tổng {rows.length} suất</div>}
    </div>
  );
}

function MovieDetail({ movie, rows, days, weeks, cinemaNames, go }) {
  const list = rows.filter((r) => r.movieId === movie.movieId);
  const [unit, setUnit] = useState('week');
  const buckets = unit === 'day'
    ? days.map((d) => [d, `Ngày ${ddmm(d)}`, list.filter((r) => r.day === d)])
    : weeks.map((w) => [w, weekLabel(w, true), list.filter((r) => r.week === w)]);
  const items = buckets.map(([key, title, l]) => ({
    key, label: ddmm(key), title, value: sum(l, (x) => x.tickets), revenue: sum(l, (x) => x.revenue), shows: l.length, occ: occOf(l),
  }));
  const cinemas = [...new Set(list.map((r) => r.cinemaName))].sort().map((name) => {
    const c = list.filter((r) => r.cinemaName === name);
    return { key: name, label: name.replace('CineTicket ', ''), title: name, value: occOf(c) ?? 0, shows: c.length, tickets: sum(c, (x) => x.tickets) };
  });
  cinemaNames.filter((name) => !cinemas.some((c) => c.key === name)).forEach((name) => cinemas.push({
    key: name, label: name.replace('CineTicket ', '') || name, title: name, value: 0, shows: 0, tickets: 0,
  }));
  const slots = SLOTS.map((s) => {
    const c = list.filter((r) => r.slot === s.key);
    return { key: s.key, label: s.label, title: `${s.label} (${s.hint})`, value: occOf(c) ?? 0, shows: c.length, tickets: sum(c, (x) => x.tickets) };
  });
  const change = movie.trend.change;

  return (
    <div className="a-grid">
      <div className="a-col-3"><Stat label="Xu hướng" value={<TrendBadge trend={movie.trend} />} sub={`Tuần gần nhất so với tuần trước: ${change == null ? '-' : `${change >= 0 ? '+' : ''}${(change * 100).toFixed(1)}%`}`} /></div>
      <div className="a-col-3"><Stat label="Vé bán" value={num(movie.tickets)} sub={`${movie.showtimes} suất, trung bình ${num(movie.showtimes ? movie.tickets / movie.showtimes : 0)} vé mỗi suất`} /></div>
      <div className="a-col-3"><Stat label="Doanh thu" value={compactMoney(movie.revenue)} sub={money(movie.revenue)} /></div>
      <div className="a-col-3"><Stat label="Lấp đầy ghế" value={pct(movie.occupancy)} sub={<span className={`a-badge ${movie.advice.tone}`}>{movie.advice.text}</span>} /></div>

      <div className="a-col-12">
        <Card title="Vé bán theo thời gian" sub="Rê chuột vào cột để xem số vé, doanh thu, số suất và lấp đầy"
          right={(
            <div className="a-tabs">
              <button className={unit === 'week' ? 'on' : ''} onClick={() => setUnit('week')}>Theo tuần</button>
              <button className={unit === 'day' ? 'on' : ''} onClick={() => setUnit('day')}>Theo ngày</button>
            </div>
          )}>
          <BarChart items={items} color={movie.color} format={(v, full) => (full ? `${num(v)} vé` : num(v))}
            detail={(it) => `${money(it.revenue)} · ${it.shows} suất · lấp đầy ${pct(it.occ)}`} />
        </Card>
      </div>
      <div className="a-col-6">
        <Card title="Lấp đầy theo rạp" sub="Bấm vào cột để mở phân tích của rạp">
          <BarChart items={cinemas} height={220} format={(v) => pct(v)} onBarClick={(it) => go({ view: 'cinema', name: it.key })}
            detail={(it) => `${num(it.tickets)} vé · ${it.shows} suất`} />
        </Card>
      </div>
      <div className="a-col-6">
        <Card title="Lấp đầy theo khung giờ" sub="Khung nào kín thì nên dồn suất vào khung đó">
          <BarChart items={slots} height={220} format={(v) => pct(v)} color="#12b76a"
            detail={(it) => `${num(it.tickets)} vé · ${it.shows} suất`} />
        </Card>
      </div>
      <div className="a-col-12">
        <Card title="Các suất chiếu" sub="Suất mới nhất ở trên" flush>
          <ShowtimeTable rows={list} showMovie={false} />
        </Card>
      </div>
    </div>
  );
}

function CinemaDetail({ name, rows, weeks, movies, go }) {
  const list = rows.filter((r) => r.cinemaName === name);
  const colorOf = (id) => movies.find((m) => m.movieId === id)?.color ?? '#667085';
  const byMovie = [...new Set(list.map((r) => r.movieId))].map((id) => {
    const c = list.filter((r) => r.movieId === id);
    return { key: id, label: shortTitle(c[0].movieTitle), title: c[0].movieTitle, value: sum(c, (x) => x.revenue), occ: occOf(c), shows: c.length, color: colorOf(id) };
  }).sort((a, b) => b.value - a.value);

  return (
    <div className="a-grid">
      <div className="a-col-3"><Stat label="Suất đã chiếu" value={num(list.length)} /></div>
      <div className="a-col-3"><Stat label="Vé bán" value={num(sum(list, (x) => x.tickets))} /></div>
      <div className="a-col-3"><Stat label="Doanh thu" value={compactMoney(sum(list, (x) => x.revenue))} sub={money(sum(list, (x) => x.revenue))} /></div>
      <div className="a-col-3"><Stat label="Lấp đầy" value={pct(occOf(list))} sub={`Toàn chuỗi ${pct(occOf(rows))}`} /></div>
      <div className="a-col-12">
        <Card title="Lấp đầy theo tuần" sub="So với mức chung của cả chuỗi rạp, rê chuột để xem số từng tuần">
          <LineChart labels={weeks} labelOf={weekLabel} format={(v) => pct(v)}
            series={[
              { key: 'mine', label: name, color: '#465fff', values: weeklySeries(list, weeks, occOf) },
              { key: 'all', label: 'Toàn chuỗi', color: '#98a2b3', values: weeklySeries(rows, weeks, occOf) },
            ]} />
        </Card>
      </div>
      <div className="a-col-12">
        <Card title="Lấp đầy theo khung giờ" sub="Bấm vào ô để xem từng suất">
          <div className="a-slot-row">
            {SLOTS.map((s) => {
              const c = list.filter((r) => r.slot === s.key);
              return (
                <button key={s.key} type="button" className="a-slot a-click" onClick={() => go({ view: 'cell', name, slot: s.key })}>
                  <span>{s.label} · {s.hint}</span>
                  <b>{pct(occOf(c))}</b>
                  <small>{c.length} suất · {compactMoney(c.length ? sum(c, (x) => x.revenue) / c.length : 0)} mỗi suất</small>
                </button>
              );
            })}
          </div>
        </Card>
      </div>
      <div className="a-col-12">
        <Card title="Doanh thu theo phim tại rạp" sub="Bấm vào cột để xem phân tích của phim">
          <BarChart items={byMovie} format={(v, full) => (full ? money(v) : compactMoney(v))} onBarClick={(it) => go({ view: 'movie', id: it.key })}
            detail={(it) => `Lấp đầy ${pct(it.occ)} · ${it.shows} suất`} />
        </Card>
      </div>
    </div>
  );
}

function CellDetail({ name, slot, rows, movies, go }) {
  const list = rows.filter((r) => r.cinemaName === name && r.slot === slot);
  const all = rows.filter((r) => r.slot === slot);
  const byMovie = [...new Set(list.map((r) => r.movieId))].map((id) => {
    const c = list.filter((r) => r.movieId === id);
    return { key: id, label: shortTitle(c[0].movieTitle), title: c[0].movieTitle, value: occOf(c) ?? 0, shows: c.length, color: movies.find((m) => m.movieId === id)?.color };
  }).sort((a, b) => b.value - a.value);
  const occ = occOf(list);
  const tip = occ == null ? 'Chưa có suất nào ở khung này.' : occ >= HIGH
    ? 'Khung này gần kín ghế, có thể tăng giá vé hoặc thêm suất.'
    : occ < 0.3 ? 'Khung này vắng, nên giảm suất hoặc giảm giá để kéo khách.' : 'Khung này ở mức trung bình, giữ nguyên số suất.';

  return (
    <div className="a-grid">
      <div className="a-col-4"><Stat label="Lấp đầy" value={pct(occ)} sub={`Cùng khung ở cả chuỗi: ${pct(occOf(all))}`} /></div>
      <div className="a-col-4"><Stat label="Doanh thu mỗi suất" value={compactMoney(list.length ? sum(list, (x) => x.revenue) / list.length : 0)} sub={`${list.length} suất`} /></div>
      <div className="a-col-4"><Stat label="Gợi ý" value={<span style={{ fontSize: 15, fontWeight: 500 }}>{tip}</span>} /></div>
      <div className="a-col-12">
        <Card title="Phim nào kéo khách ở khung này" sub="Bấm vào cột để xem phân tích của phim">
          <BarChart items={byMovie} height={220} format={(v) => pct(v)} onBarClick={(it) => go({ view: 'movie', id: it.key })}
            detail={(it) => `${it.shows} suất`} />
        </Card>
      </div>
      <div className="a-col-12">
        <Card title="Từng suất chiếu" sub="Bấm vào dòng để xem phân tích của phim" flush>
          <ShowtimeTable rows={list} showCinema={false} onMovie={(id) => go({ view: 'movie', id })} />
        </Card>
      </div>
    </div>
  );
}

export default function Analytics() {
  const today = toIsoDate(new Date());
  const [params, setParams] = useSearchParams();
  const [range, setRange] = useState({ from: shift(today, -89), to: today });
  const [regMode, setRegMode] = useState('mom');
  const [sort, setSort] = useState({ key: 'revenue', dir: -1 });
  const [focus, setFocus] = useState(null);
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const tick = useLiveRefresh();
  const loadedRange = useRef(null);

  const view = params.get('view') || 'overview';
  const metric = params.get('metric');
  const go = (next) => {
    setParams(Object.fromEntries(Object.entries(next).filter(([, v]) => v)));
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  useEffect(() => {
    let cancelled = false;
    const loadFrom = shift(range.from, -COMPARE_DAYS);
    if (loadedRange.current !== range) setLoading(true);
    setError('');
    Promise.all([
      adminApi.registrations(24),
      adminApi.capacity(loadFrom, range.to),
      adminApi.analytics(loadFrom, range.to),
      adminApi.analytics(range.from, range.to),
      adminApi.cinemas(),
      adminApi.movies({ size: 200 }),
    ])
      .then(([regs, capacity, wide, period, cinemaList, moviePage]) => {
        if (!cancelled) loadedRange.current = range;
        if (!cancelled) setData({ regs, rows: buildRows(capacity, wide), period, range, cinemaList, movieList: moviePage.content });
      })
      .catch((e) => !cancelled && setError(errorMessage(e)))
      .finally(() => !cancelled && setLoading(false));
    return () => { cancelled = true; };
  }, [range, tick]);

  const model = useMemo(() => {
    if (!data) return null;
    const { from, to } = data.range;
    const span = daysBetween(from, to) + 1;
    const all = data.rows;
    const rows = all.filter((r) => r.day >= from && r.day <= to);
    const prev = all.filter((r) => r.day >= shift(from, -span) && r.day < from);
    const days = dayList(from, to);
    const weeks = weekList(from, to);

    const movies = [...new Set(rows.map((r) => r.movieId))].map((id) => {
      const list = rows.filter((r) => r.movieId === id);
      const before = prev.filter((r) => r.movieId === id);
      const m = {
        movieId: id,
        title: list[0].movieTitle,
        showtimes: list.length,
        tickets: sum(list, (x) => x.tickets),
        revenue: sum(list, (x) => x.revenue),
        occupancy: occOf(list),
        growth: growthOf(sum(list, (x) => x.tickets), sum(before, (x) => x.tickets)),
        weekly: weeklySeries(list, weeks, (l) => sum(l, (x) => x.tickets)),
        trend: trendOf(all.filter((r) => r.movieId === id && r.day <= to), from, to),
      };
      m.advice = adviceOf(m);
      return m;
    }).sort((a, b) => b.tickets - a.tickets);
    data.movieList.filter((m) => m.status !== 'ENDED' && !movies.some((x) => x.movieId === m.id)).forEach((m) => movies.push({
      movieId: m.id,
      title: m.title,
      showtimes: 0,
      tickets: 0,
      revenue: 0,
      occupancy: null,
      growth: null,
      weekly: weeks.map(() => null),
      trend: { key: 'none', label: 'Chưa có suất', tone: '', change: null },
      advice: { text: 'Chưa có suất', tone: '' },
    }));
    movies.forEach((m, i) => { m.color = PALETTE[i % PALETTE.length]; });

    const cinemas = [...new Set(rows.map((r) => r.cinemaName))].sort().map((name) => {
      const list = rows.filter((r) => r.cinemaName === name);
      const seats = sum(list, (x) => x.seats);
      return {
        name,
        cells: Object.fromEntries(SLOTS.map((s) => {
          const c = list.filter((r) => r.slot === s.key);
          return [s.key, { occ: occOf(c), shows: c.length, tickets: sum(c, (x) => x.tickets), seats: sum(c, (x) => x.seats) }];
        })),
        occupancy: occOf(list),
        showtimes: list.length,
        revenuePerShow: list.length ? sum(list, (x) => x.revenue) / list.length : 0,
        revenuePerSeat: seats ? sum(list, (x) => x.revenue) / seats : 0,
      };
    });
    data.cinemaList.filter((c) => c.active && !cinemas.some((x) => x.name === c.name)).forEach((c) => cinemas.push({
      name: c.name,
      cells: Object.fromEntries(SLOTS.map((sl) => [sl.key, { occ: null, shows: 0, tickets: 0, seats: 0 }])),
      occupancy: null,
      showtimes: 0,
      revenuePerShow: 0,
      revenuePerSeat: 0,
    }));
    const slotTotals = Object.fromEntries(SLOTS.map((s) => {
      const c = rows.filter((r) => r.slot === s.key);
      return [s.key, { occ: occOf(c), perShow: c.length ? sum(c, (x) => x.revenue) / c.length : 0 }];
    }));

    const months = data.regs.months;
    const regsInRange = sum(months.filter((m) => m.month >= from.slice(0, 7) && m.month <= to.slice(0, 7)), (m) => m.registrations);
    const firstNonZero = months.findIndex((m) => m.registrations > 0);
    const shownMonths = months.slice(firstNonZero < 0 ? -12 : Math.max(0, Math.min(firstNonZero - 2, months.length - 6)));
    const lastFull = months[months.length - 2];
    const beforeFull = months[months.length - 3];
    const occNow = occOf(rows);
    const occPrev = occOf(prev);

    return {
      from, to, span, rows, days, weeks, movies, cinemas, slotTotals,
      revenue: sum(rows, (x) => x.revenue),
      tickets: sum(rows, (x) => x.tickets),
      occupancy: occNow,
      revenueChange: growthOf(sum(rows, (x) => x.revenue), sum(prev, (x) => x.revenue)),
      ticketChange: growthOf(sum(rows, (x) => x.tickets), sum(prev, (x) => x.tickets)),
      occChange: occPrev ? (occNow - occPrev) / occPrev : null,
      showtimes: rows.length,
      regsInRange,
      shownMonths,
      lastFull,
      regMoM: growthOf(lastFull?.registrations ?? 0, beforeFull?.registrations ?? 0),
      hasLastYear: months.slice(0, Math.max(0, months.length - 12)).some((m) => m.registrations > 0),
    };
  }, [data]);

  const customers = data?.period.customers;
  const mix = data?.period.ticketMix ?? [];
  const mixTickets = sum(mix, (m) => m.tickets);
  const repeatRate = customers?.buyers ? customers.repeatBuyers / customers.buyers : null;

  const insights = useMemo(() => {
    if (!model) return [];
    const out = [];
    const active = model.movies.filter((m) => m.trend.key !== 'ended');
    const hot = active.filter((m) => m.trend.key === 'hot' || m.trend.key === 'new').sort((a, b) => (b.trend.change ?? 0) - (a.trend.change ?? 0))[0];
    if (hot) out.push({ tone: 'up', go: { view: 'movie', id: hot.movieId }, text: `${hot.title} đang lên: ${hot.trend.change == null ? 'mới ra mắt' : `vé tuần gần nhất tăng ${(hot.trend.change * 100).toFixed(0)}% so với tuần trước`}, lấp đầy ${pct(hot.occupancy)}. Nên thêm suất tối và cuối tuần.` });
    const cool = active.filter((m) => m.trend.key === 'cool').sort((a, b) => a.trend.change - b.trend.change)[0];
    if (cool) out.push({ tone: 'down', go: { view: 'movie', id: cool.movieId }, text: `${cool.title} đang hạ nhiệt: vé tuần gần nhất giảm ${Math.abs(cool.trend.change * 100).toFixed(0)}%, lấp đầy ${pct(cool.occupancy)}. Nên cắt bớt suất sáng và chiều.` });
    const full = active.filter((m) => m.occupancy >= HIGH && m !== hot).sort((a, b) => b.occupancy - a.occupancy)[0];
    if (full) out.push({ tone: 'up', go: { view: 'movie', id: full.movieId }, text: `${full.title} lấp đầy ${pct(full.occupancy)} với ${full.showtimes} suất. Cầu đang vượt cung, nên tăng suất.` });
    const weak = active.filter((m) => m.occupancy < LOW && m.showtimes >= 10 && m !== cool).sort((a, b) => a.occupancy - b.occupancy)[0];
    if (weak) out.push({ tone: 'down', go: { view: 'movie', id: weak.movieId }, text: `${weak.title} chỉ lấp đầy ${pct(weak.occupancy)} dù có ${weak.showtimes} suất. Nên nhường phòng cho phim bán tốt hơn.` });
    const slots = Object.entries(model.slotTotals).filter(([, v]) => v.occ != null);
    const best = [...slots].sort((a, b) => b[1].occ - a[1].occ)[0];
    const worst = [...slots].sort((a, b) => a[1].occ - b[1].occ)[0];
    if (best && best[1].occ >= 0.45) out.push({ tone: 'up', go: { metric: 'occupancy' }, text: `Khung ${SLOT_LABEL[best[0]].toLowerCase()} lấp đầy ${pct(best[1].occ)}, thu ${compactMoney(best[1].perShow)} mỗi suất. Có thể tăng giá vé khung này 5.000 - 10.000đ.` });
    if (worst && worst[1].occ < 0.3) out.push({ tone: 'down', go: { metric: 'occupancy' }, text: `Khung ${SLOT_LABEL[worst[0]].toLowerCase()} chỉ lấp đầy ${pct(worst[1].occ)}. Nên giảm giá hoặc ưu đãi HSSV, người cao tuổi để lấp ghế trống.` });
    const weakCinema = model.cinemas.filter((c) => c.showtimes > 0).sort((a, b) => a.occupancy - b.occupancy)[0];
    if (weakCinema && model.cinemas.filter((c) => c.showtimes > 0).length > 1 && weakCinema.occupancy < model.occupancy * 0.85) {
      out.push({ tone: 'down', go: { view: 'cinema', name: weakCinema.name }, text: `${weakCinema.name} lấp đầy ${pct(weakCinema.occupancy)}, thấp hơn mức chung ${pct(model.occupancy)}. Cân nhắc giảm suất sáng hoặc gộp phòng.` });
    }
    if (model.regMoM != null) {
      out.push({ tone: model.regMoM >= 0 ? 'up' : 'down', go: { metric: 'registrations' }, text: `Tháng ${monthLabel(model.lastFull.month)} có ${num(model.lastFull.registrations)} khách đăng ký mới, ${model.regMoM >= 0 ? 'tăng' : 'giảm'} ${Math.abs(model.regMoM * 100).toFixed(0)}% so với tháng trước.` });
    }
    return out;
  }, [model]);

  const sortedMovies = useMemo(() => {
    if (!model) return [];
    return [...model.movies].sort((a, b) => {
      const va = sort.key === 'trend' ? a.trend.change : a[sort.key];
      const vb = sort.key === 'trend' ? b.trend.change : b[sort.key];
      return ((va ?? -Infinity) - (vb ?? -Infinity)) * sort.dir;
    });
  }, [model, sort]);

  const toggleSort = (key) => setSort((s) => ({ key, dir: s.key === key ? -s.dir : -1 }));
  const sortTh = (k, label) => (
    <th className="num a-sort" onClick={() => toggleSort(k)}>
      {label} {sort.key === k ? (sort.dir < 0 ? <ArrowDown size={12} /> : <ArrowUp size={12} />) : <ArrowUpDown size={12} />}
    </th>
  );
  const setPreset = (n) => setRange({ from: shift(today, -(n - 1)), to: today });
  const presetOn = (n) => range.to === today && range.from === shift(today, -(n - 1));
  const toggleMetric = (key) => setParams(metric === key ? {} : { metric: key });
  const movieSeries = (model?.movies ?? []).slice(0, 8).map((m) => ({ key: m.movieId, label: m.title, color: m.color, values: m.weekly }));

  const movie = view === 'movie' ? model?.movies.find((m) => m.movieId === params.get('id')) : null;
  const crumbTitle = view === 'movie' ? movie?.title ?? 'Phim'
    : view === 'cinema' ? params.get('name')
      : view === 'cell' ? `${params.get('name')} · khung ${SLOT_LABEL[params.get('slot')]?.toLowerCase() ?? ''}` : null;

  const metricPanel = model && metric && (
    <div className="a-col-12 a-fade">
      {metric === 'revenue' && (
        <Card title="Doanh thu theo ngày" sub={`Từ ${ddmm(model.from)} đến ${ddmm(model.to)}. Rê chuột để xem từng ngày.`}>
          <BarChart format={(v, full) => (full ? money(v) : compactMoney(v))}
            items={model.days.map((d) => {
              const l = model.rows.filter((r) => r.day === d);
              return { key: d, label: ddmm(d), title: `Ngày ${ddmm(d)}`, value: sum(l, (x) => x.revenue), tickets: sum(l, (x) => x.tickets), shows: l.length };
            })}
            detail={(it) => `${num(it.tickets)} vé · ${it.shows} suất`} />
        </Card>
      )}
      {metric === 'tickets' && (
        <Card title="Vé bán theo tuần của từng phim" sub="Rê chuột để so các phim, bấm vào đường để mở phim">
          <LineChart labels={model.weeks} labelOf={weekLabel} format={(v, full) => (full ? `${num(v)} vé` : num(v))}
            focus={focus} onFocus={setFocus} onSeriesClick={(id) => go({ view: 'movie', id })} series={movieSeries} />
        </Card>
      )}
      {metric === 'occupancy' && (
        <Card title="Tỷ lệ lấp đầy theo tuần" sub="Từng rạp so với toàn chuỗi. Bấm vào đường của rạp để mở rạp.">
          <LineChart labels={model.weeks} labelOf={weekLabel} format={(v) => pct(v)} focus={focus} onFocus={setFocus}
            onSeriesClick={(name) => name !== 'all' && go({ view: 'cinema', name })}
            series={[
              ...model.cinemas.map((c, i) => ({ key: c.name, label: c.name, color: PALETTE[(i + 1) % PALETTE.length], values: weeklySeries(model.rows.filter((r) => r.cinemaName === c.name), model.weeks, occOf) })),
              { key: 'all', label: 'Toàn chuỗi', color: '#465fff', values: weeklySeries(model.rows, model.weeks, occOf) },
            ]} />
        </Card>
      )}
      {metric === 'registrations' && (
        <Card title="Khách đăng ký mới theo tháng"
          sub={regMode === 'mom' ? 'Rê chuột vào cột để xem mức tăng so với tháng trước' : 'Rê chuột vào cột để xem mức tăng so với cùng tháng năm trước'}
          right={(
            <div className="a-tabs">
              <button className={regMode === 'mom' ? 'on' : ''} onClick={() => setRegMode('mom')}>So tháng trước</button>
              <button className={regMode === 'yoy' ? 'on' : ''} onClick={() => setRegMode('yoy')}>So cùng kỳ năm trước</button>
            </div>
          )}>
          <RegistrationChart months={model.shownMonths} mode={regMode} />
          {regMode === 'yoy' && !model.hasLastYear && (
            <div className="a-hint">Hệ thống mới có khách từ tháng 9/2026 nên chưa so được với năm trước. Từ tháng 9/2027 sẽ có số.</div>
          )}
        </Card>
      )}
      {metric === 'customers' && customers && (
        <Card title="Khách quay lại" sub={`Khách có đơn đã thanh toán từ ${ddmm(model.from)} đến ${ddmm(model.to)}`}>
          <div className="a-donut-wrap">
            <DonutChart centerLabel="khách" centerValue={num(customers.buyers)}
              items={[
                { label: 'Mua từ 2 đơn', value: customers.repeatBuyers, color: '#465fff' },
                { label: 'Mua 1 đơn', value: customers.buyers - customers.repeatBuyers, color: '#d0d5dd' },
              ]} />
            <div className="a-stat-list">
              <div><span>Khách mua từ 2 đơn</span><b>{pct(repeatRate)}</b></div>
              <div><span>Tổng số đơn</span><b>{num(customers.bookings)}</b></div>
              <div><span>Vé trung bình / đơn</span><b>{customers.avgTicketsPerBooking.toFixed(2)}</b></div>
              <div><span>Giá trị trung bình / đơn</span><b>{money(customers.avgOrderValue)}</b></div>
            </div>
          </div>
        </Card>
      )}
    </div>
  );

  return (
    <>
      <PageHead title="Phân tích kinh doanh">
        <div className="a-filter">
          <div className="a-tabs">
            {PRESETS.map((p) => <button key={p.days} className={presetOn(p.days) ? 'on' : ''} onClick={() => setPreset(p.days)}>{p.label}</button>)}
          </div>
          <input type="date" value={range.from} max={range.to} aria-label="Từ ngày"
            onChange={(e) => e.target.value && setRange((r) => ({ ...r, from: e.target.value }))} />
          <span className="a-sub">đến</span>
          <input type="date" value={range.to} min={range.from} max={today} aria-label="Đến ngày"
            onChange={(e) => e.target.value && setRange((r) => ({ ...r, to: e.target.value }))} />
          {loading && data && <span className="a-sub">Đang cập nhật...</span>}
        </div>
      </PageHead>
      {view !== 'overview' && (
        <div className="a-crumbs">
          <button type="button" className="a-btn outline sm" style={{ color: 'var(--a-gray-700)' }} onClick={() => go({})}><ArrowLeft size={15} /> Quay lại</button>
          <button type="button" onClick={() => go({})}>Phân tích kinh doanh</button>
          <ChevronRight size={14} />
          <span className="a-strong">{crumbTitle}</span>
        </div>
      )}
      <Alert error={error} />
      {!model ? (
        <div className="a-page-skeleton">
          <div className="a-skel-grid">{[0, 1, 2, 3].map((i) => <div key={i} className="a-skel" style={{ height: 140 }} />)}</div>
          <div className="a-skel" style={{ height: 180 }} />
          <div className="a-skel" style={{ height: 360 }} />
        </div>
      ) : (
        <div className={`a-fade ${loading ? 'a-dim' : ''}`} key={`${view}|${params.get('id') ?? ''}|${params.get('name') ?? ''}|${params.get('slot') ?? ''}`}>
          {view === 'movie' && (movie
            ? <MovieDetail movie={movie} rows={model.rows} days={model.days} weeks={model.weeks} cinemaNames={model.cinemas.map((c) => c.name)} go={go} />
            : <div className="a-empty">Phim này không có suất nào trong khoảng ngày đã chọn</div>)}
          {view === 'cinema' && <CinemaDetail name={params.get('name')} rows={model.rows} weeks={model.weeks} movies={model.movies} go={go} />}
          {view === 'cell' && <CellDetail name={params.get('name')} slot={params.get('slot')} rows={model.rows} movies={model.movies} go={go} />}
          {view === 'overview' && (
            <div className="a-grid">
              <div className="a-col-3">
                <Kpi icon={Wallet} label="Doanh thu" value={compactMoney(model.revenue)} change={model.revenueChange}
                  sub={`So với ${model.span} ngày liền trước`} active={metric === 'revenue'} onClick={() => toggleMetric('revenue')} />
              </div>
              <div className="a-col-3">
                <Kpi icon={Ticket} label="Vé bán" value={num(model.tickets)} change={model.ticketChange}
                  sub={`${num(model.showtimes)} suất đã chiếu`} active={metric === 'tickets'} onClick={() => toggleMetric('tickets')} />
              </div>
              <div className="a-col-3">
                <Kpi icon={Armchair} label="Lấp đầy ghế" value={pct(model.occupancy)} change={model.occChange}
                  sub={`Thu ${compactMoney(model.showtimes ? model.revenue / model.showtimes : 0)} mỗi suất`} active={metric === 'occupancy'} onClick={() => toggleMetric('occupancy')} />
              </div>
              <div className="a-col-3">
                <Kpi icon={UserPlus} label="Khách đăng ký mới" value={num(model.regsInRange)} change={model.regMoM}
                  sub={`Tổng ${num(data.regs.totalCustomers)} khách`} active={metric === 'registrations'} onClick={() => toggleMetric('registrations')} />
              </div>

              {metricPanel}

              <div className="a-col-12">
                <Card title={<><Lightbulb size={18} style={{ verticalAlign: -3, color: 'var(--a-warning)' }} /> Gợi ý điều chỉnh</>}
                  sub="Rút ra từ số liệu trong khoảng ngày đã chọn. Bấm vào gợi ý để xem số liệu gốc.">
                  <ul className="a-insights">
                    {insights.map((i) => (
                      <li key={i.text} className={`${i.tone} ${i.go ? 'a-click' : ''}`} onClick={() => i.go && go(i.go)}>
                        {i.tone === 'up' ? <TrendingUp size={18} /> : <TrendingDown size={18} />}
                        <span>{i.text}</span>
                        {i.go && <span className="a-go">Xem số liệu <ChevronRight size={12} style={{ verticalAlign: -2 }} /></span>}
                      </li>
                    ))}
                    {!insights.length && <li>Chưa đủ dữ liệu để đưa ra gợi ý</li>}
                  </ul>
                </Card>
              </div>

              <div className="a-col-12">
                <Card title="Phim nào đang hot, phim nào hạ nhiệt" sub="Vé bán mỗi tuần. Rê chuột để so, bấm vào đường hoặc tên phim để xem chi tiết.">
                  <LineChart labels={model.weeks} labelOf={weekLabel} format={(v, full) => (full ? `${num(v)} vé` : num(v))}
                    focus={focus} onFocus={setFocus} onSeriesClick={(id) => go({ view: 'movie', id })} series={movieSeries} />
                  <div className="a-legend-chips">
                    {model.movies.slice(0, 8).map((m) => (
                      <button key={m.movieId} type="button" className={`a-chip-btn ${focus === m.movieId ? 'on' : ''}`}
                        onMouseEnter={() => setFocus(m.movieId)} onMouseLeave={() => setFocus(null)} onClick={() => go({ view: 'movie', id: m.movieId })}>
                        <i style={{ background: m.color }} />{m.title}<TrendBadge trend={m.trend} />
                      </button>
                    ))}
                  </div>
                </Card>
              </div>

              <div className="a-col-12">
                <Card title="Hiệu quả từng phim" sub="Bấm tiêu đề cột để sắp xếp, bấm vào dòng để xem biểu đồ của phim" flush>
                  <div className="a-table-wrap">
                    <table className="a-table">
                      <thead>
                        <tr>
                          <th>Phim</th>
                          <th>Vé theo tuần</th>
                          {sortTh('trend', 'Xu hướng')}
                          {sortTh('showtimes', 'Suất')}
                          {sortTh('tickets', 'Vé bán')}
                          {sortTh('revenue', 'Doanh thu')}
                          {sortTh('occupancy', 'Lấp đầy')}
                          {sortTh('growth', 'So kỳ trước')}
                          <th>Gợi ý</th>
                        </tr>
                      </thead>
                      <tbody>
                        {sortedMovies.map((m) => (
                          <tr key={m.movieId} className="a-row-click" onClick={() => go({ view: 'movie', id: m.movieId })}>
                            <td className="a-strong"><i style={{ display: 'inline-block', width: 8, height: 8, borderRadius: '50%', background: m.color, marginRight: 8 }} />{m.title}</td>
                            <td><Sparkline values={m.weekly.map((v) => v ?? 0)} color={m.color} /></td>
                            <td><TrendBadge trend={m.trend} /></td>
                            <td className="num">{m.showtimes}</td>
                            <td className="num">{num(m.tickets)}</td>
                            <td className="num a-strong">{money(m.revenue)}</td>
                            <td className="num">
                              <div className="a-occ"><div className="a-progress"><span style={{ width: `${(m.occupancy ?? 0) * 100}%` }} /></div>{pct(m.occupancy)}</div>
                            </td>
                            <td className="num"><Growth value={m.growth} /></td>
                            <td><span className={`a-badge ${m.advice.tone}`}>{m.advice.text}</span></td>
                          </tr>
                        ))}
                        {!sortedMovies.length && <tr><td colSpan={9} className="a-empty">Chưa có suất chiếu nào trong khoảng này</td></tr>}
                      </tbody>
                    </table>
                  </div>
                </Card>
              </div>

              <div className="a-col-12">
                <Card title="Lấp đầy theo rạp và khung giờ" sub="Màu càng đậm thì ghế càng kín. Bấm tên rạp để xem rạp, bấm vào ô để xem từng suất." flush>
                  <div className="a-table-wrap">
                    <table className="a-table">
                      <thead>
                        <tr>
                          <th>Rạp</th>
                          {SLOTS.map((s) => <th key={s.key} className="center">{s.label}<div className="a-sub">{s.hint}</div></th>)}
                          <th className="num">Lấp đầy chung</th>
                          <th className="num">Thu / suất</th>
                          <th className="num">Thu / ghế</th>
                        </tr>
                      </thead>
                      <tbody>
                        {model.cinemas.map((c) => (
                          <tr key={c.name}>
                            <td>
                              <button type="button" className="a-link" onClick={() => go({ view: 'cinema', name: c.name })}>{c.name}</button>
                              <div className="a-sub">{c.showtimes} suất</div>
                            </td>
                            {SLOTS.map((s) => {
                              const cell = c.cells[s.key];
                              return (
                                <td key={s.key} className="center">
                                  <button type="button" className="a-heat-cell a-click" style={heatColor(cell.occ)}
                                    title={`${cell.shows} suất · ${num(cell.tickets)} / ${num(cell.seats)} ghế`}
                                    onClick={() => go({ view: 'cell', name: c.name, slot: s.key })}>{pct(cell.occ)}</button>
                                </td>
                              );
                            })}
                            <td className="num a-strong">{pct(c.occupancy)}</td>
                            <td className="num">{compactMoney(c.revenuePerShow)}</td>
                            <td className="num">{compactMoney(c.revenuePerSeat)}</td>
                          </tr>
                        ))}
                        <tr className="a-heat-total">
                          <td className="a-strong">Toàn chuỗi</td>
                          {SLOTS.map((s) => (
                            <td key={s.key} className="center">
                              <span className="a-heat-cell" style={heatColor(model.slotTotals[s.key].occ)}>{pct(model.slotTotals[s.key].occ)}</span>
                              <div className="a-sub">{compactMoney(model.slotTotals[s.key].perShow)} / suất</div>
                            </td>
                          ))}
                          <td className="num a-strong">{pct(model.occupancy)}</td>
                          <td className="num">{compactMoney(model.showtimes ? model.revenue / model.showtimes : 0)}</td>
                          <td />
                        </tr>
                      </tbody>
                    </table>
                  </div>
                </Card>
              </div>

              <div className="a-col-6">
                <Card title="Cơ cấu loại vé" sub="Rê chuột vào cột để xem số vé và doanh thu">
                  <BarChart height={220} items={mix.map((m) => ({ key: m.code, label: m.label, title: m.label, value: m.tickets, revenue: m.revenue, color: MIX_COLORS[m.code] }))}
                    format={(v, full) => (full ? `${num(v)} vé (${pct(mixTickets ? v / mixTickets : null)})` : num(v))}
                    detail={(it) => `Doanh thu ${money(it.revenue)}`} />
                </Card>
              </div>
              <div className="a-col-6">
                <button type="button" className={`a-card a-click ${metric === 'customers' ? 'on' : ''}`} onClick={() => toggleMetric('customers')}
                  style={{ width: '100%', height: '100%', textAlign: 'left', font: 'inherit', padding: 0 }}>
                  <div className="a-card-head"><div><h3><Repeat2 size={18} style={{ verticalAlign: -3 }} /> Khách quay lại</h3><p>Khách mua từ 2 đơn trở lên trong kỳ</p></div></div>
                  <div className="a-card-body">
                    <div className="a-metric-value">{pct(repeatRate)}</div>
                    <div className="a-sub" style={{ marginTop: 6 }}>{num(customers.repeatBuyers)} / {num(customers.buyers)} khách · trung bình {customers.avgTicketsPerBooking.toFixed(2)} vé, {money(customers.avgOrderValue)} mỗi đơn</div>
                    <div className="a-kpi-foot"><ChartLine size={14} /> {metric === 'customers' ? 'Đang xem biểu đồ ở đầu trang' : 'Bấm để xem biểu đồ'}</div>
                  </div>
                </button>
              </div>
            </div>
          )}
        </div>
      )}
    </>
  );
}
