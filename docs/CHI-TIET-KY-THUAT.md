# Chi tiết kỹ thuật - CineTicket

Tài liệu bổ sung cho README: danh sách API, cách chống đặt trùng ghế, luồng thanh toán, job đối soát, sự cố và log.

## API qua gateway

### Tài khoản (auth-service)

| Method | Đường dẫn | Mô tả |
|---|---|---|
| POST | `/api/v1/auth/register` | Đăng ký `{userName, email, password}` |
| POST | `/api/v1/auth/login` | Đăng nhập, trả `accessToken`, `refreshToken` |
| POST | `/api/v1/auth/refresh` | Lấy access token mới |
| GET | `/api/v1/auth/me` | Thông tin tài khoản (cần token) |
| POST | `/api/v1/auth/logout` | Thu hồi refresh token |
| POST | `/api/v1/auth/change-password` | Đổi mật khẩu |

### Danh mục phim, rạp, suất chiếu (catalog-service)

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

### Đặt vé (booking-service)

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

## Chống hai người đặt trùng một ghế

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

## Thanh toán, email vé, sự cố

**Chuyển khoản QR qua SePay (cách đang dùng)**

1. Khách bấm "Thanh toán". Frontend gọi `POST /api/v1/payments/checkout {bookingId}`.
2. `payment-service` sinh mã thanh toán `CT` + 8 ký tự, chuyển đơn sang `PAYING` qua API nội bộ của `booking-service`, rồi trả số tài khoản, số tiền, nội dung chuyển khoản và ảnh QR từ `qr.sepay.vn`.
3. Khách quét QR bằng app ngân hàng. SePay gọi webhook `POST /api/v1/payments/sepay/webhook`. Nếu có `SEPAY_WEBHOOK_SECRET` thì kiểm chữ ký HMAC SHA256 (`X-SePay-Signature`, lệch giờ tối đa 300 giây); không có thì webhook chỉ là tín hiệu, service tự tra `/v2/transactions` bằng `SEPAY_API_TOKEN` để xem đúng mã và đủ tiền chưa.
4. Đủ tiền thì phát `payment.succeeded`, vé được xác nhận và email vé kèm QR được gửi. Không nhận được webhook thì job đối soát 5 phút tra lại giao dịch.
5. Hoàn tiền chuyển khoản không tự động được: hệ thống tạo sự cố để admin chuyển trả rồi đóng kèm ghi chú.

Chạy thử trên máy: `sepay webhook listen --forward http://localhost:8080/api/v1/payments/sepay/webhook` để nhận webhook, rồi `sepay sandbox simulate payment_in --bank-account <id> --amount <số tiền> --code <mã CT>` để giả lập khách chuyển khoản.

**Cổng VNPay (phương án dự phòng)**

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
