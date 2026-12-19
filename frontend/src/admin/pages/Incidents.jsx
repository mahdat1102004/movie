import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { CheckCheck, CircleAlert, ExternalLink, Play, RefreshCcw, RotateCcw, Search, ShieldCheck, Ticket, Undo2 } from 'lucide-react';
import { adminApi } from '../../api/admin';
import { errorMessage } from '../../api/client';
import { notifyIncidentsChanged } from '../incidentBadge';
import { money } from '../../utils/format';
import { Alert, Modal, PageHead } from '../ui';
import { dateTime } from '../format';
import { useLiveRefresh } from '../useLiveRefresh';

const GRAFANA_URL = import.meta.env.VITE_GRAFANA_URL || 'http://localhost:3001';
const PAGE_SIZE = 15;

const TYPES = {
  DLQ_MESSAGE: ['warning', 'Tin nhắn xử lý lỗi'],
  CHARGED_NO_SEAT: ['error', 'Trừ tiền, không có ghế'],
  REFUND_FAILED: ['error', 'Hoàn tiền thất bại'],
  STUCK_ORDER: ['warning', 'Đơn kẹt quá lâu'],
  AMOUNT_MISMATCH: ['error', 'Sai số tiền'],
};

const ACTIONS = {
  RETRY: { label: 'Thử lại', icon: RotateCcw, tone: '' },
  CONFIRM_MANUAL: { label: 'Xác nhận vé thủ công', icon: Ticket, tone: 'outline' },
  REFUND: { label: 'Hoàn tiền', icon: Undo2, tone: 'outline' },
  CLOSE: { label: 'Đóng sự cố', icon: CheckCheck, tone: 'outline' },
  NOTE: { label: 'Thêm ghi chú', icon: null, tone: 'outline' },
};

const ACTION_LOG = {
  CREATED: 'Tạo sự cố',
  RETRY: 'Thử lại',
  CONFIRM_MANUAL: 'Xác nhận vé thủ công',
  REFUND: 'Hoàn tiền',
  CLOSE: 'Đóng sự cố',
  NOTE: 'Ghi chú',
  RESOLVED: 'Đánh dấu đã xử lý',
  AUTO_RESOLVED: 'Hệ thống tự đóng',
};

const RUN_ACTION = {
  CONFIRMED: ['success', 'Xác nhận vé'],
  CANCELLED: ['warning', 'Hủy đơn, nhả ghế'],
  STILL_PENDING: ['', 'Đang chờ khách'],
  REPUBLISHED: ['info', 'Gửi lại sự kiện'],
  INCIDENT: ['error', 'Chuyển admin'],
  REFUNDED: ['brand', 'Hoàn tiền lại'],
  REFUND_FAILED: ['error', 'Hoàn tiền lỗi'],
  ERROR: ['error', 'Lỗi'],
};

const PAYMENT_STATUS = {
  PENDING: 'Chờ thanh toán',
  SUCCESS: 'Đã trả tiền',
  FAILED: 'Thất bại',
  EXPIRED: 'Hết hạn',
  REFUND_PENDING: 'Đang hoàn tiền',
  REFUNDED: 'Đã hoàn tiền',
  REFUND_FAILED: 'Hoàn tiền lỗi',
};

function Badge({ map, value }) {
  const [tone, label] = map[value] || ['', value];
  return <span className={`a-badge ${tone}`}>{label}</span>;
}

function grafanaLink(id) {
  return `${GRAFANA_URL}/d/cineticket-payments/?var-orderId=${encodeURIComponent(id)}&from=now-24h&to=now`;
}

function shortId(id) {
  return id ? id.slice(0, 8).toUpperCase() : '-';
}

export default function Incidents() {
  const [params, setParams] = useSearchParams();
  const view = params.get('view') === 'runs' ? 'runs' : 'incidents';
  const update = (key, value) => {
    const next = new URLSearchParams(params);
    if (value === '' || value == null) next.delete(key); else next.set(key, value);
    if (key !== 'page' && key !== 'open' && key !== 'run') next.delete('page');
    setParams(next);
  };

  return (
    <>
      <PageHead title="Sự cố cần xử lý">
        <div className="a-tabs">
          <button className={view === 'incidents' ? 'on' : ''} onClick={() => setParams({})}>Sự cố</button>
          <button className={view === 'runs' ? 'on' : ''} onClick={() => setParams({ view: 'runs' })}>Job đối soát</button>
        </div>
      </PageHead>
      {view === 'runs' ? <Runs params={params} update={update} /> : <IncidentList params={params} update={update} />}
    </>
  );
}

function IncidentList({ params, update }) {
  const status = params.get('status') || 'OPEN';
  const type = params.get('type') || '';
  const keyword = params.get('keyword') || '';
  const page = Number(params.get('page') || 0);
  const openId = params.get('open');
  const [text, setText] = useState(keyword);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const tick = useLiveRefresh();

  useEffect(() => {
    const t = setTimeout(() => text !== keyword && update('keyword', text.trim()), 350);
    return () => clearTimeout(t);
  }, [text]);

  const load = useCallback(() => {
    setError('');
    return adminApi.incidents({ status, type: type || undefined, keyword: keyword || undefined, page, size: PAGE_SIZE })
      .then(setData)
      .catch((e) => setError(errorMessage(e)));
  }, [status, type, keyword, page]);

  useEffect(() => { load(); }, [load, tick]);

  return (
    <>
      <Alert error={error} />
      <div className="a-card">
        <div className="a-card-head">
          <div>
            <h3>Danh sách sự cố</h3>
            <p>{data ? `${data.totalElements} sự cố` : 'Đang tải...'} · tự tạo từ hàng đợi lỗi, đơn trừ tiền không có ghế, hoàn tiền lỗi, đơn kẹt</p>
          </div>
          <div className="a-toolbar">
            <div className="a-tabs">
              {[['OPEN', 'Đang mở'], ['RESOLVED', 'Đã xử lý'], ['ALL', 'Tất cả']].map(([k, v]) => (
                <button key={k} className={status === k ? 'on' : ''} onClick={() => update('status', k === 'OPEN' ? '' : k)}>{v}</button>
              ))}
            </div>
            <select className="a-select" value={type} onChange={(e) => update('type', e.target.value)}>
              <option value="">Mọi loại</option>
              {Object.entries(TYPES).map(([k, [, v]]) => <option key={k} value={k}>{v}</option>)}
            </select>
            <div className="a-search">
              <Search size={16} />
              <input placeholder="Mã đơn, mã giao dịch, khách" value={text} onChange={(e) => setText(e.target.value)} />
            </div>
          </div>
        </div>
        <div className="a-card-body" style={{ padding: '16px 0 0' }}>
          <div className="a-table-wrap">
            <table className="a-table">
              <thead>
                <tr><th>#</th><th>Loại</th><th>Đơn / giao dịch</th><th>Khách hàng</th><th className="num">Số tiền</th><th>Lỗi</th><th>Lúc</th><th>Trạng thái</th></tr>
              </thead>
              <tbody>
                {data?.content.map((i) => (
                  <tr key={i.id} className="a-row-click" tabIndex={0} onClick={() => update('open', i.id)} onKeyDown={(e) => e.key === 'Enter' && update('open', i.id)}>
                    <td className="a-mono">{i.id}</td>
                    <td><Badge map={TYPES} value={i.type} /><div className="a-sub">{i.title}</div></td>
                    <td className="a-mono">{shortId(i.bookingId)}<div className="a-sub">{i.txnRef || i.sourceQueue || ''}</div></td>
                    <td className="a-strong">{i.userName || '-'}</td>
                    <td className="num">{i.amount != null ? money(i.amount) : '-'}</td>
                    <td className="a-clip" title={i.errorMessage}>{i.errorMessage}{i.occurrences > 1 && <span className="a-badge">x{i.occurrences}</span>}</td>
                    <td>{dateTime(i.createdAt)}</td>
                    <td>{i.status === 'OPEN' ? <span className="a-badge error">Đang mở</span> : <span className="a-badge success">Đã xử lý</span>}<div className="a-sub">{i.resolvedBy || ''}</div></td>
                  </tr>
                ))}
                {data && !data.content.length && (
                  <tr><td colSpan={8} className="a-empty">{status === 'OPEN' ? 'Không có sự cố nào đang mở. Hệ thống thanh toán đang ổn.' : 'Không có sự cố khớp bộ lọc'}</td></tr>
                )}
              </tbody>
            </table>
          </div>
          {data && data.totalPages > 1 && (
            <div className="a-pager">
              <span>Trang {data.page + 1} / {data.totalPages}</span>
              <div className="a-pager-btns">
                <button className="a-btn outline sm" disabled={page === 0} onClick={() => update('page', page - 1)}>Trước</button>
                <button className="a-btn outline sm" disabled={page + 1 >= data.totalPages} onClick={() => update('page', page + 1)}>Sau</button>
              </div>
            </div>
          )}
        </div>
      </div>
      {openId && <IncidentDetail id={openId} onClose={() => update('open', '')} onChanged={load} />}
    </>
  );
}

function IncidentDetail({ id, onClose, onChanged }) {
  const [incident, setIncident] = useState(null);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [note, setNote] = useState('');
  const [busy, setBusy] = useState('');
  const [showPayload, setShowPayload] = useState(false);

  useEffect(() => {
    adminApi.incident(id).then(setIncident).catch((e) => setError(errorMessage(e)));
  }, [id]);

  const act = async (action) => {
    if (action === 'REFUND' && !window.confirm(`Hoàn ${money(incident.amount)} cho khách qua cổng thanh toán?`)) return;
    if (action === 'CONFIRM_MANUAL' && !window.confirm('Xác nhận vé thủ công cho đơn này? Chỉ làm được khi ghế còn trống.')) return;
    setBusy(action);
    setError('');
    setSuccess('');
    try {
      const next = await adminApi.incidentAction(id, action, note.trim() || undefined);
      setIncident(next);
      const last = next.actions[next.actions.length - 1];
      const mine = [...next.actions].reverse().find((a) => a.action === action);
      if (mine && !mine.success) setError(mine.message || 'Hành động không thành công');
      else setSuccess(mine?.message || last?.message || 'Đã ghi nhận');
      setNote('');
      onChanged();
      notifyIncidentsChanged();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy('');
    }
  };

  const logKey = incident?.bookingId || incident?.txnRef;
  return (
    <Modal title={incident ? `Sự cố #${incident.id}` : 'Sự cố'} subtitle={incident ? `${incident.title} · ${dateTime(incident.createdAt)}` : ''} onClose={onClose}>
      <Alert error={error} success={success} />
      {!incident ? <p className="a-sub">Đang tải...</p> : (
        <div className="a-incident">
          <table className="a-table">
            <tbody>
              <tr><td>Loại</td><td><Badge map={TYPES} value={incident.type} /> {incident.status === 'OPEN' ? <span className="a-badge error">Đang mở</span> : <span className="a-badge success">Đã xử lý</span>}</td></tr>
              <tr><td>Đơn vé</td><td className="a-mono">{incident.bookingId || '-'}</td></tr>
              <tr><td>Mã giao dịch</td><td className="a-mono">{incident.txnRef || '-'}</td></tr>
              <tr><td>Khách hàng</td><td className="a-strong">{incident.userName || '-'}</td></tr>
              <tr><td>Số tiền</td><td className="a-strong">{incident.amount != null ? money(incident.amount) : '-'}</td></tr>
              <tr><td>Lỗi</td><td className="a-error-text"><CircleAlert size={14} /> {incident.errorMessage}{incident.occurrences > 1 && ` (lặp ${incident.occurrences} lần)`}</td></tr>
              {incident.sourceQueue && <tr><td>Hàng đợi</td><td className="a-mono">{incident.sourceService} · {incident.sourceQueue} {incident.routingKey && `(${incident.routingKey})`}</td></tr>}
              {incident.payment && (
                <tr><td>Giao dịch</td><td>
                  {PAYMENT_STATUS[incident.payment.status] || incident.payment.status} · {incident.payment.mode}
                  {incident.payment.transactionNo && <> · Mã GD cổng {incident.payment.transactionNo}</>}
                  {incident.payment.refundAttempts > 0 && <> · Đã thử hoàn {incident.payment.refundAttempts} lần</>}
                  {incident.payment.lastError && <div className="a-sub">{incident.payment.lastError}</div>}
                </td></tr>
              )}
              {incident.resolvedAt && <tr><td>Xử lý</td><td>{incident.resolvedBy} · {dateTime(incident.resolvedAt)}<div className="a-sub">{incident.resolutionNote}</div></td></tr>}
            </tbody>
          </table>
          <div className="a-incident-links">
            {logKey && <a className="a-btn outline sm" href={grafanaLink(logKey)} target="_blank" rel="noreferrer"><ExternalLink size={15} /> Xem log trên Grafana</a>}
            {incident.payload && <button type="button" className="a-btn outline sm" onClick={() => setShowPayload((v) => !v)}>{showPayload ? 'Ẩn nội dung tin nhắn' : 'Xem nội dung tin nhắn'}</button>}
          </div>
          {showPayload && <pre className="a-payload">{pretty(incident.payload)}</pre>}

          <label className="a-field">
            <span>Ghi chú của admin {incident.availableActions.includes('CLOSE') && '(bắt buộc khi đóng sự cố)'}</span>
            <textarea rows={2} maxLength={1000} value={note} onChange={(e) => setNote(e.target.value)} placeholder="Ví dụ: đã gọi điện cho khách, khách đồng ý hoàn tiền" />
          </label>
          <div className="a-incident-actions">
            {incident.availableActions.map((a) => {
              const meta = ACTIONS[a];
              if (!meta) return null;
              const Icon = meta.icon;
              return (
                <button key={a} type="button" className={`a-btn sm ${meta.tone}`} disabled={!!busy || ((a === 'CLOSE' || a === 'NOTE') && !note.trim())} onClick={() => act(a)}>
                  {Icon && <Icon size={15} />} {busy === a ? 'Đang xử lý...' : meta.label}
                </button>
              );
            })}
          </div>

          <h4 className="a-timeline-title"><ShieldCheck size={16} /> Lịch sử xử lý</h4>
          <ol className="a-timeline">
            {incident.actions.map((a) => (
              <li key={a.id} className={a.success ? '' : 'fail'}>
                <div><b>{ACTION_LOG[a.action] || a.action}</b> · {a.actor} <span className="a-sub">{dateTime(a.createdAt)}</span></div>
                {a.message && <div className="a-sub">{a.message}</div>}
                {a.note && <div className="a-note">"{a.note}"</div>}
              </li>
            ))}
          </ol>
        </div>
      )}
    </Modal>
  );
}

function pretty(payload) {
  try {
    return JSON.stringify(JSON.parse(payload), null, 2);
  } catch {
    return payload;
  }
}

function Runs({ params, update }) {
  const page = Number(params.get('page') || 0);
  const runId = params.get('run');
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [busy, setBusy] = useState(false);
  const tick = useLiveRefresh();

  const load = useCallback(() => adminApi.reconcileRuns({ page, size: PAGE_SIZE }).then(setData).catch((e) => setError(errorMessage(e))), [page]);
  useEffect(() => { load(); }, [load, tick]);

  const runNow = async () => {
    setBusy(true);
    setError('');
    setSuccess('');
    try {
      const run = await adminApi.runReconcile();
      setSuccess(`Lượt #${run.id}: quét ${run.scanned} đơn, xác nhận ${run.confirmed}, hủy ${run.cancelled}, hoàn tiền ${run.refunded}, lỗi ${run.errors}`);
      await load();
      notifyIncidentsChanged();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <Alert error={error} success={success} />
      <div className="a-card">
        <div className="a-card-head">
          <div>
            <h3>Các lượt job đối soát</h3>
            <p>Cứ 5 phút job tra cứu cổng thanh toán cho đơn đang chờ thanh toán, gửi lại đơn kẹt và hoàn tiền lại các lần lỗi</p>
          </div>
          <div className="a-toolbar">
            <a className="a-btn outline sm" href={`${GRAFANA_URL}/d/cineticket-payments/`} target="_blank" rel="noreferrer"><ExternalLink size={15} /> Dashboard Grafana</a>
            <button className="a-btn sm" disabled={busy} onClick={runNow}>{busy ? <RefreshCcw size={15} className="a-spin" /> : <Play size={15} />} Chạy đối soát ngay</button>
          </div>
        </div>
        <div className="a-card-body" style={{ padding: '16px 0 0' }}>
          <div className="a-table-wrap">
            <table className="a-table">
              <thead>
                <tr><th>Lượt</th><th>Bắt đầu</th><th>Ai chạy</th><th className="num">Quét</th><th className="num">Xác nhận</th><th className="num">Hủy</th><th className="num">Gửi lại</th><th className="num">Hoàn tiền</th><th className="num">Sự cố</th><th className="num">Lỗi</th><th className="num">Thời gian</th></tr>
              </thead>
              <tbody>
                {data?.content.map((r) => (
                  <tr key={r.id} className="a-row-click" tabIndex={0} onClick={() => update('run', r.id)} onKeyDown={(e) => e.key === 'Enter' && update('run', r.id)}>
                    <td className="a-mono">#{r.id}</td>
                    <td>{dateTime(r.startedAt)}</td>
                    <td>{r.triggerBy}</td>
                    <td className="num">{r.scanned}</td>
                    <td className="num a-strong">{r.confirmed || ''}</td>
                    <td className="num">{r.cancelled || ''}</td>
                    <td className="num">{r.republished || ''}</td>
                    <td className="num">{r.refunded || ''}</td>
                    <td className="num">{r.incidents ? <span className="a-badge error">{r.incidents}</span> : ''}</td>
                    <td className="num">{r.errors ? <span className="a-badge error">{r.errors}</span> : ''}</td>
                    <td className="num">{r.durationMs} ms</td>
                  </tr>
                ))}
                {data && !data.content.length && <tr><td colSpan={11} className="a-empty">Job chưa chạy lượt nào. Lượt đầu tiên chạy ở phút chia hết cho 5.</td></tr>}
              </tbody>
            </table>
          </div>
          {data && data.totalPages > 1 && (
            <div className="a-pager">
              <span>Trang {data.page + 1} / {data.totalPages}</span>
              <div className="a-pager-btns">
                <button className="a-btn outline sm" disabled={page === 0} onClick={() => update('page', page - 1)}>Trước</button>
                <button className="a-btn outline sm" disabled={page + 1 >= data.totalPages} onClick={() => update('page', page + 1)}>Sau</button>
              </div>
            </div>
          )}
        </div>
      </div>
      {runId && <RunDetail id={runId} onClose={() => update('run', '')} />}
    </>
  );
}

function RunDetail({ id, onClose }) {
  const [run, setRun] = useState(null);
  const [error, setError] = useState('');
  useEffect(() => { adminApi.reconcileRun(id).then(setRun).catch((e) => setError(errorMessage(e))); }, [id]);
  return (
    <Modal size="lg" title={`Lượt đối soát #${id}`} subtitle={run ? `${dateTime(run.startedAt)} · ${run.triggerBy} · ${run.durationMs} ms` : ''} onClose={onClose}>
      <Alert error={error} />
      {run && (
        <div className="a-table-wrap">
          <table className="a-table">
            <thead><tr><th>Đơn</th><th>Mã giao dịch</th><th className="num">Số tiền</th><th>Job làm gì</th><th>Chi tiết</th><th></th></tr></thead>
            <tbody>
              {run.items.map((i) => (
                <tr key={i.id}>
                  <td className="a-mono">{shortId(i.bookingId)}</td>
                  <td className="a-mono">{i.txnRef}</td>
                  <td className="num">{money(i.amount)}</td>
                  <td><Badge map={RUN_ACTION} value={i.action} /></td>
                  <td>{i.detail}</td>
                  <td><a className="a-link-text" href={grafanaLink(i.bookingId)} target="_blank" rel="noreferrer" title="Xem log của đơn"><ExternalLink size={14} /></a></td>
                </tr>
              ))}
              {!run.items.length && <tr><td colSpan={6} className="a-empty">Lượt này không có đơn nào cần xử lý</td></tr>}
            </tbody>
          </table>
        </div>
      )}
    </Modal>
  );
}
