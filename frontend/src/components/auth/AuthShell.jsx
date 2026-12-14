import { NavLink } from 'react-router-dom';
import { LogoMark } from '../Logo';

export default function AuthShell({ title, subtitle, tabs = true, children }) {
  return (
    <div className="auth-page">
      <div className="auth-side">
        <LogoMark size={64} />
        <h2>{title}</h2>
        <p>{subtitle}</p>
      </div>
      <div className="auth-card">
        {tabs && (
          <nav className="auth-tabs">
            <NavLink to="/login" replace>Đăng nhập</NavLink>
            <NavLink to="/register" replace>Đăng ký</NavLink>
          </nav>
        )}
        {children}
      </div>
    </div>
  );
}
