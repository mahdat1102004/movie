import { useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { CircleX, CreditCard, FlaskConical, WifiOff } from 'lucide-react';
import { paymentApi } from '../api/payment';
import { errorMessage } from '../api/client';
import { money } from '../utils/format';

const OUTCOMES = [
  { code: 'SUCCESS', label: 'Thanh toán thành công', icon: CreditCard, tone: 'btn' },
  { code: 'SUCCESS_NO_CALLBACK', label: 'Trả tiền xong nhưng mất kết nối', icon: WifiOff, tone: 'btn btn-ghost', hint: 'Giả lập khách đóng trình duyệt và IPN không tới, để job đối soát 5 phút tự xử lý.' },
  { code: 'DECLINED', label: 'Thẻ không đủ số dư', icon: CircleX, tone: 'btn btn-ghost' },
  { code: 'CANCELLED', label: 'Khách hủy giao dịch', icon: CircleX, tone: 'btn btn-ghost' },
];

export default function VnpayMockPage() {
  const { search } = useLocation();
  const navigate = useNavigate();
  const query = search.startsWith('?') ? search.slice(1) : search;
  const [order, setOrder] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState('');

  useEffect(() => {
    paymentApi.mockOrder(query).then(setOrder).catch((e) => setError(errorMessage(e)));
  }, [query]);

  const pay = async (outcome) => {
    setBusy(outcome);
    setError('');
    try {
      const { redirectUrl } = await paymentApi.mockPay(query, outcome);
      if (redirectUrl.startsWith('/')) navigate(redirectUrl);
      else window.location.assign(redirectUrl);
    } catch (e) {
      setError(errorMessage(e));
      setBusy('');
    }
  };

  return (
    <div className="card mock-gateway">
      <div className="mock-gateway-head">
        <FlaskConical size={22} />
        <div>
          <b>Cổng thanh toán giả lập</b>
          <span>Chỉ dùng khi chưa có khóa cổng thanh toán thật. Không trừ tiền thật.</span>
        </div>
      </div>
      {error && <p className="alert error">{error}</p>}
      {order && (
        <>
          <table className="info">
            <tbody>
              <tr><th>Mã giao dịch</th><td>{order.txnRef}</td></tr>
              <tr><th>Nội dung</th><td>{order.orderInfo}</td></tr>
              <tr><th>Số tiền</th><td><b className="price">{money(order.amount)}</b></td></tr>
            </tbody>
          </table>
          <div className="mock-outcomes">
            {OUTCOMES.map((o) => (
              <div key={o.code}>
                <button className={o.tone} disabled={!!busy || order.status !== 'PENDING'} onClick={() => pay(o.code)}>
                  <o.icon size={16} /> {busy === o.code ? 'Đang xử lý...' : o.label}
                </button>
                {o.hint && <p className="muted small">{o.hint}</p>}
              </div>
            ))}
          </div>
          {order.status !== 'PENDING' && <p className="muted">Giao dịch này đã có kết quả ({order.status}).</p>}
        </>
      )}
    </div>
  );
}
