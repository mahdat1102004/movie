import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { errorMessage } from '../api/client';
import { LogoMark } from '../components/Logo';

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
    <div className="auth-page">
      <div className="auth-side">
        <LogoMark size={64} />
        <h2>Chào mừng trở lại</h2>
        <p>Đăng nhập để chọn ghế, giữ chỗ và thanh toán vé chỉ trong vài bước.</p>
      </div>
      <div className="auth-card">
        <h1>Đăng nhập</h1>
        {location.state?.registered && <p className="alert success">Đăng ký thành công, mời bạn đăng nhập.</p>}
        {error && <p className="alert error">{error}</p>}
        <form onSubmit={handleSubmit}>
          <label>Tên đăng nhập
            <input value={form.userName} onChange={(e) => setForm({ ...form, userName: e.target.value })} required />
          </label>
          <label>Mật khẩu
            <input type="password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} required />
          </label>
          <button className="btn btn-yellow btn-block" disabled={loading}>{loading ? 'Đang đăng nhập...' : 'Đăng nhập'}</button>
        </form>
        <p className="auth-switch">Chưa có tài khoản? <Link to="/register">Đăng ký ngay</Link></p>
      </div>
    </div>
  );
}
