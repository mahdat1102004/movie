import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { CalendarClock, ChartNoAxesCombined, Search, UserRound } from 'lucide-react';
import { adminApi } from '../../api/admin';
import { errorMessage } from '../../api/client';
import { money } from '../../utils/format';
import { Alert, BookingStatusBadge, Modal, PageHead } from '../ui';
import { BOOKING_STATUS_LABEL, dateTime } from '../format';
import { useStatsModal } from '../statsModal';

const PAGE_SIZE = 15;

export default function Bookings() {
  const [params, setParams] = useSearchParams();
  const keyword = params.get('keyword') || '';
  const status = params.get('status') || '';
  const page = Number(params.get('page') || 0);
  const [text, setText] = useState(keyword);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const openId = params.get('open');
  const detail = openId ? data?.content.find((b) => b.id === openId) ?? null : null;
  const { openMovie, openCinema, modal } = useStatsModal();

  useEffect(() => { setText(keyword); }, [keyword]);

  useEffect(() => {
    const t = setTimeout(() => {
      if (text !== keyword) {
        const next = new URLSearchParams(params);
        if (text) next.set('keyword', text); else next.delete('keyword');
        next.delete('page');
        setParams(next, { replace: true });
      }
    }, 350);
    return () => clearTimeout(t);
  }, [text, keyword, params, setParams]);

  useEffect(() => {
    setError('');
    adminApi.bookings({ keyword: keyword || undefined, status: status || undefined, page, size: PAGE_SIZE })
      .then(setData)
      .catch((e) => setError(errorMessage(e)));
  }, [keyword, status, page]);

  const update = (key, value) => {
    const next = new URLSearchParams(params);
    if (value === '' || value == null) next.delete(key); else next.set(key, value);
    if (key !== 'page' && key !== 'open') next.delete('page');
    setParams(next);
  };
  const setDetail = (b) => update('open', b?.id);

  return (
    <>
      <PageHead title="Lịch sử đặt vé" />
      <Alert error={error} />
      <div className="a-card">
        <div className="a-card-head">
          <div>
            <h3>Tất cả đơn đặt vé</h3>
            <p>{data ? `${data.totalElements} đơn` : 'Đang tải...'}</p>
          </div>
          <div className="a-toolbar">
            <div className="a-tabs">
              <button className={!status ? 'on' : ''} onClick={() => update('status', '')}>Tất cả</button>
              {Object.entries(BOOKING_STATUS_LABEL).map(([k, v]) => (
                <button key={k} className={status === k ? 'on' : ''} onClick={() => update('status', k)}>{v}</button>
              ))}
            </div>
            <div className="a-search">
              <Search size={16} />
              <input placeholder="Mã đơn, khách hàng, phim, rạp" value={text} onChange={(e) => setText(e.target.value)} />
            </div>
          </div>
        </div>
        <div className="a-card-body" style={{ padding: '16px 0 0' }}>
          <div className="a-table-wrap">
            <table className="a-table">
              <thead>
                <tr>
                  <th>Mã đơn</th><th>Khách hàng</th><th>Phim</th><th>Suất chiếu</th><th>Ghế</th>
                  <th className="num">Tổng tiền</th><th>Trạng thái</th><th>Thời gian đặt</th>
                </tr>
              </thead>
              <tbody>
                {data?.content.map((b) => (
                  <tr key={b.id} className="a-row-click" tabIndex={0} title="Xem chi tiết đơn" onClick={() => setDetail(b)} onKeyDown={(e) => e.key === 'Enter' && setDetail(b)}>
                    <td className="a-mono">{b.id.slice(0, 8).toUpperCase()}</td>
                    <td className="a-strong">{b.userName || <span className="a-sub">{b.userId.slice(0, 8)}</span>}</td>
                    <td>{b.movieTitle}</td>
                    <td>{dateTime(b.startTime)}<div className="a-sub">{b.cinemaName} · {b.roomName}</div></td>
                    <td>{b.seats.join(', ')}<div className="a-sub">{b.tickets}</div></td>
                    <td className="num a-strong">{money(b.totalPrice)}</td>
                    <td><BookingStatusBadge value={b.status} /></td>
                    <td>{dateTime(b.createdAt)}</td>
                  </tr>
                ))}
                {data && !data.content.length && <tr><td colSpan={8} className="a-empty">Không có đơn nào khớp bộ lọc</td></tr>}
              </tbody>
            </table>
          </div>
          {data && data.totalPages > 1 && (
            <div className="a-pager">
              <span>Trang {data.page + 1} / {data.totalPages}</span>
              <div className="a-pager-btns">
                <button className="a-btn outline sm" disabled={page === 0} onClick={() => update('page', page - 1)}>Trước</button>
                <button className="a-btn outline sm" disabled={data.last} onClick={() => update('page', page + 1)}>Sau</button>
              </div>
            </div>
          )}
        </div>
      </div>

      {detail && (
        <Modal size="sm" title={`Đơn ${detail.id.slice(0, 8).toUpperCase()}`} subtitle={`Đặt lúc ${dateTime(detail.createdAt)}`} onClose={() => setDetail(null)}
          footer={(
            <>
              <button type="button" className="a-btn outline sm" onClick={() => setParams({ keyword: detail.userId })}><UserRound size={15} /> Các đơn của khách</button>
              <Link className="a-btn outline sm" to={`/admin/showtimes?from=${detail.startTime.slice(0, 10)}&to=${detail.startTime.slice(0, 10)}&movieId=${detail.movieId}&status=`}><CalendarClock size={15} /> Suất chiếu</Link>
              <button type="button" className="a-btn sm" onClick={() => openMovie(detail.movieId)}><ChartNoAxesCombined size={15} /> Thống kê phim</button>
            </>
          )}>
          <table className="a-table">
            <tbody>
              <tr><td>Mã đầy đủ</td><td className="a-mono">{detail.id}</td></tr>
              <tr><td>Khách hàng</td><td className="a-strong">{detail.userName || '-'}<div className="a-sub a-mono">{detail.userId}</div></td></tr>
              <tr><td>Phim</td><td><button type="button" className="a-link-text a-strong" title="Xem doanh thu phim theo rạp" onClick={() => openMovie(detail.movieId)}>{detail.movieTitle}</button></td></tr>
              <tr><td>Suất chiếu</td><td>{dateTime(detail.startTime)}<div className="a-sub"><button type="button" className="a-link-text" title="Xem tỷ trọng phim ở rạp" onClick={() => openCinema(detail.cinemaName)}>{detail.cinemaName}</button> · {detail.roomName}</div></td></tr>
              <tr><td>Ghế</td><td>{detail.seats.join(', ')}</td></tr>
              <tr><td>Loại vé</td><td>{detail.tickets || '-'}</td></tr>
              <tr><td>Tổng tiền</td><td className="a-strong">{money(detail.totalPrice)}</td></tr>
              <tr><td>Trạng thái</td><td><BookingStatusBadge value={detail.status} /></td></tr>
              {detail.cancelReason && <tr><td>Ghi chú</td><td>{detail.cancelReason}</td></tr>}
            </tbody>
          </table>
        </Modal>
      )}
      {modal}
    </>
  );
}
