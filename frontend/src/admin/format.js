export const MOVIE_STATUS = {
  NOW_SHOWING: ['success', 'Đang chiếu'],
  COMING_SOON: ['info', 'Sắp chiếu'],
  ENDED: ['', 'Ngừng chiếu'],
};

export const BOOKING_STATUS = {
  PAID: ['success', 'Đã thanh toán'],
  PENDING: ['warning', 'Đang giữ ghế'],
  PAYING: ['brand', 'Đang thanh toán'],
  CANCELLED: ['error', 'Đã hủy'],
  EXPIRED: ['', 'Hết hạn'],
};

export const SHOWTIME_STATUS = {
  SCHEDULED: ['success', 'Đang bán'],
  CANCELLED: ['error', 'Đã hủy'],
};

export const BOOKING_STATUS_LABEL = Object.fromEntries(Object.entries(BOOKING_STATUS).map(([k, v]) => [k, v[1]]));
export const MOVIE_STATUS_LABEL = Object.fromEntries(Object.entries(MOVIE_STATUS).map(([k, v]) => [k, v[1]]));

export function compactMoney(vnd) {
  const n = Number(vnd || 0);
  if (n >= 1e9) return `${(n / 1e9).toFixed(n >= 1e11 ? 0 : n >= 1e10 ? 1 : 2).replace(".", ",")} tỷ`;
  if (n >= 1e6) return `${(n / 1e6).toFixed(n >= 1e7 ? 0 : 1).replace('.', ',')} tr`;
  if (n >= 1e3) return `${Math.round(n / 1e3)}k`;
  return `${n}đ`;
}

export function dateTime(value) {
  if (!value) return '';
  const d = new Date(value);
  return `${d.toLocaleDateString('vi-VN')} ${d.toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' })}`;
}
