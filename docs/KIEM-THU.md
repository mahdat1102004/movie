# Kế hoạch và kết quả kiểm thử - CineTicket

Hệ thống đặt vé xem phim theo kiến trúc microservice (api-gateway, auth, catalog, booking, payment, notification) và frontend React.

## 1. Mục tiêu

- Xác nhận các luồng nghiệp vụ chính chạy đúng: đăng ký, đăng nhập, xem phim và lịch chiếu, giữ ghế, thanh toán chuyển khoản SePay, gửi email vé, hủy vé.
- Xác nhận không bán trùng ghế khi nhiều khách giữ cùng một ghế cùng lúc.
- Xác nhận các lớp bảo mật: xác thực JWT, phân quyền quản trị, chặn đường dẫn nội bộ, giới hạn truy cập, header bảo mật.
- Có số liệu kiểm thử để đưa vào báo cáo môn học.

## 2. Phạm vi

| Trong phạm vi | Ngoài phạm vi |
|---|---|
| Logic nghiệp vụ của 6 service | Kiểm thử hiệu năng tải lớn (load test) |
| API qua gateway trên Docker | Thanh toán tiền thật (chỉ dùng SePay sandbox) |
| Hàm kiểm tra dữ liệu và định dạng ở frontend | Kiểm thử giao diện tự động trên trình duyệt |
| Các ca bảo mật cơ bản (401, 403, 404, 429) | Kiểm thử xâm nhập chuyên sâu |

## 3. Chiến lược kiểm thử

| Mức | Công cụ | Đối tượng | Cách cô lập phụ thuộc |
|---|---|---|---|
| Unit test | JUnit 5, Mockito, AssertJ | Bộ lọc gateway, ký và kiểm chữ ký SePay, đọc giao dịch chuyển khoản | Mock Redis, mock máy chủ HTTP (MockRestServiceServer) |
| Integration test | Spring Boot Test, H2, MockMvc | Service, repository, controller của từng service | H2 thay MySQL, đồng hồ giả lập, khóa ghế trong bộ nhớ, bắt sự kiện RabbitMQ |
| Unit test frontend | Vitest | Kiểm tra form đăng ký, mật khẩu mạnh, định dạng ngày giờ tiền, link trailer | Giả lập thời gian hệ thống |
| Kiểm thử hệ thống (E2E API) | Node.js script `tests/e2e/api-e2e.mjs` | Toàn bộ hệ thống chạy trên Docker qua api-gateway | Dùng Docker thật: MySQL, Redis, RabbitMQ, Mailpit, SePay sandbox |
| Kiểm thử đồng thời | JUnit (nhiều luồng) và E2E (2 request song song) | Giữ ghế | Redis thật ở E2E, khóa trong bộ nhớ ở integration |

## 4. Môi trường

- Máy: Windows 11, JDK 17, Maven 3.9, Node 22, Docker Desktop.
- Docker Compose: mysql-db, redis, rabbitmq, mailpit, auth, catalog, booking, payment, notification, api-gateway (cổng 8080).
- Thanh toán: SePay sandbox, tài khoản ngân hàng thử, sepay CLI để giả lập khách chuyển khoản và chuyển tiếp webhook về máy.
- Email: Mailpit (http://localhost:8025) nhận thư thay cho máy chủ mail thật.

## 5. Tiêu chí

- Đạt: 100% ca kiểm thử mức cao (luồng đặt vé, thanh toán, chống bán trùng ghế, phân quyền) đạt; không còn lỗi mức nghiêm trọng.
- Tạm dừng: Docker không lên đủ service, hoặc SePay sandbox không phản hồi.
- Tiếp tục: sau khi sửa lỗi, chạy lại toàn bộ bộ test (kiểm thử hồi quy).

## 6. Rủi ro và cách xử lý

| Rủi ro | Cách xử lý |
|---|---|
| Máy thiếu RAM khi chạy test Spring | Giới hạn heap (`-Xmx380m`), chạy từng service; không dùng Testcontainers |
| SePay sandbox chậm hoặc mất webhook | Job đối soát 5 phút; script E2E gọi chạy đối soát ngay nếu sau 15 giây chưa nhận tiền |
| Giới hạn truy cập làm hỏng lần chạy sau | Script xóa khóa `rl:*` trong Redis trước và sau khi chạy |
| Dữ liệu thử lẫn với dữ liệu thật | Tài khoản thử có tiền tố `e2e`, email `@example.test`; vé thử được hủy ngay trong script |

## 7. Ca kiểm thử hệ thống (E2E qua API)

Chạy ngày 14/12/2026 trên Docker. Kết quả: **25/25 đạt**.

| Mã | Chức năng | Mô tả | Kết quả mong đợi | Kết quả thực tế | Trạng thái |
|---|---|---|---|---|---|
| E2E-01 | Danh mục | Xem danh sách phim không cần đăng nhập | 200, có phim | 200, 5 phim | Đạt |
| E2E-02 | Đăng ký | Gửi form sai (SĐT, email, mật khẩu yếu, chưa đồng ý điều khoản) | 400 | 400 | Đạt |
| E2E-03 | Đăng ký | Đăng ký tài khoản hợp lệ | 201 | 201 | Đạt |
| E2E-04 | Đăng ký | Đăng ký trùng email | 409 | 409 | Đạt |
| E2E-05 | Đăng nhập | Sai mật khẩu | 401 | 401 | Đạt |
| E2E-06 | Đăng nhập | Đăng nhập bằng tên đăng nhập và bằng email | 200, có token | 200/200 | Đạt |
| E2E-07 | Tài khoản | Lấy thông tin tài khoản bằng token | 200, đúng tài khoản | 200 | Đạt |
| E2E-08 | Bảo mật | Gọi API cần đăng nhập mà không có token | 401 | 401 | Đạt |
| E2E-09 | Bảo mật | Dùng token giả mạo | 401 | 401 | Đạt |
| E2E-10 | Phân quyền | Khách gọi API quản trị và API sửa phim | 403 | 403/403 | Đạt |
| E2E-11 | Bảo mật | Gọi đường dẫn `/internal` qua gateway | 404 | 404 | Đạt |
| E2E-12 | Đặt vé | Xem sơ đồ ghế của suất chiếu (công khai) | Có suất còn ghế | Có | Đạt |
| E2E-13 | Chống bán trùng | 2 khách giữ cùng 1 ghế cùng lúc | 1 được (201), 1 bị từ chối (409) | 201/409 | Đạt |
| E2E-14 | Đặt vé | Ghế vừa giữ hiện là đang giữ trên sơ đồ | HELD | HELD | Đạt |
| E2E-15 | Phân quyền | Khách xem đơn của người khác | 403 | 403 | Đạt |
| E2E-16 | Đặt vé | Hủy đơn đang giữ thì ghế trống lại | 200, AVAILABLE | 200, AVAILABLE | Đạt |
| E2E-17 | Thanh toán | Tạo thanh toán chuyển khoản QR SePay | Có mã CT, đúng số tiền, có ảnh QR | CT + 8 ký tự, 75.000đ | Đạt |
| E2E-18 | Thanh toán | Giả lập khách chuyển khoản bằng `sepay sandbox simulate` | Giao dịch được tạo | Có mã giao dịch | Đạt |
| E2E-19 | Thanh toán | Nhận tiền thì vé chuyển PAID và có mã vé | PAID trong 6 phút | PAID sau khoảng 3 giây (qua webhook) | Đạt |
| E2E-20 | Thông báo | Email vé kèm mã QR gửi tới khách | Có thư trong Mailpit | Có thư "Vé xem phim ..." | Đạt |
| E2E-21 | Vé của tôi | Vé xuất hiện trong danh sách vé của khách | Có đơn PAID | Có | Đạt |
| E2E-22 | Chống bán trùng | Khách khác giữ ghế đã bán | 409 | 409 | Đạt |
| E2E-23 | Hủy vé | Hủy vé đã thanh toán trước giờ chiếu | 200, ghế trống, chờ hoàn tiền | 200, AVAILABLE, PENDING | Đạt |
| E2E-24 | Giới hạn truy cập | Đăng nhập dồn dập từ 1 IP (quá 10 lần/phút) | 429 kèm Retry-After | 429, Retry-After 54 | Đạt |
| E2E-25 | Bảo mật | Header bảo mật trên phản hồi | Có X-Frame-Options, X-Content-Type-Options, CSP, Referrer-Policy | Đủ | Đạt |

## 8. Ca kiểm thử mức service (unit và integration)

### 8.1 api-gateway (17 ca, mới bổ sung ngày 5)

| Mã | Mô tả | Mong đợi |
|---|---|---|
| GW-01 | Không có token | 401, không chuyển tiếp |
| GW-02 | Header Authorization sai dạng | 401 |
| GW-03 | Token ký bằng khóa khác (giả mạo quyền ADMIN) | 401 |
| GW-04 | Token hết hạn | 401 |
| GW-05 | Khách vào 3 nhóm API quản trị (catalog, booking, payment) | 403 |
| GW-06 | Khách xóa phim | 403 |
| GW-07 | Admin vào API quản trị | Được chuyển tiếp, role ADMIN |
| GW-08 | Khách tự gửi X-User-Role, X-User-Id, X-Gateway-Secret giả | Bị ghi đè bằng giá trị lấy từ token |
| GW-09 | Request OPTIONS (CORS preflight) | Không cần token |
| GW-10 | Đường dẫn chứa /internal, %2F, .. | 404 |
| GW-11 | Đường dẫn bình thường | Đi tiếp |
| GW-12 | Bảng quy tắc giới hạn theo đường dẫn | Đúng ngưỡng, GET không bị giới hạn |
| GW-13 | Đăng nhập lần thứ 11 trong 1 phút | 429, Retry-After, thông báo tiếng Việt |
| GW-14 | Giữ ghế đếm theo tài khoản | Lần thứ 11 bị chặn |
| GW-15 | Không tin X-Forwarded-For khi chưa bật | Đếm theo IP thật |
| GW-16 | Redis lỗi | Vẫn cho request đi tiếp |
| GW-17 | Tắt giới hạn | Không đếm |

### 8.2 auth-service (7 ca)

| Mã | Mô tả |
|---|---|
| AU-01 | Đăng ký hợp lệ lưu đủ thông tin, mật khẩu mã hóa BCrypt |
| AU-02 | Đăng ký sai dữ liệu báo lỗi từng trường |
| AU-03 | Trùng số điện thoại hoặc email bị 409 |
| AU-04 | Đăng nhập sai 5 lần thì khóa tạm, trả 429 |
| AU-05 | Đăng nhập bằng email |
| AU-06 | Quên mật khẩu: link dùng một lần, token lưu dạng hash |
| AU-07 | Yêu cầu quên mật khẩu quá 3 lần không tạo thêm token |

### 8.3 catalog-service (9 ca)

| Mã | Mô tả |
|---|---|
| CA-01 | Tạo phòng sinh đủ ghế, hàng cuối là VIP |
| CA-02 | Nhân bản rạp chép phòng, ghế, lịch chiếu, không chép đơn |
| CA-03 | Tạo suất chiếu tính giờ kết thúc, chặn trùng lịch trong phòng |
| CA-04 | Lịch chiếu hôm nay ẩn suất đã qua |
| CA-05 | Tìm phim theo trạng thái và từ khóa |
| CA-06 | Không xóa được phim đã có suất chiếu |
| CA-07 | API GET công khai, API ghi phải qua gateway và là admin |
| CA-08 | API quản trị chỉ admin qua gateway mới xem được |
| CA-09 | Dữ liệu mẫu không có suất trùng phòng |

### 8.4 booking-service (25 ca)

| Mã | Mô tả |
|---|---|
| BK-01 | Giữ ghế tạo đơn chờ, cộng phụ thu VIP |
| BK-02 | Loại vé (người lớn, HSSV, cao tuổi) áp giảm giá và kiểm số lượng |
| BK-03 | Hai khách không giữ được cùng một ghế |
| BK-04 | Nhiều khách tranh một ghế cùng lúc, chỉ một người thắng |
| BK-05 | Mất khóa Redis thì DB vẫn chặn bán trùng |
| BK-06 | Ghế cuối cùng, 2 khách cách nhau 40ms, chỉ một người trả tiền và có vé |
| BK-07 | Giữ nhiều ghế: được hết hoặc không được ghế nào |
| BK-08 | Thanh toán: ghế hiện "đang thanh toán", xác nhận lặp lại không bị trùng |
| BK-09 | Đơn chưa trả hết hạn thì ghế trống lại |
| BK-10 | Khóa đã hết hạn không chặn khách sau dù job dọn chưa chạy |
| BK-11 | Xác nhận thất bại khi mất khóa ghế |
| BK-12 | Từ chối yêu cầu giữ ghế sai |
| BK-13 | Hủy đơn nhả ghế |
| BK-14 | Chỉ chủ đơn được xem và hủy |
| BK-15 | Giữ lại lần nữa thay đơn chờ cũ |
| BK-16 | Job hết hạn dọn đơn quá giờ |
| BK-17 | Sơ đồ ghế công khai, giữ ghế phải qua gateway |
| BK-18 | Thống kê và lịch sử quản trị chỉ cho admin |
| BK-19 | Thanh toán thành công xác nhận vé và phát sự kiện |
| BK-20 | Tiền về sau khi hết giờ, ghế còn trống thì nhận lại ghế |
| BK-21 | Tiền về sau khi ghế đã bị người khác đặt thì yêu cầu hoàn tiền |
| BK-22 | Thanh toán thất bại hủy đơn, nhả ghế, bỏ qua giao dịch cũ |
| BK-23 | Khách hủy vé đã trả trước giờ chiếu thì nhả ghế và yêu cầu hoàn tiền |
| BK-24 | Không hủy được vé sát giờ chiếu |
| BK-25 | API nội bộ cần khóa nội bộ |

### 8.5 payment-service (20 ca)

| Mã | Mô tả |
|---|---|
| PM-01 | Ký và kiểm chữ ký VNPay |
| PM-02 | Tạo giao dịch có link ký, dùng lại khi còn hạn |
| PM-03 | IPN thành công chỉ xử lý một lần, chặn chữ ký sai và sai số tiền |
| PM-04 | Khách hủy trên cổng thì báo thất bại |
| PM-05 | Cổng giả lập trả thành công, gửi IPN, về trang kết quả |
| PM-06 | Job đối soát: mất IPN vẫn xác nhận vé, hủy đơn quá hạn |
| PM-07 | Đã trừ tiền mà không giữ được ghế thì hoàn tiền và ghi sự cố |
| PM-08 | Đơn kẹt gửi lại một lần rồi mở sự cố, tự đóng khi vé được xác nhận |
| PM-09 | Sự cố từ hàng đợi lỗi, admin gửi lại, đóng phải có ghi chú |
| PM-10 | API quản trị cần gateway và quyền admin, IPN công khai |
| PM-11 | Chữ ký SePay nối các trường theo thứ tự, bỏ trường không ký |
| PM-12 | Form thanh toán SePay đủ trường và ký đúng |
| PM-13 | Đọc trạng thái đơn SePay với nhiều dạng phản hồi |
| PM-14 | Webhook SePay: kiểm HMAC, chặn yêu cầu quá hạn |
| PM-15 | Chuyển khoản đúng mã và đủ tiền thì xác nhận (mới) |
| PM-16 | Chuyển thiếu tiền thì không xác nhận (mới) |
| PM-17 | Chưa có khoản chuyển hoặc chỉ có tiền ra thì chờ tiếp (mới) |
| PM-18 | SePay lỗi 500 thì báo để job thử lại (mới) |
| PM-19 | Chưa cấu hình token thì không gọi SePay (mới) |
| PM-20 | Hoàn tiền chuyển khoản phải làm tay (mới) |

### 8.6 notification-service (4 ca)

| Mã | Mô tả |
|---|---|
| NT-01 | Mã QR đọc lại đúng nội dung |
| NT-02 | Gửi email vé có QR, không gửi lại lần hai |
| NT-03 | Máy chủ mail lỗi thì ném lỗi để RabbitMQ thử lại |
| NT-04 | Gửi email hoàn tiền |

### 8.7 Frontend (44 ca, Vitest)

| Nhóm | Số ca | Nội dung |
|---|---|---|
| Mật khẩu mạnh | 8 | Thiếu độ dài, chữ hoa, chữ thường, số, ký tự đặc biệt, có khoảng trắng; mật khẩu đạt |
| Form đăng ký | 20 | Bỏ trống, SĐT Việt Nam đúng/sai, tên đăng nhập sai luật, họ tên có ký tự lạ, email sai, dưới 13 tuổi, ngày sinh tương lai, mật khẩu chứa tên đăng nhập, nhập lại không khớp, chưa đồng ý điều khoản |
| Lỗi từ server | 2 | Tách lỗi theo trường, không có phản hồi |
| Định dạng | 4 | Cộng ngày qua tháng/năm, ngày giờ, thời lượng phim, tiền Việt |
| Trailer YouTube | 10 | Lấy mã video từ nhiều dạng link, chặn link lạ và tên miền giả |

## 9. Tổng hợp kết quả (14/12/2026)

| Bộ test | Số ca | Đạt | Lỗi |
|---|---|---|---|
| api-gateway | 17 | 17 | 0 |
| auth-service | 7 | 7 | 0 |
| catalog-service | 9 | 9 | 0 |
| booking-service | 25 | 25 | 0 |
| payment-service | 20 | 20 | 0 |
| notification-service | 4 | 4 | 0 |
| Frontend (Vitest) | 44 | 44 | 0 |
| Hệ thống E2E qua API | 25 | 25 | 0 |
| **Tổng** | **151** | **151** | **0** |

Không phát hiện lỗi ở mã nguồn ứng dụng trong đợt này. Các lỗi gặp khi chạy lần đầu đều nằm ở script kiểm thử (mong đợi 200 trong khi API tạo thanh toán trả 201 đúng chuẩn REST; gọi sepay CLI trên Windows cần qua shell; lọc nhầm thư xác minh email thay vì thư vé) và đã sửa.

## 10. Cách chạy lại

Test từng service (máy ít RAM thì giữ các cờ giới hạn bộ nhớ):

```bash
cd booking-service
MAVEN_OPTS="-Xmx256m" ./mvnw test "-DargLine=-Xmx400m -XX:TieredStopAtLevel=1"
```

Frontend:

```bash
cd frontend
npm test
```

E2E (cần `docker compose up -d`, sepay CLI đã đăng nhập sandbox):

```bash
sepay webhook listen --forward http://localhost:8080/api/v1/payments/sepay/webhook
SEPAY_BANK_ACCOUNT_ID=<id tài khoản ngân hàng thử> E2E_ADMIN_USER=<admin> E2E_ADMIN_PASS=<mật khẩu> node tests/e2e/api-e2e.mjs
```

Script in từng ca ra màn hình và ghi `tests/e2e/results/last-run.json`. Mỗi lần chạy tạo 2 tài khoản `e2e...@example.test` và một yêu cầu hoàn tiền thủ công cho admin (do chuyển khoản ngân hàng không hoàn tự động được).
