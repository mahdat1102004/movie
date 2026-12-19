import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Check, X } from 'lucide-react';
import { authApi } from '../api/auth';
import { catalogApi } from '../api/catalog';
import { errorMessage } from '../api/client';
import AuthShell from '../components/auth/AuthShell';
import Field from '../components/auth/Field';
import PasswordInput from '../components/auth/PasswordInput';
import { PASSWORD_RULES, serverFieldErrors, validateRegister } from '../utils/authValidation';

const EMPTY = {
  fullName: '', birthDate: '', phone: '', userName: '', email: '',
  favoriteCinemaId: '', password: '', confirmPassword: '', acceptTerms: false,
};

export default function RegisterPage() {
  const navigate = useNavigate();
  const [form, setForm] = useState(EMPTY);
  const [errors, setErrors] = useState({});
  const [touched, setTouched] = useState({});
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [cinemas, setCinemas] = useState([]);

  useEffect(() => {
    catalogApi.cinemas().then((list) => setCinemas(Array.isArray(list) ? list : [])).catch(() => setCinemas([]));
  }, []);

  const update = (key, value) => {
    const next = { ...form, [key]: value };
    setForm(next);
    if (touched[key] || errors[key]) setErrors(validateRegister(next));
  };
  const set = (key) => (e) => update(key, e.target.type === 'checkbox' ? e.target.checked : e.target.value);
  const blur = (key) => () => {
    setTouched({ ...touched, [key]: true });
    setErrors(validateRegister(form));
  };
  const err = (key) => (touched[key] ? errors[key] : '');

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    const found = validateRegister(form);
    setErrors(found);
    setTouched(Object.fromEntries(Object.keys(EMPTY).map((k) => [k, true])));
    if (Object.keys(found).length) return setError('Vui lòng kiểm tra lại các trường được đánh dấu.');
    setLoading(true);
    try {
      await authApi.register({
        ...form,
        fullName: form.fullName.trim().replace(/\s+/g, ' '),
        phone: form.phone.replace(/\s/g, ''),
        userName: form.userName.trim(),
        email: form.email.trim(),
        favoriteCinemaId: form.favoriteCinemaId || null,
      });
      navigate('/login', { replace: true, state: { registered: true } });
    } catch (ex) {
      const fields = serverFieldErrors(ex);
      if (Object.keys(fields).length) setErrors({ ...found, ...fields });
      setError(ex?.response?.data?.error || errorMessage(ex));
    } finally {
      setLoading(false);
    }
  };

  const maxBirth = new Date().toISOString().slice(0, 10);

  return (
    <AuthShell title="Trở thành thành viên" subtitle="Tạo tài khoản CineTicket để đặt vé nhanh, lưu rạp yêu thích và theo dõi lịch sử đặt vé.">
      {error && <p className="alert error">{error}</p>}
      <form onSubmit={handleSubmit} noValidate className="auth-grid">
        <Field label="Họ và tên" required error={err('fullName')} wide>
          <input value={form.fullName} onChange={set('fullName')} onBlur={blur('fullName')} maxLength={100} autoComplete="name" placeholder="Nguyễn Văn A" />
        </Field>
        <Field label="Ngày sinh" required error={err('birthDate')}>
          <input type="date" value={form.birthDate} max={maxBirth} onChange={set('birthDate')} onBlur={blur('birthDate')} autoComplete="bday" />
        </Field>
        <Field label="Số điện thoại" required error={err('phone')}>
          <input type="tel" value={form.phone} onChange={set('phone')} onBlur={blur('phone')} maxLength={15} autoComplete="tel" placeholder="0912345678" />
        </Field>
        <Field label="Tên đăng nhập" required error={err('userName')}>
          <input value={form.userName} onChange={set('userName')} onBlur={blur('userName')} maxLength={20} autoComplete="username" />
        </Field>
        <Field label="Email" required error={err('email')}>
          <input type="email" value={form.email} onChange={set('email')} onBlur={blur('email')} maxLength={100} autoComplete="email" />
        </Field>
        <Field label="Rạp yêu thích" wide>
          <select value={form.favoriteCinemaId} onChange={set('favoriteCinemaId')}>
            <option value="">Chọn rạp yêu thích</option>
            {cinemas.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </select>
        </Field>
        <Field label="Mật khẩu" required error={err('password')}>
          <PasswordInput value={form.password} onChange={set('password')} onBlur={blur('password')} maxLength={64} autoComplete="new-password" />
        </Field>
        <Field label="Xác thực mật khẩu" required error={err('confirmPassword')}>
          <PasswordInput value={form.confirmPassword} onChange={set('confirmPassword')} onBlur={blur('confirmPassword')} maxLength={64} autoComplete="new-password" />
        </Field>
        {form.password && (
          <ul className="password-rules wide">
            {PASSWORD_RULES.map((r) => {
              const ok = r.test(form.password);
              return <li key={r.label} className={ok ? 'ok' : ''}>{ok ? <Check size={14} /> : <X size={14} />}{r.label}</li>;
            })}
          </ul>
        )}
        <label className={`auth-terms wide${err('acceptTerms') ? ' has-error' : ''}`}>
          <input type="checkbox" checked={form.acceptTerms} onChange={set('acceptTerms')} />
          <span>Tôi đã đọc và đồng ý với <b>Điều khoản dịch vụ</b> của CineTicket.</span>
        </label>
        {err('acceptTerms') && <small className="field-error wide">{err('acceptTerms')}</small>}
        <button className="btn btn-yellow btn-block wide" disabled={loading}>{loading ? 'Đang xử lý...' : 'Hoàn thành'}</button>
      </form>
      <p className="auth-switch">Đã có tài khoản? <Link to="/login" replace>Đăng nhập</Link></p>
    </AuthShell>
  );
}
