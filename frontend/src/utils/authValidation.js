export const PASSWORD_RULES = [
  { test: (p) => p.length >= 8 && p.length <= 64, label: '8 đến 64 ký tự' },
  { test: (p) => /[a-z]/.test(p), label: 'Có chữ thường' },
  { test: (p) => /[A-Z]/.test(p), label: 'Có chữ hoa' },
  { test: (p) => /\d/.test(p), label: 'Có chữ số' },
  { test: (p) => /[^A-Za-z0-9]/.test(p), label: 'Có ký tự đặc biệt' },
  { test: (p) => p.length > 0 && !/\s/.test(p), label: 'Không có khoảng trắng' },
];

export function passwordError(password) {
  if (!password) return 'Vui lòng nhập mật khẩu';
  const failed = PASSWORD_RULES.find((r) => !r.test(password));
  return failed ? `Mật khẩu chưa đạt: ${failed.label.toLowerCase()}` : '';
}

function ageOf(dateStr) {
  const d = new Date(dateStr);
  const now = new Date();
  let age = now.getFullYear() - d.getFullYear();
  const m = now.getMonth() - d.getMonth();
  if (m < 0 || (m === 0 && now.getDate() < d.getDate())) age -= 1;
  return age;
}

export function validateRegister(f) {
  const e = {};
  const name = f.fullName.trim();
  if (!name) e.fullName = 'Vui lòng nhập họ và tên';
  else if (name.length < 2 || name.length > 100) e.fullName = 'Họ và tên phải từ 2 đến 100 ký tự';
  else if (!/^\p{L}[\p{L} .'-]*$/u.test(name)) e.fullName = 'Họ và tên chỉ gồm chữ cái và khoảng trắng';

  if (!f.birthDate) e.birthDate = 'Vui lòng chọn ngày sinh';
  else {
    const age = ageOf(f.birthDate);
    if (Number.isNaN(age) || new Date(f.birthDate) >= new Date()) e.birthDate = 'Ngày sinh không hợp lệ';
    else if (age < 13) e.birthDate = 'Bạn phải đủ 13 tuổi để đăng ký';
    else if (age > 120) e.birthDate = 'Ngày sinh không hợp lệ';
  }

  const phone = f.phone.replace(/\s/g, '');
  if (!phone) e.phone = 'Vui lòng nhập số điện thoại';
  else if (!/^(0|\+84)(3|5|7|8|9)\d{8}$/.test(phone)) e.phone = 'Số điện thoại Việt Nam không hợp lệ (ví dụ 0912345678)';

  const user = f.userName.trim();
  if (!user) e.userName = 'Vui lòng nhập tên đăng nhập';
  else if (!/^[a-zA-Z][a-zA-Z0-9_.]{3,19}$/.test(user)) e.userName = 'Tên đăng nhập 4-20 ký tự, bắt đầu bằng chữ, chỉ gồm chữ, số, dấu _ hoặc .';

  const email = f.email.trim();
  if (!email) e.email = 'Vui lòng nhập email';
  else if (email.length > 100 || !/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(email)) e.email = 'Email không đúng định dạng';

  const pw = passwordError(f.password);
  if (pw) e.password = pw;
  else if (user && f.password.toLowerCase().includes(user.toLowerCase())) e.password = 'Mật khẩu không được chứa tên đăng nhập';

  if (!f.confirmPassword) e.confirmPassword = 'Vui lòng nhập lại mật khẩu';
  else if (f.confirmPassword !== f.password) e.confirmPassword = 'Mật khẩu nhập lại không khớp';

  if (!f.acceptTerms) e.acceptTerms = 'Bạn cần đồng ý điều khoản để đăng ký';
  return e;
}

export function serverFieldErrors(err) {
  const data = err?.response?.data;
  if (!data || typeof data !== 'object') return {};
  const skip = new Set(['error', 'message', 'retryAfter', 'status', 'timestamp', 'path']);
  return Object.fromEntries(Object.entries(data).filter(([k, v]) => !skip.has(k) && typeof v === 'string'));
}
