import { Link } from 'react-router-dom';

export default function NotFoundPage() {
  return (
    <div className="card">
      <h1>404</h1>
      <p>Không tìm thấy trang. <Link to="/">Về trang chủ</Link></p>
    </div>
  );
}
