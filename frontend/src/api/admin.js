import api from './client';
import { cached } from './cache';

const data = (r) => r.data;
const STATS_TTL = 30 * 1000;
const keep = (key, load) => cached(`admin:${key}`, STATS_TTL, load);

export const adminApi = {
  overview: () => api.get('/catalog/admin/overview').then(data),
  stats: (from, to) => api.get('/booking/admin/stats', { params: { from, to } }).then(data),
  bookings: (params) => api.get('/booking/admin/bookings', { params }).then(data),
  analytics: (from, to) => keep(`analytics:${from}:${to}`, () => api.get('/booking/admin/analytics', { params: { from, to } }).then(data)),
  capacity: (from, to) => keep(`capacity:${from}:${to}`, () => api.get('/catalog/admin/capacity', { params: { from, to } }).then(data)),
  breakdown: (from, to) => keep(`breakdown:${from}:${to}`, () => api.get('/booking/admin/breakdown', { params: { from, to } }).then(data)),
  monthlyCapacity: (from, to) => keep(`monthly:${from}:${to}`, () => api.get('/catalog/admin/capacity/monthly', { params: { from, to } }).then(data)),
  registrations: (months) => keep(`registrations:${months}`, () => api.get('/auth/admin/registrations', { params: { months } }).then(data)),

  movies: (params) => api.get('/catalog/movies', { params }).then(data),
  createMovie: (body) => api.post('/catalog/movies', body).then(data),
  updateMovie: (id, body) => api.put(`/catalog/movies/${id}`, body).then(data),
  deleteMovie: (id) => api.delete(`/catalog/movies/${id}`).then(data),
  uploadPoster: (file) => {
    const form = new FormData();
    form.append('file', file);
    return api.post('/catalog/files/posters', form).then(data);
  },

  cinemas: () => api.get('/catalog/admin/cinemas').then(data),
  createCinema: (body) => api.post('/catalog/cinemas', body).then(data),
  updateCinema: (id, body) => api.put(`/catalog/cinemas/${id}`, body).then(data),
  cloneCinema: (id, body) => api.post(`/catalog/cinemas/${id}/clone`, body).then(data),
  deactivateCinema: (id) => api.delete(`/catalog/cinemas/${id}`).then(data),

  rooms: () => api.get('/catalog/admin/rooms').then(data),
  seatMap: (roomId) => api.get(`/catalog/rooms/${roomId}/seats`).then(data),
  createRoom: (body) => api.post('/catalog/rooms', body).then(data),
  renameRoom: (id, name) => api.patch(`/catalog/rooms/${id}`, { name }).then(data),
  deleteRoom: (id) => api.delete(`/catalog/rooms/${id}`).then(data),

  incidents: (params) => api.get('/payments/admin/incidents', { params }).then(data),
  incidentOpenCount: () => api.get('/payments/admin/incidents/open-count').then(data),
  incident: (id) => api.get(`/payments/admin/incidents/${id}`).then(data),
  incidentAction: (id, action, note) => api.post(`/payments/admin/incidents/${id}/actions`, { action, note }).then(data),
  reconcileRuns: (params) => api.get('/payments/admin/reconcile-runs', { params }).then(data),
  reconcileRun: (id) => api.get(`/payments/admin/reconcile-runs/${id}`).then(data),
  runReconcile: () => api.post('/payments/admin/reconcile-runs').then(data),
  payments: (params) => api.get('/payments/admin/payments', { params }).then(data),

  showtimes: (params) => api.get('/catalog/admin/showtimes', { params }).then(data),
  createShowtime: (body) => api.post('/catalog/showtimes', body).then(data),
  cancelShowtime: (id) => api.patch(`/catalog/showtimes/${id}/cancel`).then(data),
};
