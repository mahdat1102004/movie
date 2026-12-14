import { useEffect, useState } from 'react';
import { authApi } from '../api/auth';
import { catalogApi } from '../api/catalog';
import { errorMessage } from '../api/client';
import { BadgeCheck } from 'lucide-react';

function formatDate(value) {
  if (!value) return '';
  const [y, m, d] = String(value).slice(0, 10).split('-');
  return `${d}/${m}/${y}`;
}

export default function ProfilePage() {
  const [me, setMe] = useState(null);
  const [cinemaName, setCinemaName] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    authApi.me().then((data) => {
      setMe(data);
      if (data.favoriteCinemaId) {
        catalogApi.cinema(data.favoriteCinemaId).then((c) => setCinemaName(c?.name || '')).catch(() => null);
      }
    }).catch((err) => setError(errorMessage(err)));
  }, []);

  if (error) return <p className="alert error">{error}</p>;
  if (!me) return <p className="muted">Đang tải...</p>;
  const empty = <span className="muted">Chưa cập nhật</span>;
  return (
    <div className="card">
      <h1>Thông tin tài khoản</h1>
      <table className="info">
        <tbody>
          <tr><th>Họ và tên</th><td>{me.fullName || empty}</td></tr>
          <tr><th>Tên đăng nhập</th><td>{me.userName}</td></tr>
          <tr><th>Email</th><td>{me.email} {me.emailVerified ? <BadgeCheck size={16} className="verified" /> : '(chưa xác minh)'}</td></tr>
          <tr><th>Số điện thoại</th><td>{me.phone || empty}</td></tr>
          <tr><th>Ngày sinh</th><td>{me.birthDate ? formatDate(me.birthDate) : empty}</td></tr>
          <tr><th>Rạp yêu thích</th><td>{cinemaName || (me.favoriteCinemaId ? '' : empty)}</td></tr>
          <tr><th>Vai trò</th><td>{me.role}</td></tr>
        </tbody>
      </table>
    </div>
  );
}
