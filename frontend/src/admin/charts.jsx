import { useState } from 'react';
import {
  Area, AreaChart as RAreaChart, Bar, BarChart as RBarChart, CartesianGrid, Cell, Line, LineChart as RLineChart, Pie,
  PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis,
} from 'recharts';
import { money } from '../utils/format';
import { compactMoney } from './format';

const AXIS = { fontSize: 11, fill: '#667085' };
const GRID = '#f2f4f7';

function dayLabel(iso) {
  const [, m, d] = iso.split('-');
  return `${d}/${m}`;
}

function TipBox({ title, children, hint }) {
  return (
    <div className="a-tooltip-r">
      <b>{title}</b>
      {children}
      {hint && <div className="a-tip-hint">{hint}</div>}
    </div>
  );
}

export function AreaChart({ points, height = 300 }) {
  if (!points.length) return null;
  const empty = !points.some((p) => p.revenue > 0);
  return (
    <div style={{ position: 'relative', height }}>
      <ResponsiveContainer width="100%" height="100%">
        <RAreaChart data={points} margin={{ top: 10, right: 12, left: 0, bottom: 0 }}>
          <defs>
            <linearGradient id="a-area" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor="#465fff" stopOpacity={0.35} />
              <stop offset="100%" stopColor="#465fff" stopOpacity={0} />
            </linearGradient>
          </defs>
          <CartesianGrid stroke={GRID} vertical={false} />
          <XAxis dataKey="date" tickFormatter={dayLabel} tick={AXIS} axisLine={false} tickLine={false} minTickGap={24} />
          <YAxis tickFormatter={compactMoney} tick={AXIS} axisLine={false} tickLine={false} width={64} />
          <Tooltip cursor={{ stroke: '#d0d5dd', strokeDasharray: '4 4' }}
            content={({ active, payload }) => active && payload?.length ? (
              <TipBox title={money(payload[0].payload.revenue)}>{dayLabel(payload[0].payload.date)} · {payload[0].payload.tickets} vé</TipBox>
            ) : null} />
          <Area type="monotone" dataKey="revenue" stroke="#465fff" strokeWidth={2.5} fill="url(#a-area)" activeDot={{ r: 5 }} />
        </RAreaChart>
      </ResponsiveContainer>
      {empty && <div className="a-chart-empty">Chưa có đơn nào được thanh toán trong kỳ này</div>}
    </div>
  );
}

export function DonutChart({ items, size = 200, centerLabel, centerValue }) {
  const total = items.reduce((s, i) => s + i.value, 0);
  const data = total > 0 ? items.filter((i) => i.value > 0) : [{ label: 'Trống', value: 1, color: '#f2f4f7' }];
  return (
    <div style={{ position: 'relative', width: size, height: size, flexShrink: 0 }}>
      <ResponsiveContainer width="100%" height="100%">
        <PieChart>
          <Pie data={data} dataKey="value" nameKey="label" innerRadius="58%" outerRadius="86%" paddingAngle={total > 0 ? 2 : 0} stroke="none" isAnimationActive>
            {data.map((d) => <Cell key={d.label} fill={d.color} />)}
          </Pie>
          {total > 0 && (
            <Tooltip content={({ active, payload }) => active && payload?.length ? (
              <TipBox title={payload[0].payload.label}>{payload[0].value.toLocaleString('vi-VN')} ({((payload[0].value / total) * 100).toFixed(1)}%)</TipBox>
            ) : null} />
          )}
        </PieChart>
      </ResponsiveContainer>
      <div className="a-donut-center-r">
        <b>{centerValue ?? total}</b>
        <span>{centerLabel}</span>
      </div>
    </div>
  );
}

export function BarList({ items, valueOf, labelOf, format = (v) => v, onItemClick, titleOf }) {
  const max = Math.max(...items.map(valueOf), 1);
  return items.map((item) => (
    <div className={`a-bar-row ${onItemClick ? 'a-click' : ''}`} key={labelOf(item)} title={titleOf?.(item)}
      role={onItemClick ? 'button' : undefined} tabIndex={onItemClick ? 0 : undefined}
      onClick={() => onItemClick?.(item)} onKeyDown={(e) => e.key === 'Enter' && onItemClick?.(item)}>
      <div style={{ width: 130, flexShrink: 0 }} className="a-strong">{labelOf(item)}</div>
      <div className="a-progress"><span style={{ width: `${(valueOf(item) / max) * 100}%` }} /></div>
      <div style={{ width: 90, textAlign: 'right' }} className="a-strong">{format(valueOf(item))}</div>
    </div>
  ));
}

export function LineChart({ labels, series, format = (v) => v, height = 300, focus, onFocus, onSeriesClick, labelOf = (l) => l }) {
  if (!labels.length) return <div className="a-empty">Chưa có dữ liệu trong khoảng này</div>;
  const data = labels.map((l, i) => Object.fromEntries([['x', l], ...series.map((s) => [s.key, s.values[i]])]));
  const byKey = Object.fromEntries(series.map((s) => [s.key, s]));

  return (
    <div style={{ height }}>
      <ResponsiveContainer width="100%" height="100%">
        <RLineChart data={data} margin={{ top: 10, right: 16, left: 0, bottom: 0 }}>
          <CartesianGrid stroke={GRID} vertical={false} />
          <XAxis dataKey="x" tickFormatter={(v) => labelOf(v)} tick={AXIS} axisLine={false} tickLine={false} minTickGap={16} />
          <YAxis tickFormatter={(v) => format(v)} tick={AXIS} axisLine={false} tickLine={false} width={64} />
          <Tooltip cursor={{ stroke: '#d0d5dd', strokeDasharray: '4 4' }}
            content={({ active, payload, label }) => active && payload?.length ? (
              <TipBox title={labelOf(label, true)} hint={onSeriesClick ? 'Bấm vào đường để xem chi tiết' : null}>
                {[...payload].filter((p) => p.value != null).sort((a, b) => b.value - a.value).slice(0, 8).map((p) => (
                  <div key={p.dataKey} className="a-tip-row">
                    <i style={{ background: byKey[p.dataKey]?.color }} /><span>{byKey[p.dataKey]?.label}</span><strong>{format(p.value, true)}</strong>
                  </div>
                ))}
              </TipBox>
            ) : null} />
          {series.map((s) => (
            <Line key={s.key} type="monotone" dataKey={s.key} name={s.label} stroke={s.color} connectNulls={false}
              strokeWidth={focus === s.key ? 3.5 : 2.5} strokeOpacity={focus && focus !== s.key ? 0.15 : 1}
              dot={false} activeDot={{ r: 5, cursor: onSeriesClick ? 'pointer' : 'default', onClick: () => onSeriesClick?.(s.key) }}
              style={{ cursor: onSeriesClick ? 'pointer' : 'default' }}
              onMouseEnter={() => onFocus?.(s.key)} onMouseLeave={() => onFocus?.(null)} onClick={() => onSeriesClick?.(s.key)} />
          ))}
        </RLineChart>
      </ResponsiveContainer>
    </div>
  );
}

export function BarChart({ items, format = (v) => v, height = 260, onBarClick, color = '#465fff', detail }) {
  const [hover, setHover] = useState(null);
  if (!items.length) return <div className="a-empty">Chưa có dữ liệu trong khoảng này</div>;
  return (
    <div style={{ height }}>
      <ResponsiveContainer width="100%" height="100%">
        <RBarChart data={items} margin={{ top: 10, right: 12, left: 0, bottom: 0 }} onMouseLeave={() => setHover(null)}>
          <CartesianGrid stroke={GRID} vertical={false} />
          <XAxis dataKey="label" tick={AXIS} axisLine={false} tickLine={false} minTickGap={8} interval="preserveStartEnd" />
          <YAxis tickFormatter={(v) => format(v)} tick={AXIS} axisLine={false} tickLine={false} width={64} />
          <Tooltip cursor={{ fill: 'rgba(70, 95, 255, 0.06)' }}
            content={({ active, payload }) => active && payload?.length ? (
              <TipBox title={payload[0].payload.title || payload[0].payload.label} hint={onBarClick ? 'Bấm để xem chi tiết' : null}>
                {format(payload[0].value, true)}
                {detail && <div>{detail(payload[0].payload)}</div>}
              </TipBox>
            ) : null} />
          <Bar dataKey="value" radius={[6, 6, 0, 0]} maxBarSize={44} style={{ cursor: onBarClick ? 'pointer' : 'default' }}
            onClick={(d) => onBarClick?.(d.payload ?? d)} onMouseEnter={(_, i) => setHover(i)}>
            {items.map((it, i) => (
              <Cell key={it.key} fill={it.color || color} fillOpacity={hover == null || hover === i ? 1 : 0.45} />
            ))}
          </Bar>
        </RBarChart>
      </ResponsiveContainer>
    </div>
  );
}

export function Sparkline({ values, color = '#465fff', width = 96, height = 28 }) {
  const data = values.map((v, i) => ({ i, v }));
  return (
    <div style={{ width, height }}>
      <ResponsiveContainer width="100%" height="100%">
        <RLineChart data={data} margin={{ top: 3, right: 2, left: 2, bottom: 3 }}>
          <Line type="monotone" dataKey="v" stroke={color} strokeWidth={2} dot={false} isAnimationActive={false} />
        </RLineChart>
      </ResponsiveContainer>
    </div>
  );
}

export function GroupedBarChart({ labels, series, format = (v) => v, height = 280, stacked, labelOf = (l) => l, onSeriesClick }) {
  const [focus, setFocus] = useState(null);
  if (!labels.length || !series.length) return <div className="a-empty">Chưa có dữ liệu trong khoảng này</div>;
  const data = labels.map((l, i) => Object.fromEntries([['x', l], ...series.map((s) => [s.key, s.values[i] ?? 0])]));
  const byKey = Object.fromEntries(series.map((s) => [s.key, s]));
  return (
    <div>
      <div style={{ height }}>
        <ResponsiveContainer width="100%" height="100%">
          <RBarChart data={data} margin={{ top: 10, right: 12, left: 0, bottom: 0 }}>
            <CartesianGrid stroke={GRID} vertical={false} />
            <XAxis dataKey="x" tickFormatter={(v) => labelOf(v)} tick={AXIS} axisLine={false} tickLine={false} />
            <YAxis tickFormatter={(v) => format(v)} tick={AXIS} axisLine={false} tickLine={false} width={64} />
            <Tooltip cursor={{ fill: 'rgba(70, 95, 255, 0.06)' }}
              content={({ active, payload, label }) => {
                if (!active || !payload?.length) return null;
                const total = payload.reduce((n, p) => n + (p.value || 0), 0);
                return (
                  <TipBox title={labelOf(label, true)} hint={onSeriesClick ? 'Bấm vào cột để xem chi tiết' : null}>
                    {[...payload].sort((a, b) => b.value - a.value).map((p) => (
                      <div key={p.dataKey} className="a-tip-row">
                        <i style={{ background: byKey[p.dataKey]?.color }} /><span>{byKey[p.dataKey]?.label}</span>
                        <strong>{format(p.value, true)}{stacked && total ? ` · ${((p.value / total) * 100).toFixed(0)}%` : ''}</strong>
                      </div>
                    ))}
                    {stacked && <div className="a-tip-row"><i /><span>Tổng</span><strong>{format(total, true)}</strong></div>}
                  </TipBox>
                );
              }} />
            {series.map((s, i) => (
              <Bar key={s.key} dataKey={s.key} name={s.label} fill={s.color} stackId={stacked ? 'a' : undefined} maxBarSize={stacked ? 56 : 28}
                radius={stacked ? (i === series.length - 1 ? [6, 6, 0, 0] : 0) : [5, 5, 0, 0]}
                fillOpacity={focus && focus !== s.key ? 0.25 : 1} style={{ cursor: onSeriesClick ? 'pointer' : 'default' }}
                onMouseEnter={() => setFocus(s.key)} onMouseLeave={() => setFocus(null)} onClick={() => onSeriesClick?.(s.key)} />
            ))}
          </RBarChart>
        </ResponsiveContainer>
      </div>
      <div className="a-legend-chips">
        {series.map((s) => (
          <button key={s.key} type="button" className={`a-chip-btn ${focus === s.key ? 'on' : ''}`}
            onMouseEnter={() => setFocus(s.key)} onMouseLeave={() => setFocus(null)} onClick={() => onSeriesClick?.(s.key)}>
            <i style={{ background: s.color }} />{s.label}
          </button>
        ))}
      </div>
    </div>
  );
}
