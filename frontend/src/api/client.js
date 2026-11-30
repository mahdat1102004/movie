import axios from 'axios';

const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080';

const TOKEN_KEY = 'mt_auth';

export function loadAuth() {
  try {
    return JSON.parse(localStorage.getItem(TOKEN_KEY)) || null;
  } catch {
    return null;
  }
}

export function saveAuth(auth) {
  if (auth) localStorage.setItem(TOKEN_KEY, JSON.stringify(auth));
  else localStorage.removeItem(TOKEN_KEY);
}

const api = axios.create({ baseURL: `${API_URL}/api/v1` });

// Gắn access token vào mỗi request
api.interceptors.request.use((config) => {
  const auth = loadAuth();
  if (auth?.accessToken) config.headers.Authorization = `Bearer ${auth.accessToken}`;
  return config;
});

// Hết hạn access token (401) thì dùng refresh token lấy token mới rồi gọi lại 1 lần
let refreshing = null;
api.interceptors.response.use(
  (res) => res,
  async (error) => {
    const original = error.config;
    const auth = loadAuth();
    const isAuthCall = original?.url?.startsWith('/auth/');
    if (error.response?.status === 401 && auth?.refreshToken && !original._retry && !isAuthCall) {
      original._retry = true;
      try {
        refreshing ??= axios
          .post(`${API_URL}/api/v1/auth/refresh`, { refreshToken: auth.refreshToken })
          .then((r) => r.data)
          .finally(() => (refreshing = null));
        const fresh = await refreshing;
        saveAuth(fresh);
        original.headers.Authorization = `Bearer ${fresh.accessToken}`;
        return api(original);
      } catch {
        saveAuth(null);
        window.dispatchEvent(new Event('auth:logout'));
      }
    }
    return Promise.reject(error);
  }
);

// Lấy thông báo lỗi dễ đọc từ response của backend
export function errorMessage(err) {
  const data = err?.response?.data;
  if (!data) return 'Không kết nối được tới máy chủ. Kiểm tra backend đã chạy chưa.';
  if (typeof data === 'string') return data;
  if (data.error) return data.error;
  if (data.message) return data.message;
  return Object.values(data).join('. ');
}

export default api;
