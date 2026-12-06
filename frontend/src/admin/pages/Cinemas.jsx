import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { Building2, CalendarClock, ChartNoAxesCombined, Pencil, Plus, Trash2 } from 'lucide-react';
import { adminApi } from '../../api/admin';
import { errorMessage } from '../../api/client';
import { Alert, Modal, PageHead } from '../ui';
import { useStatsModal } from '../statsModal';

function CinemaForm({ cinema, onClose, onSaved }) {
  const [form, setForm] = useState({
    name: cinema?.name || '', address: cinema?.address || '', city: cinema?.city || '', hotline: cinema?.hotline || '',
  });
  const [error, setError] = useState('');
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  const submit = async (e) => {
    e.preventDefault();
    try {
      if (cinema) await adminApi.updateCinema(cinema.id, form);
      else await adminApi.createCinema(form);
      onSaved(cinema ? 'Đã cập nhật rạp' : 'Đã thêm rạp mới');
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  return (
    <Modal size="sm" title={cinema ? 'Sửa thông tin rạp' : 'Thêm rạp'} onClose={onClose}
      footer={(
        <>
          <button type="button" className="a-btn outline" onClick={onClose}>Hủy</button>
          <button type="submit" form="cinema-form" className="a-btn">Lưu</button>
        </>
      )}
    >
      <Alert error={error} />
      <form id="cinema-form" className="a-form-grid" onSubmit={submit}>
        <label className="full">Tên rạp *<input required value={form.name} onChange={set('name')} /></label>
        <label className="full">Địa chỉ *<input required value={form.address} onChange={set('address')} /></label>
        <label>Thành phố *<input required value={form.city} onChange={set('city')} /></label>
        <label>Hotline<input value={form.hotline} onChange={set('hotline')} /></label>
      </form>
    </Modal>
  );
}

function RoomForm({ cinema, room, onClose, onSaved }) {
  const [form, setForm] = useState({ name: room?.name || '', rowCount: 8, columnCount: 12, vipRows: 2, coupleRows: 1 });
  const [error, setError] = useState('');
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));
  const normal = form.rowCount - form.vipRows - form.coupleRows;
  const total = normal * form.columnCount + form.vipRows * form.columnCount + form.coupleRows * Math.floor(form.columnCount / 2);

  const submit = async (e) => {
    e.preventDefault();
    try {
      if (room) {
        await adminApi.renameRoom(room.id, form.name);
      } else {
        await adminApi.createRoom({
          cinemaId: cinema.id, name: form.name, rowCount: Number(form.rowCount), columnCount: Number(form.columnCount),
          vipRows: Number(form.vipRows), coupleRows: Number(form.coupleRows),
        });
      }
      onSaved(room ? 'Đã đổi tên phòng' : 'Đã thêm phòng chiếu');
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  return (
    <Modal size="sm" title={room ? 'Đổi tên phòng' : `Thêm phòng cho ${cinema.name}`}
      subtitle={room ? null : 'Ghế được sinh tự động: các hàng cuối là VIP, hàng cuối cùng là ghế đôi'}
      onClose={onClose}
      footer={(
        <>
          <button type="button" className="a-btn outline" onClick={onClose}>Hủy</button>
          <button type="submit" form="room-form" className="a-btn">Lưu</button>
        </>
      )}
    >
      <Alert error={error} />
      <form id="room-form" className="a-form-grid" onSubmit={submit}>
        <label className="full">Tên phòng *<input required value={form.name} onChange={set('name')} placeholder="Phòng 5" /></label>
        {!room && (
          <>
            <label>Số hàng (3 - 26)<input type="number" min="3" max="26" value={form.rowCount} onChange={set('rowCount')} /></label>
            <label>Ghế mỗi hàng (4 - 30)<input type="number" min="4" max="30" value={form.columnCount} onChange={set('columnCount')} /></label>
            <label>Số hàng VIP<input type="number" min="0" value={form.vipRows} onChange={set('vipRows')} /></label>
            <label>Số hàng ghế đôi<input type="number" min="0" value={form.coupleRows} onChange={set('coupleRows')} /></label>
            <div className="full a-hint">Tổng cộng khoảng {total > 0 ? total : 0} ghế</div>
          </>
        )}
      </form>
    </Modal>
  );
}

function SeatPreview({ roomId }) {
  const [map, setMap] = useState(null);
  useEffect(() => { adminApi.seatMap(roomId).then(setMap).catch(() => null); }, [roomId]);
  if (!map) return <div className="a-seats" style={{ height: 90 }} />;
  return (
    <div className="a-seats" style={{ gridTemplateColumns: `repeat(${map.columnCount}, 1fr)` }}>
      <div className="a-screen" style={{ gridColumn: `1 / -1` }} />
      {map.seats.map((s) => (
        <span key={s.id} className={`a-seat ${s.seatType}`}
          style={{ gridRow: s.gridRow + 1, gridColumn: s.seatType === 'COUPLE' ? `${s.gridColumn} / span 2` : s.gridColumn }} />
      ))}
    </div>
  );
}

export default function Cinemas() {
  const [cinemas, setCinemas] = useState([]);
  const [rooms, setRooms] = useState([]);
  const [params, setParams] = useSearchParams();
  const roomFocus = params.get('room');
  const { openCinema, modal } = useStatsModal();
  const [cinemaForm, setCinemaForm] = useState(null);
  const [roomForm, setRoomForm] = useState(null);
  const [removing, setRemoving] = useState(null);
  const [msg, setMsg] = useState({});

  const load = useCallback(() => {
    adminApi.cinemas().then((list) => {
      setCinemas(list);
    }).catch((e) => setMsg({ error: errorMessage(e) }));
    adminApi.rooms().then(setRooms).catch(() => null);
  }, []);

  useEffect(() => { load(); }, [load]);

  const selected = params.get('id') || cinemas[0]?.id || null;
  const setSelected = (id) => setParams({ id });
  const cinema = cinemas.find((c) => c.id === selected);

  useEffect(() => {
    if (roomFocus && rooms.length) document.getElementById(`room-${roomFocus}`)?.scrollIntoView({ behavior: 'smooth', block: 'center' });
  }, [roomFocus, rooms.length]);
  const cinemaRooms = rooms.filter((r) => r.cinemaId === selected);
  const done = (text) => { setCinemaForm(null); setRoomForm(null); setMsg({ success: text }); load(); };

  const confirmRemove = async () => {
    try {
      if (removing.kind === 'cinema') await adminApi.deactivateCinema(removing.item.id);
      else await adminApi.deleteRoom(removing.item.id);
      setMsg({ success: removing.kind === 'cinema' ? 'Đã ngừng hoạt động rạp' : 'Đã xóa phòng (phòng đã có suất chiếu sẽ chuyển sang ngừng hoạt động)' });
      load();
    } catch (e) {
      setMsg({ error: errorMessage(e) });
    }
    setRemoving(null);
  };

  return (
    <>
      <PageHead title="Rạp & phòng chiếu" />
      <Alert {...msg} />
      <div className="a-split">
        <div className="a-card">
          <div className="a-card-head" style={{ paddingBottom: 16 }}>
            <div><h3>Rạp</h3><p>{cinemas.length} rạp</p></div>
            <button className="a-btn sm" onClick={() => setCinemaForm({})}><Plus size={16} /> Thêm rạp</button>
          </div>
          {cinemas.map((c) => (
            <div key={c.id} className={`a-list-item ${c.id === selected ? 'on' : ''}`} role="button" tabIndex={0}
              onClick={() => setSelected(c.id)} onKeyDown={(e) => e.key === 'Enter' && setSelected(c.id)}>
              <div className="a-metric-icon" style={{ width: 40, height: 40 }}><Building2 size={18} /></div>
              <div style={{ flex: 1, minWidth: 0 }}>
                <div className="a-strong">{c.name}</div>
                <div className="a-sub">{c.city} · {rooms.filter((r) => r.cinemaId === c.id && r.active).length} phòng</div>
              </div>
              {!c.active && <span className="a-badge">Ngừng</span>}
            </div>
          ))}
        </div>

        <div className="a-card">
          {cinema ? (
            <>
              <div className="a-card-head">
                <div>
                  <h3>{cinema.name}</h3>
                  <p>{cinema.address}, {cinema.city}{cinema.hotline ? ` · Hotline ${cinema.hotline}` : ''}</p>
                </div>
                <div className="a-toolbar">
                  <button className="a-btn outline sm" onClick={() => openCinema(cinema.name)}><ChartNoAxesCombined size={15} /> Thống kê rạp</button>
                  <Link className="a-btn outline sm" to={`/admin/showtimes?cinemaId=${cinema.id}`}><CalendarClock size={15} /> Suất chiếu</Link>
                  <button className="a-btn outline sm" onClick={() => setCinemaForm(cinema)}><Pencil size={15} /> Sửa rạp</button>
                  {cinema.active && (
                    <button className="a-btn outline sm" onClick={() => setRemoving({ kind: 'cinema', item: cinema })}><Trash2 size={15} /> Ngừng hoạt động</button>
                  )}
                  <button className="a-btn sm" disabled={!cinema.active} onClick={() => setRoomForm({})}><Plus size={16} /> Thêm phòng</button>
                </div>
              </div>
              <div className="a-card-body">
                <div className="a-room-grid">
                  {cinemaRooms.map((r) => (
                    <div key={r.id} id={`room-${r.id}`} className={`a-room ${r.active ? '' : 'off'} ${r.id === roomFocus ? 'focus' : ''}`}>
                      <div className="a-room-top">
                        <div>
                          <div className="a-strong">{r.name}</div>
                          <div className="a-sub">{r.rowCount} hàng × {r.columnCount} cột</div>
                        </div>
                        {r.active ? (
                          <div className="a-actions">
                            <button className="a-act" title="Đổi tên" onClick={() => setRoomForm(r)}><Pencil size={15} /></button>
                            <button className="a-act danger" title="Xóa phòng" onClick={() => setRemoving({ kind: 'room', item: r })}><Trash2 size={15} /></button>
                          </div>
                        ) : <span className="a-badge">Ngừng</span>}
                      </div>
                      <SeatPreview roomId={r.id} />
                      <div className="a-legend">
                        <span><i style={{ background: '#d0d5dd' }} />Thường</span>
                        <span><i style={{ background: '#f79009' }} />VIP</span>
                        <span><i style={{ background: '#ee46bc' }} />Ghế đôi</span>
                      </div>
                    </div>
                  ))}
                  {!cinemaRooms.length && <div className="a-empty">Rạp chưa có phòng chiếu</div>}
                </div>
              </div>
            </>
          ) : <div className="a-empty">Chưa có rạp nào</div>}
        </div>
      </div>

      {cinemaForm && <CinemaForm cinema={cinemaForm.id ? cinemaForm : null} onClose={() => setCinemaForm(null)} onSaved={done} />}
      {roomForm && cinema && <RoomForm cinema={cinema} room={roomForm.id ? roomForm : null} onClose={() => setRoomForm(null)} onSaved={done} />}
      {removing && (
        <Modal size="sm" title={removing.kind === 'cinema' ? 'Ngừng hoạt động rạp?' : 'Xóa phòng chiếu?'} onClose={() => setRemoving(null)}
          footer={(
            <>
              <button className="a-btn outline" onClick={() => setRemoving(null)}>Hủy</button>
              <button className="a-btn danger" onClick={confirmRemove}>Xác nhận</button>
            </>
          )}
        >
          <p style={{ margin: 0, color: 'var(--a-gray-600)' }}>
            {removing.kind === 'cinema'
              ? <>Rạp <b>{removing.item.name}</b> sẽ không hiện cho khách nữa và không tạo được suất chiếu mới.</>
              : <>Phòng <b>{removing.item.name}</b> sẽ bị xóa. Nếu phòng đã có suất chiếu thì chỉ chuyển sang ngừng hoạt động.</>}
          </p>
        </Modal>
      )}
      {modal}
    </>
  );
}
