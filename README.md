# Hệ thống đặt vé xem phim — Microservice

Đồ án môn học. Backend Spring Boot (Java 17) theo kiến trúc microservice, frontend React + Vite.

## Tiến độ

| Ngày | Nội dung | Trạng thái |
|---|---|---|
| 1 | Hạ tầng Docker + MySQL, `api-gateway`, `auth-service`, frontend đăng nhập/đăng ký | ✅ |
| 2 | `catalog-service` (phim, rạp, phòng, ghế, suất chiếu), trang phim + lịch chiếu | ✅ |
| 3 | `booking-service` + Redis giữ ghế, trang chọn ghế | ✅ |
| 4 | `payment-service` (SePay hoặc VNPay, job đối soát 5 phút), `notification-service` + RabbitMQ, vé của tôi, sự cố, Grafana + Loki | ✅ |
| 5 | Trang quản trị, kiểm thử (151 ca, xem docs/KIEM-THU.md) | ✅ |

## Kiến trúc hiện tại (Ngày 4)

```
                                                  ┌─► auth-service    :8083 ──► MySQL (auth_db)
Trình duyệt (React :5173) ──► api-gateway :8080 ──┼─► catalog-service :8081 ──► MySQL (catalog_db)
        │                     (kiểm JWT, CORS,    ├─► booking-service :8082 ──► MySQL (booking_db), Redis (giữ ghế)
        │                      giới hạn request)  └─► payment-service :8084 ──► MySQL (payment_db), VNPay sandbox
        └──► VNPay (trang thanh toán) ──► quay lại /payment/vnpay-return, IPN gọi về gateway

RabbitMQ (topic exchange)
  payment.events : payment.succeeded, payment.failed, payment.refunded
  booking.events : booking.confirmed, booking.refund-requested
  movie.dlx      : booking.dlq, payment.dlq, notification.dlq (tin nhắn lỗi sau 3 lần thử)

  payment-service ──payment.succeeded/failed──► booking-service (xác nhận vé hoặc hủy đơn, nhả ghế)
  booking-service ──booking.confirmed────────► notification-service (email vé kèm QR) và payment-service
  booking-service ──booking.refund-requested─► payment-service (gọi VNPay hoàn tiền) ──payment.refunded──► email hoàn tiền

Log mọi container ──► Alloy ──► Loki ──► Grafana :3001 (dashboard thanh toán, cảnh báo qua email)
```

Lần chạy đầu, `catalog-service` tự tạo dữ liệu mẫu: 9 phim (6 đang chiếu, 3 sắp chiếu), 3 rạp,
mỗi rạp 2 phòng kèm sơ đồ ghế, và lịch chiếu 7 ngày tới. Khi lịch chiếu cũ hết hạn, khởi động lại
service sẽ tạo lịch mới. Tắt bằng `SEED_DATA=false` trong `.env`.

## Chạy

Cần Docker Desktop và Node.js 20+.

```bash
cp .env.example .env            # điền secret
docker compose up -d --build    # backend + RabbitMQ, Mailpit, Loki, Grafana
cd frontend && npm install && npm run dev   # mở http://localhost:5173
```

Kiểm tra: http://localhost:8080/actuator/health trả về `UP`.

| Công cụ | Địa chỉ |
|---|---|
| Mailpit (hộp thư email vé, hoàn tiền, cảnh báo) | http://localhost:8025 |
| RabbitMQ quản lý hàng đợi | http://localhost:15673 (`cineticket` / `cineticket`) |
| Grafana (log, dashboard, cảnh báo) | http://localhost:3001 (xem không cần đăng nhập, quản trị `admin` / `admin`) |

Máy ít RAM: mỗi service Java giới hạn heap 256 MB (booking 384 MB), Loki, Grafana, Alloy, RabbitMQ đều có `mem_limit`. Cần tiết kiệm thêm thì tắt phần log: `docker compose stop grafana loki alloy`.

Dữ liệu mẫu nằm trong `docker/mysql/seed-*.sql` (phim, rạp, phòng, ghế, suất chiếu, tài khoản, đơn đặt vé). MySQL chỉ nạp các file này khi volume còn trống, nên nếu máy đã chạy trước đó thì xóa volume để nạp lại:

```bash
docker compose down -v && docker compose up -d --build
```

File `seed-z-demo-data.sql` sinh dữ liệu demo cho trang Phân tích kinh doanh: 6000 khách đăng ký từ tháng 9/2026, 5 phim đã ngừng chiếu, suất chiếu từ 07/09 đến 03/12/2026 và các đơn đã thanh toán. Lần nạp đầu mất vài phút.

Tài khoản demo:

| Vai trò | Tên đăng nhập | Mật khẩu |
|---|---|---|
| Quản trị | `admin` | `Admin@123` |
| Khách | `khach0001` đến `khach6000` | `Khach@123` |

## API (qua gateway)

### Ngày 1: auth

| Method | Đường dẫn | Mô tả |
|---|---|---|
| POST | `/api/v1/auth/register` | Đăng ký `{userName, email, password}` |
| POST | `/api/v1/auth/login` | Đăng nhập, trả `accessToken`, `refreshToken` |
| POST | `/api/v1/auth/refresh` | Lấy access token mới |
| GET | `/api/v1/auth/me` | Thông tin tài khoản (cần token) |
| POST | `/api/v1/auth/logout` | Thu hồi refresh token |
| POST | `/api/v1/auth/change-password` | Đổi mật khẩu |

### Ngày 2: catalog

GET công khai; POST/PUT/PATCH/DELETE cần token tài khoản `ADMIN`.

| Method | Đường dẫn | Mô tả |
|---|---|---|
| GET | `/api/v1/catalog/movies?status=NOW_SHOWING&keyword=&page=0&size=12` | Danh sách phim (phân trang) |
| GET | `/api/v1/catalog/movies/{id}` | Chi tiết phim |
| POST/PUT/DELETE | `/api/v1/catalog/movies[/{id}]` | Thêm, sửa, xóa phim |
| GET | `/api/v1/catalog/cinemas?city=` | Danh sách rạp |
| POST/PUT/DELETE | `/api/v1/catalog/cinemas[/{id}]` | Thêm, sửa, ngừng hoạt động rạp |
| GET | `/api/v1/catalog/rooms/cinema/{cinemaId}` | Phòng của rạp |
| GET | `/api/v1/catalog/rooms/{id}/seats` | Sơ đồ ghế |
| POST | `/api/v1/catalog/rooms` | Tạo phòng, tự sinh ghế `{cinemaId, name, rowCount, columnCount, vipRows}` |
| GET | `/api/v1/catalog/showtimes/movie/{movieId}?date=yyyy-MM-dd&city=` | Suất chiếu của phim theo ngày |
| GET | `/api/v1/catalog/showtimes/movie/{movieId}/dates` | Các ngày phim có suất |
| GET | `/api/v1/catalog/showtimes/{id}` | Chi tiết suất chiếu |
| POST | `/api/v1/catalog/showtimes` | Tạo suất `{movieId, roomId, startTime, basePrice}`, chặn trùng giờ trong phòng |
| PATCH | `/api/v1/catalog/showtimes/{id}/cancel` | Hủy suất chiếu |

Giờ kết thúc suất = giờ bắt đầu + thời lượng phim + 15 phút dọn phòng.

### Ngày 3: booking

Xem sơ đồ ghế công khai; các API còn lại cần đăng nhập (gateway gắn `X-User-Id` từ JWT).

| Method | Đường dẫn | Mô tả |
|---|---|---|
| GET | `/api/v1/booking/showtimes/{showtimeId}/seats` | Sơ đồ ghế của suất, mỗi ghế có giá và trạng thái `AVAILABLE` / `HELD` / `BOOKED` |
| POST | `/api/v1/booking/hold` | Giữ ghế `{showtimeId, seatIds}`, tạo đơn `PENDING` hết hạn sau 10 phút |
| GET | `/api/v1/booking/{id}` | Chi tiết đơn, kèm số giây giữ ghế còn lại |
| POST | `/api/v1/booking/{id}/payment/start` | Vào bước thanh toán: đơn chuyển `PAYING`, ghế hiện "Đang thanh toán" với người khác |
| POST | `/api/v1/booking/{id}/payment/confirm` | Xác nhận thanh toán (bản demo), gọi lại nhiều lần vẫn chỉ ra một vé |
| PUT | `/api/v1/booking/{id}/cancel` | Hủy giữ ghế, trả ghế lại ngay |
| GET | `/api/v1/booking/my-bookings` | Các đơn của tài khoản đang đăng nhập |

Cách giữ ghế: mỗi ghế là một key Redis `seat-hold:{showtimeId}:{seatId}` ghi bằng `SET NX` với TTL 10 phút,
nên hai người bấm cùng một ghế thì chỉ một người giữ được, người sau nhận lỗi 409. Hủy đơn chỉ xóa key nếu key
vẫn thuộc đơn đó. Job chạy mỗi 30 giây chuyển đơn quá hạn sang `EXPIRED`. Quy tắc: tối đa 8 ghế mỗi lần,
ngừng bán trước giờ chiếu 15 phút, ghế VIP cộng thêm 20.000đ so với giá vé thường. Chọn lại ghế cho cùng
suất thì đơn đang giữ trước đó được hủy tự động.

### Chống hai người đặt trùng một ghế

Tình huống: suất chiếu còn đúng một ghế, A và B bấm cách nhau 40 ms. Hệ thống chặn bằng nhiều lớp, lớp sau vẫn chặn được nếu lớp trước lọt:

| Lớp | Làm gì | Chặn được gì |
|---|---|---|
| Redis (`SET` trong script Lua) | Giữ tất cả ghế của một đơn trong một lệnh nguyên tử: được hết hoặc không được ghế nào. Ghế tự hết hạn theo TTL | Phần lớn tranh chấp khi suất hot, không để dồn hết xuống database |
| Database: cột `active_key` duy nhất | Mỗi ghế của một suất chỉ có một dòng còn hiệu lực (`suất:ghế`). Ghi trùng thì database từ chối, service trả 409 "ghế vừa có người chọn" và không đi tiếp | Trường hợp Redis mất khóa hoặc hai request lọt qua cùng lúc |
| Transaction | Đổi trạng thái, tạo đơn, ghi ghế nằm trong một giao dịch; lỗi giữa chừng thì quay lại hết và nhả khóa Redis | Ghế bị treo khi một bước lỗi |
| Khóa lạc quan (`version` trên đơn) | Hai thao tác cùng sửa một đơn (ví dụ job hết hạn và xác nhận thanh toán) thì thao tác sau bị từ chối | Ghi đè trạng thái đơn |
| Hết hạn tính ngay lúc kiểm tra | Ghế đang giữ mà quá hạn được coi là trống ngay khi người sau chọn, không cần chờ job | Ghế bị "treo oan" giữa hai lần job chạy |
| Thứ tự cố định và thử lại | Khóa ghế theo thứ tự mã ghế, gặp khóa chéo thì tự thử lại tối đa 3 lần | Deadlock khi hai nhóm chọn chéo ghế |

Trạng thái đơn: `PENDING` (giữ ghế 10 phút) → `PAYING` (đang thanh toán trên VNPay, giữ ghế 15 phút) → `PAID`. Quá hạn thì `EXPIRED` và ghế mở lại. Job chạy mỗi 30 giây chỉ để dọn dữ liệu, không phải cách duy nhất để nhả ghế.

Test tái hiện tình huống nằm trong `BookingServiceApplicationTests`: 12 người tranh một ghế, ghế cuối hai người cách nhau 40 ms, Redis mất khóa mà database vẫn chặn.

### Ngày 4: thanh toán trực tuyến (SePay, VNPay), email vé, sự cố

**Luồng thanh toán**

1. Khách bấm "Thanh toán" ở trang xác nhận. Frontend gọi `POST /api/v1/payments/vnpay {bookingId}`.
2. `payment-service` sinh mã giao dịch `vnp_TxnRef`, gọi `booking-service` (API nội bộ, có `X-Internal-Secret`) để chuyển đơn sang `PAYING` và giữ ghế 15 phút, rồi trả link VNPay đã ký HMAC SHA512.
3. Khách trả tiền trên VNPay. VNPay gọi IPN `GET /api/v1/payments/vnpay/ipn` và chuyển trình duyệt về `/payment/vnpay-return`. Cả hai đường đều kiểm chữ ký, kiểm số tiền, và chỉ xử lý mỗi giao dịch một lần (`RspCode 02` nếu đã xử lý).
4. `payment-service` phát `payment.succeeded`. `booking-service` xác nhận vé rồi phát `booking.confirmed`, `notification-service` gửi email vé kèm mã QR (xem ở Mailpit).

**Cổng thanh toán SePay** (ưu tiên khi có khóa): điền `SEPAY_MERCHANT_ID` và `SEPAY_SECRET_KEY` (bản sandbox, dạng `spsk_test_...`) vào `.env`. Khi đó `POST /api/v1/payments/checkout` trả về các trường form đã ký HMAC SHA256 (base64), frontend gửi form sang `pay-sandbox.sepay.vn`. SePay chuyển khách về `/payment/sepay-return`, backend không tin tham số trên URL mà tự gọi API `order/detail` của SePay để biết đơn đã trả chưa. IPN `POST /api/v1/payments/sepay/ipn` kiểm header `X-Secret-Key` khớp `SEPAY_IPN_SECRET`. Job đối soát cũng tra `order/detail`, hoàn tiền dùng `order/voidTransaction`.

Chưa có mã TMN và khóa bí mật thì service tự chạy **cổng giả lập** (`/payment/vnpay-mock`) dùng cùng cách ký và kiểm chữ ký. Trang giả lập có 4 nút: thành công, trả tiền xong nhưng mất kết nối (để thử job đối soát), thẻ không đủ số dư, khách hủy. Điền `VNPAY_TMN_CODE` và `VNPAY_HASH_SECRET` vào `.env` rồi `docker compose up -d payment-service` để chuyển sang VNPay sandbox. Chạy trên máy cá nhân thì VNPay không gọi được IPN về `localhost`, nên trang return và job đối soát sẽ cập nhật kết quả.

**Job đối soát 5 phút một lần** (`ReconcileJob`, cron `RECONCILE_CRON`)

| Tình huống | Job làm gì |
|---|---|
| Giao dịch chờ quá 2 phút, VNPay `querydr` báo đã trả | Đánh dấu thành công, phát `payment.succeeded` để xác nhận vé và gửi email |
| VNPay báo thất bại, hoặc quá hạn mà chưa trả | Đánh dấu thất bại, `booking-service` hủy đơn và nhả ghế |
| Đã trả tiền hơn 10 phút mà vé chưa xác nhận | Gửi lại sự kiện một lần, lần sau vẫn kẹt thì tạo sự cố cho admin |
| Hoàn tiền lỗi | Thử lại tối đa 3 lần, sau đó để admin xử lý |

Tiền về sau khi đơn đã hết giờ giữ ghế: nếu ghế còn trống thì nhận lại ghế và xuất vé, nếu ghế đã có người khác đặt hoặc suất đã chiếu thì tự hoàn tiền và gửi email báo khách. Mỗi lượt job lưu ở bảng `reconcile_runs`/`reconcile_items` và ghi log `RECONCILE_RUN`, `RECONCILE_ITEM` để xem trên Grafana.

**Thử lại và hàng đợi lỗi**: mỗi consumer thử 3 lần (1s, 2s, 4s). Vẫn lỗi thì tin nhắn sang `*.dlq` kèm tên hàng đợi gốc và lỗi. `payment-service` đọc các hàng đợi lỗi và tạo sự cố. Ví dụ: tắt Mailpit (`docker stop movie-mailpit`) rồi đặt vé, email lỗi sau 3 lần sẽ thành sự cố "Gửi email vé thất bại", bật lại Mailpit rồi bấm "Thử lại".

**Trang khách**: `/tickets` (Vé của tôi) chia Sắp chiếu, Chờ thanh toán, Đã xem, Đã hủy và hoàn tiền; mỗi vé có mã QR. Vé đã trả hủy được trước giờ chiếu 30 phút (`CANCEL_CUTOFF_MINUTES`), ghế mở bán lại ngay và tiền được hoàn qua VNPay.

**Trang quản trị "Sự cố cần xử lý"** (`/admin/incidents`, chấm đỏ ở menu khi còn sự cố mở): sự cố tạo tự động từ hàng đợi lỗi, đơn đã trừ tiền mà không có ghế, hoàn tiền lỗi, đơn kẹt quá lâu, sai số tiền. Mỗi sự cố hiện đơn, khách, số tiền, lỗi, link sang log Grafana theo mã đơn. Hành động: thử lại, xác nhận vé thủ công (khi ghế còn trống), hoàn tiền, đóng kèm ghi chú. Mọi hành động lưu ai làm, lúc nào, kết quả. Tab "Job đối soát" xem từng lượt job và các đơn job đã xử lý, có nút chạy ngay.

**Grafana + Loki**: Alloy đọc log mọi container của project và đẩy vào Loki (giữ 72 giờ). Dashboard "CineTicket - Thanh toán và job đối soát" có ô tìm log theo mã đơn hoặc mã giao dịch, số liệu từng lượt job, biểu đồ lỗi thanh toán. Hai cảnh báo gửi email vào Mailpit: hơn 5 lỗi thanh toán trong 10 phút, và có sự cố mới.

| API | Quyền |
|---|---|
| `POST /api/v1/payments/vnpay` tạo link thanh toán | khách |
| `GET /api/v1/payments/booking/{bookingId}` giao dịch mới nhất của đơn | khách |
| `GET /api/v1/payments/vnpay/ipn`, `GET /api/v1/payments/vnpay/return` | công khai, kiểm chữ ký |
| `PUT /api/v1/booking/{id}/cancel` với đơn đã trả: hủy vé và yêu cầu hoàn tiền | khách |
| `GET /api/v1/payments/admin/incidents`, `.../open-count`, `.../{id}`, `POST .../{id}/actions` | ADMIN |
| `GET/POST /api/v1/payments/admin/reconcile-runs`, `GET .../{id}` | ADMIN |

## Kiểm thử

```bash
cd api-gateway && mvn test        # 17 test: JWT, phân quyền admin, chặn /internal, giới hạn truy cập
cd auth-service && mvn test       # 7 test: đăng ký, khóa tạm khi sai mật khẩu, quên mật khẩu
cd catalog-service && mvn test    # 9 test, dùng H2 nên không cần MySQL
cd booking-service && mvn test    # 25 test, dùng H2 và bộ giữ ghế trong bộ nhớ, không cần MySQL/Redis/RabbitMQ
cd payment-service && mvn test    # 20 test: chữ ký SePay và VNPay, đối chiếu chuyển khoản, IPN, job đối soát, hoàn tiền, sự cố
cd notification-service && mvn test  # 4 test: mã QR đọc lại được, email vé, không gửi trùng
cd frontend && npm test && npm run lint && npm run build   # 44 test Vitest
node tests/e2e/api-e2e.mjs        # 25 ca đầu-cuối qua gateway, cần Docker đang chạy
```

Kế hoạch, bảng ca kiểm thử và kết quả: [docs/KIEM-THU.md](docs/KIEM-THU.md).
