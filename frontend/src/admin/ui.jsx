import { useEffect } from 'react';
import { ChevronRight, X } from 'lucide-react';
import { BOOKING_STATUS, MOVIE_STATUS, SHOWTIME_STATUS } from './format';

export function PageHead({ title, children }) {
  return (
    <div className="a-page-head">
      <h1>{title}</h1>
      {children ?? (
        <nav className="a-breadcrumb">
          <span>Quản trị</span>
          <ChevronRight size={14} />
          <b>{title}</b>
        </nav>
      )}
    </div>
  );
}

export function Modal({ title, subtitle, onClose, children, footer, size }) {
  useEffect(() => {
    const onKey = (e) => e.key === 'Escape' && onClose();
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onClose]);

  return (
    <div className="a-modal-back" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className={`a-modal ${size || ''}`} role="dialog" aria-modal="true">
        <div className="a-modal-head">
          <div>
            <h2>{title}</h2>
            {subtitle && <p>{subtitle}</p>}
          </div>
          <button type="button" className="a-act" onClick={onClose} aria-label="Đóng"><X size={18} /></button>
        </div>
        <div className="a-modal-body">{children}</div>
        {footer && <div className="a-modal-foot">{footer}</div>}
      </div>
    </div>
  );
}

export function Alert({ error, success }) {
  if (error) return <div className="a-alert error">{error}</div>;
  if (success) return <div className="a-alert success">{success}</div>;
  return null;
}

function StatusBadge({ map, value }) {
  const [tone, label] = map[value] || ['', value];
  return <span className={`a-badge ${tone}`}>{label}</span>;
}

export function MovieStatusBadge({ value }) {
  return <StatusBadge map={MOVIE_STATUS} value={value} />;
}

export function BookingStatusBadge({ value }) {
  return <StatusBadge map={BOOKING_STATUS} value={value} />;
}

export function ShowtimeStatusBadge({ value }) {
  return <StatusBadge map={SHOWTIME_STATUS} value={value} />;
}

export function FormatBadge({ value }) {
  const tone = value === '3D' ? 'brand' : value === 'IMAX' ? 'warning' : '';
  return <span className={`a-badge ${tone}`}>{value || '2D'}</span>;
}
