import { useState } from 'react';
import { Link } from 'react-router-dom';
import { MailCheck } from 'lucide-react';
import { authApi } from '../api/auth';
import { errorMessage } from '../api/client';
import AuthShell from '../components/auth/AuthShell';
import Field from '../components/auth/Field';

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [error, setError] = useState('');
  const [sent, setSent] = useState('');
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    const value = email.trim();
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(value)) return setError('Email không đúng định dạng.');
    setLoading(true);
    try {
      const msg = await authApi.forgotPassword(value);
      setSent(typeof msg === 'string' ? msg : 'Nếu email tồn tại trong hệ thống, link đặt lại mật khẩu đã được gửi.');
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthShell tabs={false} title="Quên mật khẩu" subtitle="Nhập email đã đăng ký, CineTicket sẽ gửi cho bạn một link đặt lại mật khẩu có hiệu lực 15 phút.">
      <h1>Quên mật khẩu</h1>
      {sent ? (
        <div className="auth-done">
          <MailCheck size={40} />
          <p>{sent}</p>
          <p className="muted">Không thấy thư? Kiểm tra mục thư rác hoặc thử lại sau vài phút.</p>
        </div>
      ) : (
        <>
          {error && <p className="alert error">{error}</p>}
          <form onSubmit={handleSubmit} noValidate>
            <Field label="Email" required>
              <input type="email" value={email} maxLength={100} autoComplete="email" onChange={(e) => setEmail(e.target.value)} />
            </Field>
            <button className="btn btn-yellow btn-block" disabled={loading}>{loading ? 'Đang gửi...' : 'Gửi link đặt lại'}</button>
          </form>
        </>
      )}
      <p className="auth-switch"><Link to="/login">Quay lại đăng nhập</Link></p>
    </AuthShell>
  );
}
