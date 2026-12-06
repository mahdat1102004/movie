import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { authApi } from '../api/auth';
import { errorMessage } from '../api/client';
import { LogoMark } from '../components/Logo';

export default function RegisterPage() {
  const navigate = useNavigate();
  const [form, setForm] = useState({ userName: '', email: '', password: '', confirm: '' });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    const userName = form.userName.trim();
    if (userName.length < 3 || userName.length > 20) return setError('Tên đăng nhập phải từ 3 đến 20 ký tự.');
    if (form.password.length < 6) return setError('Mật khẩu phải có ít nhất 6 ký tự.');
    if (form.password !== form.confirm) return setError('Mật khẩu nhập lại không khớp.');
    setLoading(true);
    try {
      await authApi.register(userName, form.email.trim(), form.password);
      navigate('/login', { state: { registered: true } });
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
        <h2>Trở thành thành viên</h2>
        <p>Tạo tài khoản miễn phí để đặt vé nhanh và theo dõi lịch sử đặt vé của bạn.</p>
      </div>
      <div className="auth-card">
        <h1>Đăng ký</h1>
        {error && <p className="alert error">{error}</p>}
        <form onSubmit={handleSubmit}>
          <label>Tên đăng nhập<input value={form.userName} onChange={set('userName')} required /></label>
          <label>Email<input type="email" value={form.email} onChange={set('email')} required /></label>
          <label>Mật khẩu<input type="password" value={form.password} onChange={set('password')} required /></label>
          <label>Nhập lại mật khẩu<input type="password" value={form.confirm} onChange={set('confirm')} required /></label>
          <button className="btn btn-yellow btn-block" disabled={loading}>{loading ? 'Đang xử lý...' : 'Tạo tài khoản'}</button>
        </form>
        <p className="auth-switch">Đã có tài khoản? <Link to="/login">Đăng nhập</Link></p>
      </div>
    </div>
  );
}
