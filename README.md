# Hệ thống đặt vé xem phim — Microservice

Đồ án môn học. Backend Spring Boot (Java 17) theo kiến trúc microservice, frontend React + Vite.

## Tiến độ

| Ngày | Nội dung | Trạng thái |
|---|---|---|
| 1 | Hạ tầng Docker + MySQL, `api-gateway`, `auth-service`, frontend đăng nhập/đăng ký | ✅ |
| 2 | `catalog-service` (phim, rạp, phòng, ghế, suất chiếu), trang phim + lịch chiếu | ✅ |
| 3 | `booking-service` + Redis giữ ghế, trang chọn ghế | ✅ |
| 4 | `payment-service`, `notification-service` + RabbitMQ, thanh toán, vé của tôi | ⬜ |
| 5 | Trang quản trị, kiểm thử | ⬜ |
| 6 | Deploy | ⬜ |
| 7 | Báo cáo, slide, video demo | ⬜ |

## Kiến trúc hiện tại (Ngày 3)

```
                                                  ┌─► auth-service    :8083 ──► MySQL (auth_db)
Trình duyệt (React :5173) ──► api-gateway :8080 ──┼─► catalog-service :8081 ──► MySQL (catalog_db)
                              (kiểm JWT, CORS,    └─► booking-service :8082 ──► MySQL (booking_db)
                               giới hạn request)              │                   Redis (giữ ghế)
                                                              └──► catalog-service (suất chiếu, sơ đồ ghế)
```

Lần chạy đầu, `catalog-service` tự tạo dữ liệu mẫu: 9 phim (6 đang chiếu, 3 sắp chiếu), 3 rạp,
mỗi rạp 2 phòng kèm sơ đồ ghế, và lịch chiếu 7 ngày tới. Khi lịch chiếu cũ hết hạn, khởi động lại
service sẽ tạo lịch mới. Tắt bằng `SEED_DATA=false` trong `.env`.

## Chạy

Cần Docker Desktop và Node.js 20+.

```bash
cp .env.example .env            # điền secret
docker compose up -d --build    # backend: MySQL, Redis, auth, catalog, booking, api-gateway
cd frontend && npm install && npm run dev   # mở http://localhost:5173
```

Kiểm tra: http://localhost:8080/actuator/health trả về `UP`.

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

Trạng thái đơn: `PENDING` (giữ ghế 10 phút) → `PAYING` (đang thanh toán, còn ít nhất 5 phút) → `PAID`. Quá hạn thì `EXPIRED` và ghế mở lại. Job chạy mỗi 30 giây chỉ để dọn dữ liệu, không phải cách duy nhất để nhả ghế.

Test tái hiện tình huống nằm trong `BookingServiceApplicationTests`: 12 người tranh một ghế, ghế cuối hai người cách nhau 40 ms, Redis mất khóa mà database vẫn chặn.

## Kiểm thử

```bash
cd catalog-service && mvn test    # 7 test, dùng H2 nên không cần MySQL
cd booking-service && mvn test    # 18 test, dùng H2 và bộ giữ ghế trong bộ nhớ, không cần MySQL/Redis
cd frontend && npm run lint && npm run build
```
