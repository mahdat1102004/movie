import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { Building2, MapPin, Phone, Ticket } from 'lucide-react';
import { catalogApi } from '../api/catalog';
import { errorMessage } from '../api/client';
import './cinemas.css';

export default function CinemasPage() {
  const [cinemas, setCinemas] = useState(null);
  const [rooms, setRooms] = useState({});
  const [city, setCity] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    catalogApi.cinemas()
      .then((list) => {
        setCinemas(list);
        list.forEach((c) => catalogApi.roomsByCinema(c.id)
          .then((r) => setRooms((prev) => ({ ...prev, [c.id]: r.filter((x) => x.active) })))
          .catch(() => {}));
      })
      .catch((err) => setError(errorMessage(err)));
  }, []);

  const cities = useMemo(() => [...new Set((cinemas || []).map((c) => c.city))], [cinemas]);
  const shown = (cinemas || []).filter((c) => !city || c.city === city);

  return (
    <section>
      <div className="cinema-page-head">
        <h1 className="section-title"><Building2 size={30} /> Hệ thống rạp</h1>
        <p className="muted">Chọn rạp gần bạn để xem lịch chiếu và đặt vé</p>
      </div>
      {error && <p className="alert error">{error}</p>}
      {cities.length > 1 && (
        <div className="chips" style={{ justifyContent: 'center' }}>
          {['', ...cities].map((c) => (
            <button key={c || 'all'} className={`chip ${city === c ? 'chip-active' : ''}`} onClick={() => setCity(c)}>
              {c || 'Tất cả'}
            </button>
          ))}
        </div>
      )}
      {!cinemas && !error && <p className="muted center">Đang tải danh sách rạp...</p>}
      {cinemas && !shown.length && <p className="muted center">Chưa có rạp nào.</p>}
      <div className="cinema-grid">
        {shown.map((c) => (
          <Link key={c.id} to={`/cinemas/${c.id}`} className="cinema-card">
            <div className="cinema-card-top">
              <span className="cinema-icon"><Building2 size={26} /></span>
              <div>
                <h3>{c.name}</h3>
                <span className="chip">{c.city}</span>
              </div>
            </div>
            <p className="cinema-line"><MapPin size={16} /> {c.address}, {c.city}</p>
            {c.hotline && <p className="cinema-line"><Phone size={16} /> Hotline {c.hotline}</p>}
            {rooms[c.id] && (
              <div className="cinema-rooms">
                {rooms[c.id].map((r) => <span key={r.id} className="cinema-room-tag">{r.name} · {r.totalSeats} ghế</span>)}
              </div>
            )}
            <span className="btn btn-yellow btn-sm"><Ticket size={15} /> Xem lịch chiếu</span>
          </Link>
        ))}
      </div>
    </section>
  );
}
