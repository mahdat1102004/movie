import api from './client';

const data = (r) => r.data;

export const bookingApi = {
  seatMap: (showtimeId) => api.get(`/booking/showtimes/${showtimeId}/seats`).then(data),
  hold: (showtimeId, seatIds, tickets) => api.post('/booking/hold', { showtimeId, seatIds, tickets }).then(data),
  get: (id) => api.get(`/booking/${id}`).then(data),
  cancel: (id, reason) => api.put(`/booking/${id}/cancel`, reason ? { reason } : {}).then(data),
  startPayment: (id) => api.post(`/booking/${id}/payment/start`).then(data),
  confirmPayment: (id, paymentRef) => api.post(`/booking/${id}/payment/confirm`, { paymentRef }).then(data),
  mine: () => api.get('/booking/my-bookings').then(data),
};
