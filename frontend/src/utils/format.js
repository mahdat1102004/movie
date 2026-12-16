const WEEKDAYS = ['CN', 'T2', 'T3', 'T4', 'T5', 'T6', 'T7'];

export function toIsoDate(d) {
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export function addDays(iso, n) {
  const d = new Date(`${iso}T00:00:00`);
  d.setDate(d.getDate() + n);
  return toIsoDate(d);
}

export function parseIsoDate(s) {
  const [y, m, d] = s.split('-').map(Number);
  return new Date(y, m - 1, d);
}

export function weekdayLabel(isoDate) {
  const d = parseIsoDate(isoDate);
  if (isoDate === toIsoDate(new Date())) return 'Hôm nay';
  return WEEKDAYS[d.getDay()];
}

export function shortDate(isoDate) {
  const d = parseIsoDate(isoDate);
  return `${String(d.getDate()).padStart(2, '0')}/${String(d.getMonth() + 1).padStart(2, '0')}`;
}

export function fullDate(isoDate) {
  if (!isoDate) return 'Đang cập nhật';
  const d = parseIsoDate(isoDate.slice(0, 10));
  return d.toLocaleDateString('vi-VN');
}

export function timeOf(dateTime) {
  return dateTime?.slice(11, 16);
}

export function duration(minutes) {
  if (!minutes) return '';
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  return h ? `${h} giờ ${m ? `${m} phút` : ''}`.trim() : `${m} phút`;
}

export function money(vnd) {
  return `${Number(vnd || 0).toLocaleString('vi-VN')}đ`;
}

export const AGE_LABEL = {
  P: 'Mọi lứa tuổi',
  K: 'Dưới 13 tuổi cần người lớn đi kèm',
  T13: 'Từ 13 tuổi trở lên',
  T16: 'Từ 16 tuổi trở lên',
  T18: 'Từ 18 tuổi trở lên',
};

export const STATUS_LABEL = {
  NOW_SHOWING: 'Đang chiếu',
  COMING_SOON: 'Sắp chiếu',
  ENDED: 'Ngừng chiếu',
};

export const SEAT_TYPE_LABEL = {
  NORMAL: 'Thường',
  VIP: 'VIP',
  COUPLE: 'Ghế đôi',
};

export const BOOKING_STATUS_TEXT = {
  PENDING: 'Đang giữ ghế',
  PAYING: 'Đang thanh toán',
  PAID: 'Đã thanh toán',
  CANCELLED: 'Đã hủy',
  EXPIRED: 'Hết thời gian giữ ghế',
};

export const REFUND_TEXT = {
  PENDING: 'Đang hoàn tiền',
  DONE: 'Đã hoàn tiền',
};
