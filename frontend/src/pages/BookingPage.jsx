import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { catalogApi } from '../api/catalog';
import { errorMessage } from '../api/client';
import Poster from '../components/Poster';
import { duration, fullDate, money, timeOf } from '../utils/format';

// Ngày 2: xác nhận suất chiếu đã chọn. Sơ đồ chọn ghế + giữ ghế làm ở Ngày 3.
export default function BookingPage() {
  const { showtimeId } = useParams();
  const [st, setSt] = useState(null);
  const [seatMap, setSeatMap] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    catalogApi.showtime(showtimeId)
      .then((s) => {
        setSt(s);
        return catalogApi.seatMap(s.roomId).then(setSeatMap);
      })
      .catch((err) => setError(errorMessage(err)));
  }, [showtimeId]);

  if (error) return <p className="alert error">{error}</p>;
  if (!st) return <p className="muted">Đang tải...</p>;

  const vip = seatMap?.seats.filter((s) => s.seatType === 'VIP').length ?? 0;

  return (
    <div className="booking">
      <aside className="card booking-summary">
        <Poster movie={{ title: st.movieTitle, posterUrl: st.moviePosterUrl, ageRating: st.movieAgeRating }} />
        <h2>{st.movieTitle}</h2>
        <table className="info">
          <tbody>
            <tr><th>Rạp</th><td>{st.cinemaName}</td></tr>
            <tr><th>Phòng</th><td>{st.roomName}</td></tr>
            <tr><th>Suất</th><td><b>{timeOf(st.startTime)}</b> · {fullDate(st.startTime)}</td></tr>
            <tr><th>Thời lượng</th><td>{duration(st.movieDuration)}</td></tr>
            <tr><th>Giá vé</th><td>{money(st.basePrice)} / ghế thường</td></tr>
          </tbody>
        </table>
      </aside>
      <section className="card">
        <h1>Chọn ghế</h1>
        {seatMap && (
          <p className="muted">
            Phòng có {seatMap.seats.length} ghế ({seatMap.rowCount} hàng × {seatMap.columnCount} ghế), trong đó {vip} ghế VIP.
          </p>
        )}
        <p className="alert info">Sơ đồ chọn ghế và giữ ghế sẽ hoàn thiện ở Ngày 3.</p>
        <Link to={`/movies/${st.movieId}`} className="btn btn-ghost">← Chọn suất khác</Link>
      </section>
    </div>
  );
}
