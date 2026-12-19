import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { Building2, CalendarClock, ChartNoAxesCombined, Copy, Pencil, Plus, Trash2 } from 'lucide-react';
import { adminApi } from '../../api/admin';
import { errorMessage } from '../../api/client';
import { Alert, Modal, PageHead } from '../ui';
import { useStatsModal } from '../statsModal';

const CLONE_DAYS = [7, 14, 30];

function cloneMessage(r) {
  const parts = [`${r.roomsCreated} phòng (${r.seatsCreated} ghế)`];
  if (r.roomsReused) parts.push(`dùng lại ${r.roomsReused} phòng trùng tên`);
  parts.push(`${r.showtimesCreated} suất chiếu`);
  if (r.showtimesSkipped) parts.push(`bỏ qua ${r.showtimesSkipped} suất trùng giờ`);
  return `Đã nhân bản: ${parts.join(', ')}`;
}

function CloneFields({ value, onChange, sources, optional }) {
  const set = (k) => (e) => onChange({ ...value, [k]: e.target.type === 'checkbox' ? e.target.checked : e.target.value });
  return (
    <>
      <label className="full">Nhân bản từ rạp có sẵn{optional ? '' : ' *'}
        <select value={value.sourceId} onChange={set('sourceId')} required={!optional}>
          {optional && <option value="">Không nhân bản, tự tạo phòng sau</option>}
          {!optional && <option value="" disabled>Chọn rạp mẫu</option>}
          {sources.map((c) => <option key={c.id} value={c.id}>{c.name} · {c.rooms} phòng</option>)}
        </select>
      </label>
      {value.sourceId && (
        <>
          <label className="a-check full">
            <input type="checkbox" checked={value.copyShowtimes} onChange={set('copyShowtimes')} />
            Chép luôn lịch suất chiếu sắp tới (cùng phim, giờ, giá, định dạng)
          </label>
          {value.copyShowtimes && (
            <label>Số ngày tới
              <select value={value.days} onChange={set('days')}>
                {CLONE_DAYS.map((d) => <option key={d} value={d}>{d} ngày</option>)}
              </select>
            </label>
          )}
          <p className="a-sub full">Phòng và sơ đồ ghế được chép y hệt rạp mẫu. Không tạo đơn hay doanh thu giả, số liệu chỉ lên khi khách đặt vé thật và được cộng chung vào thống kê toàn hệ thống.</p>
        </>
      )}
    </>
  );
}

function CinemaForm({ cinema, sources, onClose, onSaved }) {
  const [form, setForm] = useState({
    name: cinema?.name || '', address: cinema?.address || '', city: cinema?.city || '', hotline: cinema?.hotline || '',
  });
  const [clone, setClone] = useState({ sourceId: '', copyShowtimes: true, days: 7 });
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  const submit = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      if (cinema) {
        await adminApi.updateCinema(cinema.id, form);
        onSaved('Đã cập nhật rạp');
        return;
      }
      const created = await adminApi.createCinema(form);
      if (!clone.sourceId) {
        onSaved('Đã thêm rạp mới', created.id);
        return;
      }
      const result = await adminApi.cloneCinema(created.id, { sourceCinemaId: clone.sourceId, copyShowtimes: clone.copyShowtimes, days: Number(clone.days) });
      onSaved(`Đã thêm rạp mới. ${cloneMessage(result)}`, created.id);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal size="sm" title={cinema ? 'Sửa thông tin rạp' : 'Thêm rạp'} onClose={onClose}
      footer={(
        <>
          <button type="button" className="a-btn outline" onClick={onClose}>Hủy</button>
          <button type="submit" form="cinema-form" className="a-btn" disabled={saving}>{saving ? 'Đang lưu...' : 'Lưu'}</button>
        </>
      )}
    >
      <Alert error={error} />
      <form id="cinema-form" className="a-form-grid" onSubmit={submit}>
        <label className="full">Tên rạp *<input required value={form.name} onChange={set('name')} /></label>
        <label className="full">Địa chỉ *<input required value={form.address} onChange={set('address')} /></label>
        <label>Thành phố *<input required value={form.city} onChange={set('city')} /></label>
        <label>Hotline<input value={form.hotline} onChange={set('hotline')} /></label>
        {!cinema && sources.length > 0 && <CloneFields value={clone} onChange={setClone} sources={sources} optional />}
      </form>
    </Modal>
  );
}

function CloneForm({ cinema, sources, onClose, onSaved }) {
  const [clone, setClone] = useState({ sourceId: '', copyShowtimes: true, days: 7 });
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      const result = await adminApi.cloneCinema(cinema.id, { sourceCinemaId: clone.sourceId, copyShowtimes: clone.copyShowtimes, days: Number(clone.days) });
      onSaved(cloneMessage(result));
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal size="sm" title={`Nhân bản vào ${cinema.name}`} onClose={onClose}
      footer={(
        <>
          <button type="button" className="a-btn outline" onClick={onClose}>Hủy</button>
          <button type="submit" form="clone-form" className="a-btn" disabled={saving}>{saving ? 'Đang nhân bản...' : 'Nhân bản'}</button>
        </>
      )}
    >
      <Alert error={error} />
      <p className="a-sub" style={{ marginBottom: 12 }}>Phòng trùng tên với phòng đã có sẽ được dùng lại, không tạo thêm. Suất trùng giờ trong cùng phòng sẽ bỏ qua.</p>
      <form id="clone-form" className="a-form-grid" onSubmit={submit}>
        <CloneFields value={clone} onChange={setClone} sources={sources} />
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
  const [cloning, setCloning] = useState(false);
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
  const done = (text, id) => {
    setCinemaForm(null);
    setRoomForm(null);
    setCloning(false);
    setMsg({ success: text });
    if (id) setSelected(id);
    load();
  };
  const sourcesFor = (targetId) => cinemas
    .filter((c) => c.active && c.id !== targetId)
    .map((c) => ({ id: c.id, name: c.name, rooms: rooms.filter((r) => r.cinemaId === c.id && r.active).length }))
    .filter((c) => c.rooms > 0);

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
                  {cinema.active && cinemaRooms.some((r) => r.active) && (
                    <Link className="a-btn outline sm" to={`/admin/showtimes?cinemaId=${cinema.id}&new=1`}><Plus size={15} /> Tạo suất chiếu</Link>
                  )}
                  {cinema.active && sourcesFor(cinema.id).length > 0 && (
                    <button className="a-btn outline sm" onClick={() => setCloning(true)}><Copy size={15} /> Nhân bản từ rạp khác</button>
                  )}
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

      {cinemaForm && <CinemaForm cinema={cinemaForm.id ? cinemaForm : null} sources={sourcesFor(null)} onClose={() => setCinemaForm(null)} onSaved={done} />}
      {cloning && cinema && <CloneForm cinema={cinema} sources={sourcesFor(cinema.id)} onClose={() => setCloning(false)} onSaved={done} />}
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
