import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { ChartNoAxesCombined, CalendarClock, DoorOpen, Film } from 'lucide-react';
import { adminApi } from '../api/admin';
import { errorMessage } from '../api/client';
import { money, toIsoDate } from '../utils/format';
import { DonutChart, GroupedBarChart } from './charts';
import { compactMoney } from './format';
import { Alert, Modal } from './ui';

const PALETTE = ['#465fff', '#12b76a', '#f79009', '#ee46bc', '#0ba5ec', '#7a5af8', '#f04438', '#16b364', '#fb6514', '#667085'];
const MONTHS = 6;

const pct = (v) => (v == null || Number.isNaN(v) ? '-' : `${(Math.min(v, 1) * 100).toFixed(1)}%`);
const share = (v) => (v == null || Number.isNaN(v) ? '-' : `${(v * 100).toFixed(1)}%`);
const num = (v) => Math.round(v ?? 0).toLocaleString('vi-VN');
const sum = (list, f) => list.reduce((n, x) => n + f(x), 0);
const occOf = (list) => {
  const seats = sum(list, (x) => x.seats);
  return seats ? sum(list, (x) => x.tickets) / seats : null;
};
const monthLabel = (ym, long) => (long ? `Tháng ${Number(ym.slice(5, 7))}/${ym.slice(0, 4)}` : `T${Number(ym.slice(5, 7))}/${ym.slice(2, 4)}`);

function range() {
  const to = new Date();
  const from = new Date(to.getFullYear(), to.getMonth() - (MONTHS - 1), 1);
  return { from: toIsoDate(from), to: toIsoDate(to) };
}

function useBreakdown() {
  const [state, setState] = useState({ rows: null, error: '', movies: [], cinemas: [] });
  useEffect(() => {
    const { from, to } = range();
    let cancelled = false;
    Promise.all([adminApi.breakdown(from, to), adminApi.monthlyCapacity(from, to), adminApi.movies({ size: 200 }), adminApi.cinemas()])
      .then(([sales, capacity, moviePage, cinemas]) => {
        if (cancelled) return;
        const map = new Map();
        const keyOf = (r) => `${r.month}|${r.movieId}|${r.cinemaName}`;
        capacity.forEach((c) => map.set(keyOf(c), {
          month: c.month, movieId: c.movieId, title: c.movieTitle, posterUrl: c.posterUrl, cinemaId: c.cinemaId,
          cinemaName: c.cinemaName, showtimes: c.showtimes, seats: c.seats, tickets: 0, revenue: 0,
        }));
        sales.rows.forEach((s) => {
          const row = map.get(keyOf(s)) ?? {
            month: s.month, movieId: s.movieId, title: s.movieTitle, cinemaName: s.cinemaName, showtimes: 0, seats: 0, tickets: 0, revenue: 0,
          };
          row.tickets += s.tickets;
          row.revenue += s.revenue;
          map.set(keyOf(s), row);
        });
        setState({ rows: [...map.values()], error: '', movies: moviePage.content, cinemas });
      })
      .catch((e) => !cancelled && setState({ rows: [], error: errorMessage(e), movies: [], cinemas: [] }));
    return () => { cancelled = true; };
  }, []);
  return state;
}

function groupBy(list, key) {
  const m = new Map();
  list.forEach((r) => m.set(r[key], [...(m.get(r[key]) ?? []), r]));
  return m;
}

function monthsOf(rows) {
  const set = [...new Set(rows.map((r) => r.month))].sort();
  return set;
}

function Kpis({ items }) {
  return (
    <div className="a-mkpis">
      {items.map((k) => <div key={k.label} className="a-mkpi"><span>{k.label}</span><b>{k.value}</b>{k.sub && <small>{k.sub}</small>}</div>)}
    </div>
  );
}

function Tabs({ value, onChange, options }) {
  return (
    <div className="a-tabs">
      {options.map(([k, l]) => <button key={k} type="button" className={value === k ? 'on' : ''} onClick={() => onChange(k)}>{l}</button>)}
    </div>
  );
}

function Share({ value, color }) {
  return (
    <div className="a-share">
      <div className="a-progress"><span style={{ width: `${Math.min(value ?? 0, 1) * 100}%`, background: color }} /></div>
      <b>{share(value)}</b>
    </div>
  );
}

const METRICS = [['revenue', 'Doanh thu'], ['tickets', 'Vé bán'], ['occupancy', 'Lấp đầy']];
const metricValue = (metric, list) => (metric === 'occupancy' ? occOf(list) ?? 0 : sum(list, (x) => x[metric]));
const metricFormat = (metric) => (v, full) => (metric === 'revenue' ? (full ? money(v) : compactMoney(v))
  : metric === 'tickets' ? (full ? `${num(v)} vé` : num(v)) : pct(v));

function MovieView({ rows, movieId, allCinemas, onCinema }) {
  const [metric, setMetric] = useState('revenue');
  const list = rows.filter((r) => r.movieId === movieId);
  const months = monthsOf(list);
  const byCinemaAll = groupBy(rows, 'cinemaName');
  const cinemas = [...groupBy(list, 'cinemaName').entries()].map(([name, l], i) => {
    const cinemaRevenue = sum(byCinemaAll.get(name) ?? [], (x) => x.revenue);
    return {
      name, color: PALETTE[i % PALETTE.length], cinemaId: l[0].cinemaId, list: l,
      showtimes: sum(l, (x) => x.showtimes), tickets: sum(l, (x) => x.tickets), revenue: sum(l, (x) => x.revenue), occupancy: occOf(l),
      inCinema: cinemaRevenue ? sum(l, (x) => x.revenue) / cinemaRevenue : null,
    };
  }).sort((a, b) => b.revenue - a.revenue);
  allCinemas.filter((c) => c.active && !cinemas.some((x) => x.name === c.name)).forEach((c) => cinemas.push({
    name: c.name, color: PALETTE[cinemas.length % PALETTE.length], cinemaId: c.id, list: [],
    showtimes: 0, tickets: 0, revenue: 0, occupancy: null, inCinema: null,
  }));
  const total = sum(list, (x) => x.revenue);

  if (!list.length) return <EmptyStats what="Phim này" place="phim" />;
  return (
    <>
      <Kpis items={[
        { label: 'Doanh thu', value: compactMoney(total), sub: money(total) },
        { label: 'Vé bán', value: num(sum(list, (x) => x.tickets)), sub: `${num(sum(list, (x) => x.showtimes))} suất đã chiếu` },
        { label: 'Lấp đầy', value: pct(occOf(list)) },
        { label: 'Chiếu ở', value: `${cinemas.length} rạp`, sub: `${months.length} tháng có suất` },
      ]} />
      <div className="a-msection">
        <div className="a-msection-head">
          <h3>Từng rạp qua từng tháng</h3>
          <Tabs value={metric} onChange={setMetric} options={METRICS} />
        </div>
        <GroupedBarChart labels={months} labelOf={monthLabel} format={metricFormat(metric)} onSeriesClick={onCinema}
          series={cinemas.map((c) => ({
            key: c.name, label: c.name, color: c.color,
            values: months.map((m) => metricValue(metric, c.list.filter((r) => r.month === m))),
          }))} />
      </div>
      <div className="a-msection">
        <div className="a-msection-head"><h3>Tỷ trọng bán ở từng rạp</h3><span className="a-sub">Bấm vào rạp để xem các phim chiếu ở rạp đó</span></div>
        <div className="a-table-wrap">
          <table className="a-table">
            <thead>
              <tr>
                <th>Rạp</th><th className="num">Suất</th><th className="num">Vé</th><th className="num">Doanh thu</th>
                <th>Phần của phim ở rạp này</th><th>Phim chiếm trong doanh thu rạp</th><th className="num">Lấp đầy</th>
              </tr>
            </thead>
            <tbody>
              {cinemas.map((c) => (
                <tr key={c.name} className="a-row-click" tabIndex={0} onClick={() => onCinema(c.name)} onKeyDown={(e) => e.key === 'Enter' && onCinema(c.name)}>
                  <td className="a-strong"><i style={{ display: 'inline-block', width: 8, height: 8, borderRadius: '50%', background: c.color, marginRight: 8 }} />{c.name}</td>
                  <td className="num">{num(c.showtimes)}</td>
                  <td className="num">{num(c.tickets)}</td>
                  <td className="num a-strong">{money(c.revenue)}</td>
                  <td><Share value={total ? c.revenue / total : null} color={c.color} /></td>
                  <td><Share value={c.inCinema} color="#98a2b3" /></td>
                  <td className="num">{pct(c.occupancy)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </>
  );
}

function CinemaView({ rows, cinemaName, onMovie }) {
  const [metric, setMetric] = useState('revenue');
  const list = rows.filter((r) => r.cinemaName === cinemaName);
  const months = monthsOf(list);
  const total = sum(list, (x) => x.revenue);
  const movies = [...groupBy(list, 'movieId').entries()].map(([id, l]) => ({
    id, title: l[0].title, posterUrl: l.find((r) => r.posterUrl)?.posterUrl, list: l,
    showtimes: sum(l, (x) => x.showtimes), tickets: sum(l, (x) => x.tickets), revenue: sum(l, (x) => x.revenue), occupancy: occOf(l),
  })).sort((a, b) => b.revenue - a.revenue);
  movies.forEach((m, i) => { m.color = PALETTE[i % PALETTE.length]; });
  const top = movies.slice(0, 6);
  const rest = movies.slice(6);
  const donut = [...top.map((m) => ({ label: m.title, value: m.revenue, color: m.color })),
    ...(rest.length ? [{ label: `${rest.length} phim khác`, value: sum(rest, (x) => x.revenue), color: '#d0d5dd' }] : [])];

  if (!list.length) return <EmptyStats what="Rạp này" place="rạp" />;
  return (
    <>
      <Kpis items={[
        { label: 'Doanh thu', value: compactMoney(total), sub: money(total) },
        { label: 'Vé bán', value: num(sum(list, (x) => x.tickets)), sub: `${num(sum(list, (x) => x.showtimes))} suất đã chiếu` },
        { label: 'Lấp đầy', value: pct(occOf(list)) },
        { label: 'Đã chiếu', value: `${movies.length} phim`, sub: `Thu ${compactMoney(sum(list, (x) => x.showtimes) ? total / sum(list, (x) => x.showtimes) : 0)} mỗi suất` },
      ]} />
      <div className="a-msection">
        <div className="a-msection-head"><h3>Tỷ trọng doanh thu theo phim</h3></div>
        <div className="a-donut-wrap">
          <DonutChart items={donut} centerLabel="doanh thu" centerValue={compactMoney(total)} />
          <div className="a-stat-list" style={{ flex: 1 }}>
            {donut.map((d) => (
              <div key={d.label}><span><i style={{ display: 'inline-block', width: 10, height: 10, borderRadius: '50%', background: d.color, marginRight: 6 }} />{d.label}</span><b>{share(total ? d.value / total : null)}</b></div>
            ))}
          </div>
        </div>
      </div>
      <div className="a-msection">
        <div className="a-msection-head">
          <h3>Phim nào kéo doanh thu qua từng tháng</h3>
          <Tabs value={metric} onChange={setMetric} options={METRICS.filter(([k]) => k !== 'occupancy')} />
        </div>
        <GroupedBarChart stacked labels={months} labelOf={monthLabel} format={metricFormat(metric)} onSeriesClick={onMovie}
          series={movies.map((m) => ({ key: m.id, label: m.title, color: m.color, values: months.map((mo) => metricValue(metric, m.list.filter((r) => r.month === mo))) }))} />
      </div>
      <div className="a-msection">
        <div className="a-msection-head"><h3>Các phim đã chiếu ở rạp</h3><span className="a-sub">Bấm vào phim để xem phim đó ở các rạp</span></div>
        <div className="a-table-wrap">
          <table className="a-table">
            <thead>
              <tr>
                <th>Phim</th><th className="num">Suất</th><th className="num">Vé</th><th className="num">Doanh thu</th>
                <th>Tỷ trọng doanh thu</th><th className="num">Lấp đầy</th><th className="num">Thu / suất</th>
              </tr>
            </thead>
            <tbody>
              {movies.map((m) => (
                <tr key={m.id} className="a-row-click" tabIndex={0} onClick={() => onMovie(m.id)} onKeyDown={(e) => e.key === 'Enter' && onMovie(m.id)}>
                  <td>
                    <div className="a-cell-movie">
                      <div className="a-thumb">{m.posterUrl ? <img src={m.posterUrl} alt="" loading="lazy" decoding="async" /> : <Film size={18} />}</div>
                      <span className="a-strong">{m.title}</span>
                    </div>
                  </td>
                  <td className="num">{num(m.showtimes)}</td>
                  <td className="num">{num(m.tickets)}</td>
                  <td className="num a-strong">{money(m.revenue)}</td>
                  <td><Share value={total ? m.revenue / total : null} color={m.color} /></td>
                  <td className="num">{pct(m.occupancy)}</td>
                  <td className="num">{compactMoney(m.showtimes ? m.revenue / m.showtimes : 0)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </>
  );
}

function EmptyStats({ what, place }) {
  return (
    <>
      <Kpis items={[
        { label: 'Doanh thu', value: '0đ', sub: 'Chưa có đơn thanh toán' },
        { label: 'Vé bán', value: '0', sub: '0 suất đã chiếu' },
        { label: 'Lấp đầy', value: '0%' },
        { label: place === 'phim' ? 'Chiếu ở' : 'Đã chiếu', value: place === 'phim' ? '0 rạp' : '0 phim' },
      ]} />
      <div className="a-empty">{what} chưa có suất chiếu trong {MONTHS} tháng gần nhất</div>
    </>
  );
}

function Skeleton() {
  return (
    <div className="a-page-skeleton">
      <div className="a-mkpis">{[0, 1, 2, 3].map((i) => <div key={i} className="a-skel" style={{ height: 76 }} />)}</div>
      <div className="a-skel" style={{ height: 280 }} />
      <div className="a-skel" style={{ height: 180 }} />
    </div>
  );
}

export default function BreakdownModal({ movieId, cinemaName, onMovie, onCinema, onClose }) {
  const { rows, error, movies, cinemas } = useBreakdown();
  const movie = useMemo(() => {
    if (!rows || !movieId) return null;
    const hit = rows.find((r) => r.movieId === movieId && r.posterUrl) ?? rows.find((r) => r.movieId === movieId);
    const info = movies.find((m) => m.id === movieId);
    return hit ?? (info ? { title: info.title, posterUrl: info.posterUrl } : null);
  }, [rows, movieId, movies]);
  const cinemaId = rows?.find((r) => r.cinemaName === cinemaName && r.cinemaId)?.cinemaId ?? cinemas.find((c) => c.name === cinemaName)?.id;
  const sub = `${MONTHS} tháng gần nhất, tính theo ngày chiếu, đơn đã thanh toán`;

  const title = movieId ? (
    <span className="a-modal-title">
      <span className="a-thumb">{movie?.posterUrl ? <img src={movie.posterUrl} alt="" /> : <Film size={18} />}</span>
      {movie?.title ?? 'Phim'}
    </span>
  ) : cinemaName;

  const footer = movieId ? (
    <>
      <Link className="a-btn outline sm" to={`/admin/showtimes?movieId=${movieId}`}><CalendarClock size={15} /> Suất chiếu của phim</Link>
      <Link className="a-btn sm" to={`/admin/analytics?view=movie&id=${movieId}`}><ChartNoAxesCombined size={15} /> Phân tích chi tiết</Link>
    </>
  ) : (
    <>
      {cinemaId && <Link className="a-btn outline sm" to={`/admin/cinemas?id=${cinemaId}`}><DoorOpen size={15} /> Phòng chiếu của rạp</Link>}
      <Link className="a-btn sm" to={`/admin/analytics?view=cinema&name=${encodeURIComponent(cinemaName)}`}><ChartNoAxesCombined size={15} /> Phân tích chi tiết</Link>
    </>
  );

  return (
    <Modal title={title} subtitle={sub} onClose={onClose} size="lg" footer={footer}>
      <Alert error={error} />
      {!rows ? <Skeleton /> : movieId
        ? <MovieView key={movieId} rows={rows} movieId={movieId} allCinemas={cinemas} onCinema={onCinema} />
        : <CinemaView key={cinemaName} rows={rows} cinemaName={cinemaName} onMovie={onMovie} />}
    </Modal>
  );
}
