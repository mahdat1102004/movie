import { useEffect, useState } from 'react';
import { authApi } from '../api/auth';
import { errorMessage } from '../api/client';
import { BadgeCheck } from 'lucide-react';

export default function ProfilePage() {
  const [me, setMe] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    authApi.me().then(setMe).catch((err) => setError(errorMessage(err)));
  }, []);

  if (error) return <p className="alert error">{error}</p>;
  if (!me) return <p className="muted">Đang tải...</p>;
  return (
    <div className="card">
      <h1>Thông tin tài khoản</h1>
      <table className="info">
        <tbody>
          <tr><th>Tên đăng nhập</th><td>{me.userName}</td></tr>
          <tr><th>Email</th><td>{me.email} {me.emailVerified ? <BadgeCheck size={16} className="verified" /> : '(chưa xác minh)'}</td></tr>
          <tr><th>Vai trò</th><td>{me.role}</td></tr>
        </tbody>
      </table>
    </div>
  );
}
