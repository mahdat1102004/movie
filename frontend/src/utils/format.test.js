import { describe, expect, it } from 'vitest';
import { addDays, duration, fullDate, money, shortDate, timeOf, toIsoDate } from './format';

describe('format', () => {
  it('cộng ngày qua tháng và năm', () => {
    expect(addDays('2026-12-31', 1)).toBe('2027-01-01');
    expect(addDays('2026-03-01', -1)).toBe('2026-02-28');
  });

  it('định dạng ngày giờ', () => {
    expect(toIsoDate(new Date(2026, 0, 5))).toBe('2026-01-05');
    expect(shortDate('2026-12-05')).toBe('05/12');
    expect(timeOf('2026-12-14T09:05:00')).toBe('09:05');
    expect(fullDate(null)).toBe('Đang cập nhật');
  });

  it('thời lượng phim', () => {
    expect(duration(126)).toBe('2 giờ 6 phút');
    expect(duration(120)).toBe('2 giờ');
    expect(duration(45)).toBe('45 phút');
    expect(duration(0)).toBe('');
  });

  it('tiền Việt có dấu chấm ngàn', () => {
    expect(money(150000)).toBe('150.000đ');
    expect(money(null)).toBe('0đ');
  });
});
