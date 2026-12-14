import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { Check, X } from 'lucide-react';
import { authApi } from '../api/auth';
import { errorMessage } from '../api/client';
import AuthShell from '../components/auth/AuthShell';
import Field from '../components/auth/Field';
import PasswordInput from '../components/auth/PasswordInput';
import { PASSWORD_RULES, passwordError, serverFieldErrors } from '../utils/authValidation';

export default function ResetPasswordPage() {
  const [params] = useSearchParams();
  const token = params.get('token') || '';
  const navigate = useNavigate();
  const [form, setForm] = useState({ password: '', confirm: '' });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    const found = {};
    const pw = passwordError(form.password);
    if (pw) found.password = pw;
    if (form.confirm !== form.password) found.confirm = 'Mật khẩu nhập lại không khớp';
    setErrors(found);
    if (Object.keys(found).length) return;
    setLoading(true);
    try {
      await authApi.resetPassword(token, form.password, form.confirm);
      navigate('/login', { replace: true, state: { reset: true } });
    } catch (err) {
      const fields = serverFieldErrors(err);
      setErrors({ password: fields.newPassword, confirm: fields.confirmPassword });
      setError(err?.response?.data?.error || errorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthShell tabs={false} title="Đặt lại mật khẩu" subtitle="Chọn mật khẩu mới thật mạnh. Link chỉ dùng được một lần.">
      <h1>Đặt lại mật khẩu</h1>
      {!/^[A-Za-z0-9_-]{20,128}$/.test(token) ? (
        <>
          <p className="alert error">Link đặt lại mật khẩu không hợp lệ hoặc đã bị cắt mất.</p>
          <p className="auth-switch"><Link to="/forgot-password">Gửi lại link mới</Link></p>
        </>
      ) : (
        <>
          {error && <p className="alert error">{error}</p>}
          <form onSubmit={handleSubmit} noValidate>
            <Field label="Mật khẩu mới" required error={errors.password}>
              <PasswordInput value={form.password} maxLength={64} autoComplete="new-password" onChange={(e) => setForm({ ...form, password: e.target.value })} />
            </Field>
            <Field label="Xác thực mật khẩu" required error={errors.confirm}>
              <PasswordInput value={form.confirm} maxLength={64} autoComplete="new-password" onChange={(e) => setForm({ ...form, confirm: e.target.value })} />
            </Field>
            {form.password && (
              <ul className="password-rules">
                {PASSWORD_RULES.map((r) => {
                  const ok = r.test(form.password);
                  return <li key={r.label} className={ok ? 'ok' : ''}>{ok ? <Check size={14} /> : <X size={14} />}{r.label}</li>;
                })}
              </ul>
            )}
            <button className="btn btn-yellow btn-block" disabled={loading}>{loading ? 'Đang lưu...' : 'Đổi mật khẩu'}</button>
          </form>
          <p className="auth-switch"><Link to="/forgot-password">Link hết hạn? Gửi lại</Link></p>
        </>
      )}
    </AuthShell>
  );
}
