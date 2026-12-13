import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { loadAuth, saveAuth } from '../api/client';
import { authApi } from '../api/auth';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [auth, setAuth] = useState(loadAuth);

  useEffect(() => {
    const onLogout = () => setAuth(null);
    window.addEventListener('auth:logout', onLogout);
    return () => window.removeEventListener('auth:logout', onLogout);
  }, []);

  const login = useCallback(async (userName, password) => {
    const data = await authApi.login(userName, password);
    saveAuth(data);
    setAuth(data);
    return data;
  }, []);

  const logout = useCallback(async () => {
    const current = loadAuth();
    try {
      if (current?.refreshToken) await authApi.logout(current.refreshToken);
    } catch {
      // Bỏ qua lỗi mạng khi đăng xuất, vẫn xóa token ở máy
    }
    saveAuth(null);
    setAuth(null);
  }, []);

  const value = { user: auth, isAdmin: auth?.role === 'ADMIN', login, logout };
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth() {
  return useContext(AuthContext);
}
