import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { errorMessage } from '../api/client';
import AuthShell from '../components/auth/AuthShell';
import Field from '../components/auth/Field';
import PasswordInput from '../components/auth/PasswordInput';

export default function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState({ userName: '', password: '' });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (!form.userName.trim() || !form.password) return setError('Vui lòng nhập tài khoản và mật khẩu.');
    setLoading(true);
    try {
      const data = await login(form.userName.trim(), form.password);
      navigate(location.state?.from || (data.role === 'ADMIN' ? '/admin' : '/'), { replace: true });
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthShell title="Chào mừng trở lại" subtitle="Đăng nhập để chọn ghế, giữ chỗ và thanh toán vé chỉ trong vài bước.">
      {location.state?.registered && <p className="alert success">Đăng ký thành công, mời bạn đăng nhập.</p>}
      {location.state?.reset && <p className="alert success">Đổi mật khẩu thành công, mời bạn đăng nhập lại.</p>}
      {error && <p className="alert error">{error}</p>}
      <form onSubmit={handleSubmit} noValidate>
        <Field label="Tên đăng nhập hoặc email" required>
          <input value={form.userName} maxLength={100} autoComplete="username"
            onChange={(e) => setForm({ ...form, userName: e.target.value })} />
        </Field>
        <Field label="Mật khẩu" required>
          <PasswordInput value={form.password} maxLength={64} onChange={(e) => setForm({ ...form, password: e.target.value })} />
        </Field>
        <div className="auth-row-end"><Link to="/forgot-password">Quên mật khẩu?</Link></div>
        <button className="btn btn-yellow btn-block" disabled={loading}>{loading ? 'Đang đăng nhập...' : 'Đăng nhập'}</button>
      </form>
      <p className="auth-switch">Chưa có tài khoản? <Link to="/register" replace>Đăng ký ngay</Link></p>
    </AuthShell>
  );
}
