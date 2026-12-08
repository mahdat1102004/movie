import api from './client';

const data = (r) => r.data;

export const paymentApi = {
  create: (bookingId) => api.post('/payments/checkout', { bookingId }).then(data),
  latest: (bookingId) => api.get(`/payments/booking/${bookingId}`).then(data),
  vnpayReturn: (search) => api.get(`/payments/vnpay/return${search}`).then(data),
  sepayReturn: (txnRef, result) => api.get('/payments/sepay/return', { params: { txnRef, result } }).then(data),
  mockOrder: (q) => api.get('/payments/mock/order', { params: { q } }).then(data),
  mockPay: (query, outcome) => api.post('/payments/mock/pay', { query, outcome }).then(data),
};

export function redirectToGateway(payment) {
  if (!payment.formFields) {
    window.location.assign(payment.payUrl);
    return;
  }
  const form = document.createElement('form');
  form.method = 'POST';
  form.action = payment.payUrl;
  Object.entries(payment.formFields).forEach(([name, value]) => {
    const input = document.createElement('input');
    input.type = 'hidden';
    input.name = name;
    input.value = value;
    form.appendChild(input);
  });
  document.body.appendChild(form);
  form.submit();
}

export const ticketQrValue = (booking) => `${booking.ticketCode}|${booking.id}`;
