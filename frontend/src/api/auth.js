import api from './client';

export const authApi = {
  login: (userName, password) => api.post('/auth/login', { userName, password }).then((r) => r.data),
  register: (form) => api.post('/auth/register', form).then((r) => r.data),
  me: () => api.get('/auth/me').then((r) => r.data),
  logout: (refreshToken) => api.post('/auth/logout', { refreshToken }).then((r) => r.data),
  forgotPassword: (email) => api.post('/auth/forgot-password', { email }).then((r) => r.data),
  resetPassword: (token, newPassword, confirmPassword) =>
    api.post('/auth/reset-password', { token, newPassword, confirmPassword }).then((r) => r.data),
};
