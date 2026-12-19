import { money } from '../utils/format';
import { Sofa } from 'lucide-react';

const SEAT_W = 34;
const AISLE_W = 16;
const LABEL_W = 24;

const TYPE_CLASS = { VIP: 'seat-vip', COUPLE: 'seat-couple' };

function layoutOf(columnCount) {
  const side = columnCount >= 10 ? 2 : 0;
  const aisles = side ? [side, columnCount - side] : [];
  const tracks = [`${LABEL_W}px`];
  const position = [0];
  for (let c = 1; c <= columnCount; c++) {
    tracks.push(`${SEAT_W}px`);
    position[c] = tracks.length;
    if (aisles.includes(c) && c < columnCount) tracks.push(`${AISLE_W}px`);
  }
  tracks.push(`${LABEL_W}px`);
  return { template: tracks.join(' '), position, lastTrack: tracks.length };
}

const STATUS_HINT = { HELD: 'đang có người giữ', PAYING: 'đang có người thanh toán', BOOKED: 'đã bán' };

export default function SeatMap({ seats, columnCount, selected, bookable, onToggle }) {
  const maxColumn = Math.max(columnCount || 0, ...seats.map((s) => s.gridColumn + (s.seatType === 'COUPLE' ? 1 : 0)));
  const { template, position, lastTrack } = layoutOf(maxColumn);

  const rows = new Map();
  seats.forEach((s) => !rows.has(s.gridRow) && rows.set(s.gridRow, s.rowName));
  const firstCoupleRow = Math.min(...seats.filter((s) => s.seatType === 'COUPLE').map((s) => s.gridRow));

  const rowStyle = (gridRow) => (gridRow === firstCoupleRow ? { marginTop: 14 } : undefined);

  return (
    <div className="seat-grid" style={{ gridTemplateColumns: template }}>
      {[...rows.entries()].flatMap(([gridRow, name]) => [
        <span key={`l${gridRow}`} className="row-label" style={{ gridRow, gridColumn: 1, ...rowStyle(gridRow) }}>{name}</span>,
        <span key={`r${gridRow}`} className="row-label" style={{ gridRow, gridColumn: lastTrack, ...rowStyle(gridRow) }}>{name}</span>,
      ])}
      {seats.map((s) => {
        const isSelected = selected.includes(s.id);
        const isCouple = s.seatType === 'COUPLE';
        const start = position[s.gridColumn];
        const end = isCouple ? position[s.gridColumn + 1] ?? start : start;
        const cls = ['seat', TYPE_CLASS[s.seatType] || 'seat-normal',
          isSelected ? 'seat-selected' : `seat-${s.status.toLowerCase()}`].join(' ');
        return (
          <button
            key={s.id}
            className={cls}
            style={{ gridRow: s.gridRow, gridColumn: `${start} / ${end + 1}`, ...rowStyle(s.gridRow) }}
            title={`${isCouple ? 'Ghế đôi' : s.seatType === 'VIP' ? 'Ghế VIP' : 'Ghế thường'} ${s.seatLabel} · ${STATUS_HINT[s.status] ?? money(s.price)}`}
            disabled={s.status !== 'AVAILABLE' || !bookable}
            onClick={() => onToggle(s)}
          >
            {isCouple ? <><Sofa size={14} strokeWidth={2.25} /><span>{s.seatLabel}</span></> : s.seatLabel}
          </button>
        );
      })}
    </div>
  );
}
