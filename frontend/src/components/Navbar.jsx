import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function Navbar() {
  const { user, isAdmin, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  return (
    <header className="navbar">
      <Link to="/" className="brand">🎬 Cine<span>Ticket</span></Link>
      <nav>
        <NavLink to="/" end>Phim</NavLink>
        {user && <NavLink to="/profile">Tài khoản</NavLink>}
        {isAdmin && <NavLink to="/admin">Quản trị</NavLink>}
      </nav>
      <div className="nav-right">
        {user ? (
          <>
            <span className="hello">Xin chào, <b>{user.userName}</b></span>
            <button className="btn btn-ghost" onClick={handleLogout}>Đăng xuất</button>
          </>
        ) : (
          <>
            <Link to="/login" className="btn btn-ghost">Đăng nhập</Link>
            <Link to="/register" className="btn">Đăng ký</Link>
          </>
        )}
      </div>
    </header>
  );
}
