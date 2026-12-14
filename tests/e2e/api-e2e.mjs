import { execFileSync } from 'node:child_process';
import { writeFileSync, mkdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const API = process.env.E2E_API || 'http://localhost:8080/api/v1';
const MAILPIT = process.env.E2E_MAILPIT || 'http://localhost:8025';
const ADMIN_USER = process.env.E2E_ADMIN_USER || '';
const ADMIN_PASS = process.env.E2E_ADMIN_PASS || '';
const BANK_ACCOUNT_ID = process.env.SEPAY_BANK_ACCOUNT_ID || '';
const PAY_TIMEOUT = Number(process.env.E2E_PAY_TIMEOUT || 360);
const REDIS_CONTAINER = process.env.E2E_REDIS_CONTAINER || 'movie-redis';
const HERE = dirname(fileURLToPath(import.meta.url));
const RUN = Date.now().toString(36).slice(-6);
const PASSWORD = `E2e@${RUN}Pw`;

const results = [];
const created = { users: [], bookings: [] };
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

function record(id, name, expected, actual, pass, note = '') {
  results.push({ id, name, expected, actual: String(actual), pass, note });
  const mark = pass === null ? 'SKIP' : pass ? 'PASS' : 'FAIL';
  console.log(`${mark.padEnd(4)} ${id} ${name} | mong đợi: ${expected} | thực tế: ${actual}${note ? ' | ' + note : ''}`);
}

async function call(method, path, { token, body, headers = {} } = {}) {
  const res = await fetch(path.startsWith('http') ? path : API + path, {
    method,
    headers: {
      ...(body ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...headers,
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  let json = null;
  try { json = text ? JSON.parse(text) : null; } catch { json = null; }
  return { status: res.status, json, text, headers: res.headers };
}

function clearRateLimit() {
  try {
    const keys = execFileSync('docker', ['exec', REDIS_CONTAINER, 'redis-cli', '--scan', '--pattern', 'rl:*'], { encoding: 'utf8' })
      .split(/\r?\n/).filter(Boolean);
    if (keys.length) execFileSync('docker', ['exec', REDIS_CONTAINER, 'redis-cli', 'del', ...keys]);
    return keys.length;
  } catch {
    return -1;
  }
}

function phone() {
  return '09' + String(Math.floor(Math.random() * 1e8)).padStart(8, '0');
}

async function register(suffix) {
  const userName = `e2e${RUN}${suffix}`;
  const email = `${userName}@example.test`;
  const r = await call('POST', '/auth/register', {
    body: {
      fullName: 'Khach Kiem Thu', birthDate: '2000-05-20', phone: phone(), userName, email,
      password: PASSWORD, confirmPassword: PASSWORD, acceptTerms: true,
    },
  });
  if (r.status < 300) created.users.push(userName);
  return { ...r, userName, email };
}

async function login(userName, password) {
  const r = await call('POST', '/auth/login', { body: { userName, password } });
  return { ...r, token: r.json?.accessToken || r.json?.token || r.json?.data?.accessToken };
}

async function pickShowtime() {
  const movies = (await call('GET', '/catalog/movies?status=NOW_SHOWING&size=20')).json?.content || [];
  const minStart = Date.now() + 3 * 3600 * 1000;
  for (const m of movies) {
    const dates = (await call('GET', `/catalog/showtimes/movie/${m.id}/dates`)).json || [];
    for (const d of dates) {
      const list = (await call('GET', `/catalog/showtimes/movie/${m.id}?date=${d}`)).json || [];
      for (const s of list) {
        if (new Date(s.startTime).getTime() < minStart) continue;
        const map = (await call('GET', `/booking/showtimes/${s.id}/seats`)).json;
        if (!map?.bookable) continue;
        const free = map.seats.filter((x) => x.seatType === 'NORMAL' && x.status === 'AVAILABLE');
        if (free.length >= 6) return { showtime: s, map, free };
      }
    }
  }
  return null;
}

async function seatStatus(showtimeId, seatId) {
  const map = (await call('GET', `/booking/showtimes/${showtimeId}/seats`)).json;
  return map?.seats.find((x) => x.id === seatId)?.status;
}

function simulateTransfer(amount, code) {
  if (!BANK_ACCOUNT_ID) return { ok: false, note: 'thiếu SEPAY_BANK_ACCOUNT_ID' };
  try {
    const out = execFileSync('sepay', ['sandbox', 'simulate', 'payment_in', '--bank-account', BANK_ACCOUNT_ID,
      '--amount', String(amount), '--code', code], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'], shell: process.platform === 'win32' });
    return { ok: true, note: out.trim().split(/\r?\n/).pop() };
  } catch (e) {
    return { ok: false, note: (e.stderr || e.message || '').toString().trim().slice(0, 160) };
  }
}

async function main() {
  console.log(`Chạy kiểm thử API đầu-cuối, mã lượt ${RUN}, API ${API}`);
  const cleared = clearRateLimit();
  console.log(cleared >= 0 ? `Đã xóa ${cleared} khóa giới hạn truy cập cũ` : 'Không xóa được khóa giới hạn truy cập (bỏ qua)');

  const movies = await call('GET', '/catalog/movies?status=NOW_SHOWING&size=5');
  record('E2E-01', 'Xem danh sách phim không cần đăng nhập', '200 + có phim', `${movies.status}, ${movies.json?.content?.length ?? 0} phim`,
    movies.status === 200 && movies.json?.content?.length > 0);

  const weak = await call('POST', '/auth/register', {
    body: { fullName: 'A', birthDate: '2030-01-01', phone: '123', userName: '1x', email: 'sai', password: '123', confirmPassword: '456', acceptTerms: false },
  });
  record('E2E-02', 'Đăng ký dữ liệu sai bị từ chối', '400', weak.status, weak.status === 400);

  const a = await register('a');
  record('E2E-03', 'Đăng ký tài khoản mới hợp lệ', '200/201', a.status, a.status === 200 || a.status === 201, a.userName);
  const b = await register('b');

  const dup = await call('POST', '/auth/register', {
    body: { fullName: 'Khach Trung', birthDate: '2000-05-20', phone: phone(), userName: `e2e${RUN}c`, email: a.email,
      password: PASSWORD, confirmPassword: PASSWORD, acceptTerms: true },
  });
  record('E2E-04', 'Đăng ký trùng email bị từ chối', '409', dup.status, dup.status === 409);

  const wrong = await login(a.userName, 'SaiMatKhau@1');
  record('E2E-05', 'Đăng nhập sai mật khẩu', '401', wrong.status, wrong.status === 401);

  const la = await login(a.userName, PASSWORD);
  const lb = await login(b.email, PASSWORD);
  record('E2E-06', 'Đăng nhập đúng (username và email)', '200 + có token', `${la.status}/${lb.status}`, la.status === 200 && lb.status === 200 && !!la.token && !!lb.token);
  if (!la.token || !lb.token) throw new Error('Không đăng nhập được, dừng.');

  const me = await call('GET', '/auth/me', { token: la.token });
  record('E2E-07', 'Lấy thông tin tài khoản bằng token', '200 đúng username', `${me.status} ${me.json?.userName ?? me.json?.username ?? ''}`,
    me.status === 200 && JSON.stringify(me.json).includes(a.userName));

  const noToken = await call('GET', '/booking/my-bookings');
  record('E2E-08', 'Gọi API cần đăng nhập mà không có token', '401', noToken.status, noToken.status === 401);

  const fake = await call('GET', '/booking/my-bookings', { headers: { Authorization: 'Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ4In0.sai' } });
  record('E2E-09', 'Token giả mạo', '401', fake.status, fake.status === 401);

  const adminAsUser = await call('GET', '/catalog/admin/overview', { token: la.token });
  const writeAsUser = await call('POST', '/catalog/movies', { token: la.token, body: { title: 'Phim lạ' } });
  record('E2E-10', 'Khách gọi API quản trị / sửa phim', '403', `${adminAsUser.status}/${writeAsUser.status}`, adminAsUser.status === 403 && writeAsUser.status === 403);

  const internal = await call('GET', '/booking/internal/bookings/abc', { token: la.token });
  record('E2E-11', 'Gọi đường dẫn nội bộ qua gateway', '404', internal.status, internal.status === 404);

  const picked = await pickShowtime();
  record('E2E-12', 'Xem sơ đồ ghế suất chiếu (công khai)', 'có suất còn >= 6 ghế thường', picked ? `${picked.showtime.cinemaName} ${picked.showtime.startTime}` : 'không có', !!picked);
  if (!picked) throw new Error('Không có suất chiếu phù hợp, dừng.');
  const st = picked.showtime.id;
  const [raceSeat, cancelSeat, paySeat] = picked.free.slice(-3).map((s) => s.id);

  const race = await Promise.all([
    call('POST', '/booking/hold', { token: la.token, body: { showtimeId: st, seatIds: [raceSeat] } }),
    call('POST', '/booking/hold', { token: lb.token, body: { showtimeId: st, seatIds: [raceSeat] } }),
  ]);
  const winners = race.filter((r) => r.status === 200 || r.status === 201);
  const losers = race.filter((r) => r.status === 409);
  record('E2E-13', '2 khách giữ cùng 1 ghế cùng lúc', '1 người được, 1 người 409', race.map((r) => r.status).join('/'),
    winners.length === 1 && losers.length === 1);
  const winner = winners[0];
  const winnerToken = winner === race[0] ? la.token : lb.token;
  const otherToken = winner === race[0] ? lb.token : la.token;
  if (winner?.json?.id) created.bookings.push(winner.json.id);

  const held = await seatStatus(st, raceSeat);
  record('E2E-14', 'Ghế vừa giữ không còn trống trên sơ đồ', 'khác AVAILABLE', held, held && held !== 'AVAILABLE');

  const peek = await call('GET', `/booking/${winner?.json?.id}`, { token: otherToken });
  record('E2E-15', 'Khách khác xem đơn không phải của mình', '403/404', peek.status, peek.status === 403 || peek.status === 404);

  const holdB = await call('POST', '/booking/hold', { token: otherToken, body: { showtimeId: st, seatIds: [cancelSeat] } });
  if (holdB.json?.id) created.bookings.push(holdB.json.id);
  const cancelB = await call('PUT', `/booking/${holdB.json?.id}/cancel`, { token: otherToken, body: {} });
  const afterCancel = await seatStatus(st, cancelSeat);
  record('E2E-16', 'Hủy đơn đang giữ thì ghế trống lại', `200 + AVAILABLE`, `${cancelB.status} ${afterCancel}`, cancelB.status === 200 && afterCancel === 'AVAILABLE');

  const hold = await call('POST', '/booking/hold', { token: winnerToken, body: { showtimeId: st, seatIds: [paySeat] } });
  if (hold.json?.id) created.bookings.push(hold.json.id);
  const bookingId = hold.json?.id;
  const pay = await call('POST', '/payments/checkout', { token: winnerToken, body: { bookingId } });
  const transfer = pay.json?.transfer;
  record('E2E-17', 'Tạo thanh toán chuyển khoản QR SePay', '200 + mã CT, đúng số tiền, có QR',
    `${pay.status} ${transfer?.content ?? '-'} ${transfer?.amount ?? '-'}đ`,
    (pay.status === 200 || pay.status === 201) && /^CT/i.test(transfer?.content || '') && transfer?.amount === hold.json?.totalPrice && !!transfer?.qrUrl);

  let paid = null;
  if (transfer) {
    const sim = simulateTransfer(transfer.amount, transfer.content);
    record('E2E-18', 'Giả lập khách chuyển khoản (sepay sandbox simulate)', 'CLI chạy được', sim.ok ? 'ok' : 'lỗi', sim.ok ? true : null, sim.note);
    if (sim.ok) {
      const started = Date.now();
      let triggered = false;
      while (Date.now() - started < PAY_TIMEOUT * 1000) {
        const bk = await call('GET', `/booking/${bookingId}`, { token: winnerToken });
        if (bk.json?.status === 'PAID') { paid = bk.json; break; }
        if (!triggered && Date.now() - started > 15000 && ADMIN_USER) {
          const adm = await login(ADMIN_USER, ADMIN_PASS);
          if (adm.token) await call('POST', '/payments/admin/reconcile-runs', { token: adm.token });
          triggered = true;
        }
        await sleep(3000);
      }
      const secs = Math.round((Date.now() - started) / 1000);
      record('E2E-19', 'Nhận tiền thì vé chuyển PAID, có mã vé', `PAID trong ${PAY_TIMEOUT}s`, paid ? `PAID sau ~${secs}s, ${paid.ticketCode}` : 'chưa PAID',
        !!paid && !!paid.ticketCode, triggered ? 'có gọi job đối soát' : 'qua webhook');
    }
  }

  if (paid) {
    let mail = null;
    for (let i = 0; i < 10 && !mail; i++) {
      const winnerEmail = winnerToken === la.token ? a.email : b.email;
      const s = await call('GET', `${MAILPIT}/api/v1/search?query=${encodeURIComponent('to:' + winnerEmail)}`);
      mail = s.json?.messages?.find((m) => /Vé xem phim/i.test(m.Subject || '')) || null;
      if (!mail) await sleep(2000);
    }
    record('E2E-20', 'Email vé kèm QR gửi tới khách (Mailpit)', 'có thư', mail ? mail.Subject : 'không có', !!mail);

    const mine = await call('GET', '/booking/my-bookings', { token: winnerToken });
    const list = Array.isArray(mine.json) ? mine.json : mine.json?.content || [];
    record('E2E-21', 'Vé xuất hiện ở "Vé của tôi"', 'có đơn PAID', list.some((x) => x.id === bookingId && x.status === 'PAID'),
      list.some((x) => x.id === bookingId && x.status === 'PAID'));

    const steal = await call('POST', '/booking/hold', { token: otherToken, body: { showtimeId: st, seatIds: [paySeat] } });
    record('E2E-22', 'Giữ ghế đã bán', '409', steal.status, steal.status === 409);

    const refund = await call('PUT', `/booking/${bookingId}/cancel`, { token: winnerToken, body: { reason: 'Kiểm thử tự động' } });
    const freed = await seatStatus(st, paySeat);
    record('E2E-23', 'Hủy vé đã thanh toán trước giờ chiếu', '200, ghế trống, yêu cầu hoàn tiền',
      `${refund.status} ${freed} ${refund.json?.refundStatus ?? ''}`, refund.status === 200 && freed === 'AVAILABLE');
  } else {
    for (const id of ['E2E-20', 'E2E-21', 'E2E-22', 'E2E-23']) record(id, 'Phụ thuộc thanh toán', '-', 'bỏ qua', null);
    if (bookingId) await call('PUT', `/booking/${bookingId}/cancel`, { token: winnerToken, body: {} });
  }
  if (winner?.json?.id) await call('PUT', `/booking/${winner.json.id}/cancel`, { token: winnerToken, body: {} });

  const statuses = [];
  let retryAfter = null;
  for (let i = 0; i < 12; i++) {
    const r = await call('POST', '/auth/login', { body: { userName: `khongton${RUN}`, password: 'Sai@12345' } });
    statuses.push(r.status);
    if (r.status === 429) { retryAfter = r.headers.get('retry-after'); break; }
  }
  record('E2E-24', 'Đăng nhập dồn dập từ 1 IP', '429 + Retry-After', `${statuses.join(',')} retry=${retryAfter}`, statuses.includes(429) && !!retryAfter);
  clearRateLimit();

  const sec = await fetch(API + '/catalog/movies?size=1');
  const want = ['x-frame-options', 'x-content-type-options', 'content-security-policy', 'referrer-policy'];
  const missing = want.filter((h) => !sec.headers.get(h));
  record('E2E-25', 'Header bảo mật trên phản hồi', 'đủ 4 header', missing.length ? 'thiếu ' + missing.join(',') : 'đủ', missing.length === 0);
}

main()
  .catch((e) => {
    console.error('Lỗi:', e.message);
    record('E2E-XX', 'Script dừng giữa chừng', '-', e.message, false);
  })
  .finally(() => {
    const pass = results.filter((r) => r.pass === true).length;
    const fail = results.filter((r) => r.pass === false).length;
    const skip = results.filter((r) => r.pass === null).length;
    console.log(`\nTổng: ${results.length} ca, ${pass} đạt, ${fail} lỗi, ${skip} bỏ qua`);
    console.log(`Dữ liệu tạo ra: tài khoản ${created.users.join(', ') || '-'}; đơn ${created.bookings.join(', ') || '-'}`);
    const outDir = join(HERE, 'results');
    mkdirSync(outDir, { recursive: true });
    writeFileSync(join(outDir, 'last-run.json'), JSON.stringify({ run: RUN, at: new Date().toISOString(), pass, fail, skip, results, created }, null, 2));
    process.exitCode = fail ? 1 : 0;
  });
