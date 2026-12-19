import { Link } from 'react-router-dom';
import { Popcorn, Ticket } from 'lucide-react';
import Logo from './Logo';

export default function Footer() {
  return (
    <footer className="site-footer">
      <div className="footer-inner">
        <div className="footer-brand">
          <Link to="/" className="brand">
            <Logo />
          </Link>
          <p>Hệ thống đặt vé xem phim trực tuyến. Chọn phim, chọn suất, chọn ghế chỉ trong vài bước.</p>
          <div className="footer-cta">
            <Link to="/#phim" className="btn btn-yellow btn-sm"><Ticket size={15} /> Đặt vé</Link>
            <Link to="/?tab=COMING_SOON#phim" className="btn btn-purple btn-sm"><Popcorn size={15} /> Sắp chiếu</Link>
          </div>
        </div>
        <div>
          <h4>Tài khoản</h4>
          <Link to="/login">Đăng nhập</Link>
          <Link to="/register">Đăng ký</Link>
          <Link to="/profile">Vé của tôi</Link>
        </div>
        <div>
          <h4>Xem phim</h4>
          <Link to="/">Phim đang chiếu</Link>
          <Link to="/?tab=COMING_SOON">Phim sắp chiếu</Link>
        </div>
        <div>
          <h4>Về chúng tôi</h4>
          <span>Đồ án môn học</span>
          <span>Kiến trúc microservice</span>
          <span>Spring Boot · React</span>
        </div>
      </div>
      <div className="footer-bottom">© {new Date().getFullYear()} CineTicket. Đồ án hệ thống đặt vé xem phim.</div>
    </footer>
  );
}
