import { describe, expect, it, vi, afterEach } from 'vitest';
import { passwordError, serverFieldErrors, validateRegister } from './authValidation';

const valid = {
  fullName: 'Nguyễn Văn An',
  birthDate: '2000-05-20',
  phone: '0912345678',
  userName: 'nguyenvanan',
  email: 'an@example.test',
  password: 'Matkhau@2026',
  confirmPassword: 'Matkhau@2026',
  acceptTerms: true,
};

afterEach(() => vi.useRealTimers());

describe('passwordError', () => {
  it.each([
    ['', 'Vui lòng nhập mật khẩu'],
    ['Ab@1', '8 đến 64 ký tự'],
    ['matkhau@2026', 'có chữ hoa'],
    ['MATKHAU@2026', 'có chữ thường'],
    ['Matkhau@abcd', 'có chữ số'],
    ['Matkhau12026', 'có ký tự đặc biệt'],
    ['Mat khau@2026', 'không có khoảng trắng'],
  ])('mật khẩu "%s" bị báo lỗi', (pw, msg) => {
    expect(passwordError(pw)).toContain(msg);
  });

  it('mật khẩu mạnh thì không lỗi', () => {
    expect(passwordError('Matkhau@2026')).toBe('');
  });
});

describe('validateRegister', () => {
  it('form hợp lệ không có lỗi', () => {
    expect(validateRegister(valid)).toEqual({});
  });

  it('báo lỗi từng trường khi bỏ trống', () => {
    const e = validateRegister({ fullName: ' ', birthDate: '', phone: '', userName: '', email: '', password: '', confirmPassword: '', acceptTerms: false });
    expect(Object.keys(e).sort()).toEqual(['acceptTerms', 'birthDate', 'confirmPassword', 'email', 'fullName', 'password', 'phone', 'userName']);
  });

  it.each(['0123456789', '091234567', '+8491234567', '09123456789', '0612345678'])('SĐT sai "%s"', (phone) => {
    expect(validateRegister({ ...valid, phone }).phone).toBeTruthy();
  });

  it.each(['0912 345 678', '+84912345678', '0381234567'])('SĐT đúng "%s"', (phone) => {
    expect(validateRegister({ ...valid, phone }).phone).toBeUndefined();
  });

  it.each(['1abc', 'ab', 'ten dang nhap', 'a'.repeat(21), 'user@x'])('tên đăng nhập sai "%s"', (userName) => {
    expect(validateRegister({ ...valid, userName }).userName).toBeTruthy();
  });

  it('họ tên có số hoặc ký tự lạ bị chặn', () => {
    expect(validateRegister({ ...valid, fullName: 'An123' }).fullName).toBeTruthy();
    expect(validateRegister({ ...valid, fullName: '<script>' }).fullName).toBeTruthy();
  });

  it('email sai định dạng', () => {
    expect(validateRegister({ ...valid, email: 'an@example' }).email).toBeTruthy();
    expect(validateRegister({ ...valid, email: 'an example@x.vn' }).email).toBeTruthy();
  });

  it('dưới 13 tuổi hoặc ngày sinh ở tương lai bị chặn', () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-12-14T10:00:00'));
    expect(validateRegister({ ...valid, birthDate: '2014-12-15' }).birthDate).toContain('13 tuổi');
    expect(validateRegister({ ...valid, birthDate: '2013-12-14' }).birthDate).toBeUndefined();
    expect(validateRegister({ ...valid, birthDate: '2027-01-01' }).birthDate).toBe('Ngày sinh không hợp lệ');
  });

  it('mật khẩu chứa tên đăng nhập hoặc nhập lại không khớp', () => {
    expect(validateRegister({ ...valid, password: 'Nguyenvanan@1', confirmPassword: 'Nguyenvanan@1' }).password).toContain('tên đăng nhập');
    expect(validateRegister({ ...valid, confirmPassword: 'Khac@2026' }).confirmPassword).toContain('không khớp');
  });

  it('chưa tick đồng ý điều khoản', () => {
    expect(validateRegister({ ...valid, acceptTerms: false }).acceptTerms).toBeTruthy();
  });
});

describe('serverFieldErrors', () => {
  it('lấy lỗi theo trường từ phản hồi server, bỏ các khóa chung', () => {
    const err = { response: { data: { error: 'Dữ liệu không hợp lệ', status: 400, phone: 'Số điện thoại đã được sử dụng', retryAfter: 5 } } };
    expect(serverFieldErrors(err)).toEqual({ phone: 'Số điện thoại đã được sử dụng' });
  });

  it('không có phản hồi thì trả rỗng', () => {
    expect(serverFieldErrors(new Error('Network Error'))).toEqual({});
  });
});
