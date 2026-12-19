import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { Building2, CalendarDays, CircleUser, Clapperboard, LogOut, Popcorn, Search, Settings, Ticket, UserPlus } from 'lucide-react';
import Logo from './Logo';

export default function Navbar() {
  const { user, isAdmin, logout } = useAuth();
  const navigate = useNavigate();
  const [q, setQ] = useState('');

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  const onSearch = (e) => {
    e.preventDefault();
    const keyword = q.trim();
    navigate(keyword ? `/?q=${encodeURIComponent(keyword)}#phim` : '/#phim');
  };

  return (
    <header className="site-header">
      <div className="header-top">
        <div className="header-inner">
          <Link to="/" className="brand">
            <Logo />
          </Link>
          <div className="header-cta">
            <Link to="/#phim" className="btn btn-yellow"><Ticket size={17} /> Đặt vé ngay</Link>
            <Link to="/?tab=COMING_SOON#phim" className="btn btn-purple"><Popcorn size={17} /> Phim sắp chiếu</Link>
          </div>
          <form className="header-search" onSubmit={onSearch}>
            <input placeholder="Tìm phim, rạp" value={q} onChange={(e) => setQ(e.target.value)} />
            <button aria-label="Tìm kiếm"><Search size={18} /></button>
          </form>
          <div className="nav-right">
            {user ? (
              <>
                <Link to="/profile" className="user-chip"><CircleUser size={18} /> {user.userName}</Link>
                <button className="link-btn" onClick={handleLogout}><LogOut size={15} /> Đăng xuất</button>
              </>
            ) : (
              <Link to="/login" className="user-chip"><CircleUser size={18} /> Đăng nhập</Link>
            )}
          </div>
        </div>
      </div>
      <nav className="header-nav">
        <div className="header-inner">
          <div className="nav-left">
            <NavLink to="/" end><Clapperboard size={15} /> Phim đang chiếu</NavLink>
            <Link to="/?tab=COMING_SOON#phim"><CalendarDays size={15} /> Phim sắp chiếu</Link>
            <NavLink to="/cinemas"><Building2 size={15} /> Rạp chiếu</NavLink>
          </div>
          <div className="nav-links">
            {user && <NavLink to="/tickets"><Ticket size={15} /> Vé của tôi</NavLink>}
            {isAdmin && <NavLink to="/admin"><Settings size={15} /> Quản trị</NavLink>}
            {!user && <NavLink to="/register"><UserPlus size={15} /> Đăng ký thành viên</NavLink>}
          </div>
        </div>
      </nav>
    </header>
  );
}
