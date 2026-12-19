import { Suspense, lazy, useEffect, useState } from 'react';
import { Link, NavLink, Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import {
  Building2, CalendarClock, ChartNoAxesCombined, Clapperboard, ExternalLink, LayoutDashboard, LogOut, PanelLeft, ReceiptText, Search, Siren, Ticket,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useOpenIncidents } from './incidentBadge';
import './admin.css';

const pages = {
  Dashboard: () => import('./pages/Dashboard'),
  Movies: () => import('./pages/Movies'),
  Showtimes: () => import('./pages/Showtimes'),
  Cinemas: () => import('./pages/Cinemas'),
  Bookings: () => import('./pages/Bookings'),
  Analytics: () => import('./pages/Analytics'),
  Incidents: () => import('./pages/Incidents'),
};
const Dashboard = lazy(pages.Dashboard);
const Movies = lazy(pages.Movies);
const Showtimes = lazy(pages.Showtimes);
const Cinemas = lazy(pages.Cinemas);
const Bookings = lazy(pages.Bookings);
const Analytics = lazy(pages.Analytics);
const Incidents = lazy(pages.Incidents);

const MENU = [
  { to: '/admin', end: true, icon: LayoutDashboard, label: 'Tổng quan', page: 'Dashboard' },
  { to: '/admin/analytics', icon: ChartNoAxesCombined, label: 'Phân tích kinh doanh', page: 'Analytics' },
  { to: '/admin/movies', icon: Clapperboard, label: 'Phim', page: 'Movies' },
  { to: '/admin/showtimes', icon: CalendarClock, label: 'Suất chiếu', page: 'Showtimes' },
  { to: '/admin/cinemas', icon: Building2, label: 'Rạp & phòng chiếu', page: 'Cinemas' },
  { to: '/admin/bookings', icon: ReceiptText, label: 'Lịch sử đặt vé', page: 'Bookings' },
  { to: '/admin/incidents', icon: Siren, label: 'Sự cố cần xử lý', page: 'Incidents', badge: true },
];

export default function AdminApp() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [collapsed, setCollapsed] = useState(false);
  const [drawer, setDrawer] = useState(false);
  const [q, setQ] = useState('');
  const openIncidents = useOpenIncidents();

  useEffect(() => setDrawer(false), [location.pathname, location.search]);

  const toggleMenu = () => {
    if (window.matchMedia('(max-width: 1024px)').matches) setDrawer((v) => !v);
    else setCollapsed((v) => !v);
  };

  const onSearch = (e) => {
    e.preventDefault();
    const keyword = q.trim();
    navigate(keyword ? `/admin/bookings?keyword=${encodeURIComponent(keyword)}` : '/admin/bookings');
  };

  const onLogout = async () => {
    await logout();
    navigate('/login');
  };

  return (
    <div className={`adm ${collapsed ? 'collapsed' : ''} ${drawer ? 'drawer-open' : ''}`}>
      {drawer && <div className="a-drawer-backdrop" onClick={() => setDrawer(false)} />}
      <aside className="a-sidebar">
        <Link to="/admin" className="a-sidebar-logo">
          <span className="a-logo-mark"><Ticket size={20} /></span>
          <span className="a-text">CineTicket<small>Quản trị rạp</small></span>
        </Link>
        <div className="a-menu-label">Menu</div>
        <ul className="a-menu">
          {MENU.map((item) => (
            <li key={item.to}>
              <NavLink to={item.to} end={item.end} title={item.label} onMouseEnter={pages[item.page]} onFocus={pages[item.page]}>
                <span className="a-menu-icon">
                  <item.icon size={20} />
                  {item.badge && openIncidents > 0 && <span className="a-menu-dot" aria-label={`${openIncidents} sự cố đang mở`} />}
                </span>
                <span className="a-text">{item.label}</span>
                {item.badge && openIncidents > 0 && <span className="a-menu-count a-text">{openIncidents > 99 ? '99+' : openIncidents}</span>}
              </NavLink>
            </li>
          ))}
        </ul>
        <div className="a-menu-label">Khác</div>
        <ul className="a-menu">
          <li>
            <Link to="/" title="Xem trang khách">
              <ExternalLink size={20} />
              <span className="a-text">Xem trang khách</span>
            </Link>
          </li>
        </ul>
        <div className="a-sidebar-foot">
          <div className="a-promo">
            <b>CineTicket Admin</b>
            Thống kê doanh thu, quản lý phim, suất chiếu và phòng chiếu.
          </div>
        </div>
      </aside>

      <div className="a-main">
        <header className="a-header">
          <button className="a-icon-btn" onClick={toggleMenu} aria-label="Mở hoặc thu gọn menu" aria-expanded={drawer || !collapsed}>
            <PanelLeft size={20} />
          </button>
          <form className="a-header-search" onSubmit={onSearch}>
            <Search size={18} />
            <input placeholder="Tìm đơn theo mã, khách hàng, phim..." value={q} onChange={(e) => setQ(e.target.value)} />
          </form>
          <div className="a-header-right">
            <div className="a-user">
              <span className="a-avatar">{user?.userName?.slice(0, 2)}</span>
              <span>{user?.userName}<small>Quản trị viên</small></span>
            </div>
            <button className="a-icon-btn" onClick={onLogout} title="Đăng xuất" aria-label="Đăng xuất">
              <LogOut size={18} />
            </button>
          </div>
        </header>
        <div className="a-content">
          <div className="a-content-inner">
            <Suspense fallback={<div className="a-page-skeleton"><div className="a-skel" style={{ height: 36, width: 260 }} /><div className="a-skel" style={{ height: 120 }} /><div className="a-skel" style={{ height: 320 }} /></div>}>
            <Routes>
              <Route index element={<Dashboard />} />
              <Route path="movies" element={<Movies />} />
              <Route path="showtimes" element={<Showtimes />} />
              <Route path="cinemas" element={<Cinemas />} />
              <Route path="bookings" element={<Bookings />} />
              <Route path="analytics" element={<Analytics />} />
              <Route path="incidents" element={<Incidents />} />
              <Route path="*" element={<Navigate to="/admin" replace />} />
            </Routes>
            </Suspense>
          </div>
        </div>
      </div>
    </div>
  );
}
