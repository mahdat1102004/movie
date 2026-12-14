# CineTicket - Hệ thống đặt vé xem phim theo kiến trúc Microservice

Đồ án môn học: hệ thống đặt vé xem phim trực tuyến gồm **6 service Spring Boot độc lập** đứng sau một API gateway, frontend React, thanh toán chuyển khoản QR qua SePay, giữ ghế an toàn khi nhiều người đặt cùng lúc, email vé kèm mã QR và trang quản trị.

> **Trạng thái:** Đã xong luồng đặt vé, thanh toán, quản trị và kiểm thử (151/151 ca đạt). Đang chuẩn bị deploy. Xem [Hạng mục](#hạng-mục).

---

## Kiến trúc

```mermaid
---
config:
  layout: dagre
  flowchart:
    curve: basis
---
flowchart LR
    Client([Trình duyệt · React + Vite :5173<br/>web khách và trang quản trị])
    SEPAY{{SePay<br/>chuyển khoản QR}}

    GW[api-gateway :8080<br/>JWT · phân quyền · CORS · giới hạn truy cập · chặn /internal]

      AUTH[auth-service<br/>:8083]
      CAT[catalog-service<br/>:8081]
      BOOK[booking-service<br/>:8082]
      PAY[payment-service<br/>:8084]
      NOTIF[notification-service<br/>:8085]

      MYSQL[(MySQL 8<br/>mỗi service một database)]
      REDIS[(Redis<br/>giữ ghế · giới hạn truy cập)]
      MQ[(RabbitMQ<br/>sự kiện · hàng đợi lỗi)]
      MAIL[(Mailpit<br/>hộp thư thử)]

    Client -->|HTTP /api/v1/**| GW
    SEPAY -->|webhook| GW
    GW --> AUTH & CAT & BOOK & PAY

    BOOK -->|REST| CAT
    PAY -->|REST nội bộ| BOOK
    NOTIF -->|REST nội bộ| AUTH
    PAY -.->|tra giao dịch| SEPAY

    BOOK & PAY & NOTIF <-.->|sự kiện| MQ
    GW & BOOK & NOTIF --> REDIS
    AUTH & CAT & BOOK & PAY --> MYSQL
    AUTH & NOTIF --> MAIL

    classDef svc fill:#e8f1ff,stroke:#3b6fd8,color:#111
    classDef infra fill:#fff6e0,stroke:#c98a00,color:#111
    classDef ext fill:#eafbea,stroke:#2e9b4a,color:#111
    class AUTH,CAT,BOOK,PAY,NOTIF svc
    class MYSQL,REDIS,MQ,MAIL infra
    class SEPAY,Client ext
```

Gateway là cửa vào duy nhất: kiểm JWT, gắn `X-User-Id`, `X-User-Role` đáng tin cậy (xóa các header khách tự gửi), chặn mọi đường dẫn `/internal`. Các service gọi nhau qua API nội bộ có khóa bí mật riêng; việc xảy ra sau (chốt vé, gửi email, hoàn tiền) đi qua RabbitMQ, lỗi sau 3 lần thử thành sự cố cho admin. Log của mọi container được Alloy đẩy sang Loki, xem và cảnh báo trên Grafana.

Vai trò từng hạng mục, sơ đồ sự kiện, luồng đặt vé và thanh toán, dữ liệu, triển khai: [docs/KIEN-TRUC.md](docs/KIEN-TRUC.md). Ảnh sơ đồ cho báo cáo: [docs/diagrams](docs/diagrams).

---

## Công nghệ

| Mảng | Lựa chọn |
|---|---|
| Ngôn ngữ / framework | Java 17, Spring Boot 3.5, Spring Cloud Gateway |
| Frontend | React 19, Vite 6, React Router, Recharts, lucide-react |
| Dữ liệu | MySQL 8 (auth_db, catalog_db, booking_db, payment_db), Spring Data JPA |
| Cache / khóa | Redis (khóa giữ ghế có TTL, đếm giới hạn truy cập) |
| Messaging | RabbitMQ (topic exchange, thử lại 3 lần, hàng đợi lỗi DLQ) |
| Xác thực | JWT access + refresh token, BCrypt, khóa tạm khi đăng nhập sai 5 lần |
| Thanh toán | SePay chuyển khoản QR (webhook HMAC, tra giao dịch, job đối soát 5 phút); VNPay và cổng giả lập làm dự phòng |
| Email | Spring Mail + Mailpit, vé có mã QR (ZXing) |
| Giám sát | Spring Boot Actuator, Grafana + Loki + Alloy (log theo mã đơn, cảnh báo) |
| Tài liệu API | springdoc-openapi (Swagger UI trong từng service) |
| Kiểm thử | JUnit 5, Mockito, H2, Vitest, script E2E Node.js |
| Đóng gói | Dockerfile nhiều tầng cho từng service, Docker Compose cả hệ thống |

---

## Điểm kỹ thuật chính

- **Không bán trùng ghế**: giữ nhiều ghế trong một lệnh Redis nguyên tử (được hết hoặc không được ghế nào), có TTL; database có ràng buộc duy nhất cho mỗi ghế của suất; khóa lạc quan trên đơn; ghế quá hạn được coi là trống ngay lúc kiểm tra.
- **Thanh toán chuyển khoản thật (sandbox)**: mỗi đơn có mã `CT` + 8 ký tự; webhook SePay kiểm chữ ký HMAC hoặc tự tra lại giao dịch; xử lý mỗi giao dịch đúng một lần; kiểm đủ số tiền.
- **Đối soát và tự phục hồi**: job 5 phút tra lại các giao dịch treo; tiền về muộn thì nhận lại ghế nếu còn, không thì tạo yêu cầu hoàn tiền; tin nhắn lỗi sau 3 lần thử thành sự cố để admin xử lý.
- **Vé điện tử**: email vé kèm mã QR, trang "Vé của tôi", hủy vé trước giờ chiếu 30 phút thì nhả ghế và hoàn tiền.
- **Bảo mật nhiều lớp**: JWT kiểm ở gateway và quyền kiểm lại ở service; giới hạn truy cập theo IP và theo tài khoản (trả 429 kèm `Retry-After`); header CSP, X-Frame-Options, HSTS; lỗi không lộ stack trace; quên mật khẩu bằng token một lần lưu dạng hash.
- **Quản trị**: quản lý phim (upload poster), rạp (nhân bản rạp), phòng, suất chiếu; thống kê doanh thu, phân tích kinh doanh; trang sự cố và lịch sử job đối soát.

---

## Chạy toàn bộ hệ thống

**Cần có:** Docker Desktop, Node.js 20+, RAM trống khoảng 4 GB.

```bash
cp .env.example .env            # điền secret (JWT, khóa nội bộ, SePay sandbox, ...)
docker compose up -d --build    # 6 service + MySQL, Redis, RabbitMQ, Mailpit, Loki, Grafana
cd frontend && npm install && npm run dev
```

Lần build đầu tải thư viện Maven cho từng service nên mất vài phút. Khi các container đã `healthy`:

| Thành phần | Địa chỉ |
|---|---|
| Web khách | http://localhost:5173 |
| Trang quản trị | http://localhost:5173/admin |
| API gateway | http://localhost:8080 |
| Kiểm tra gateway | http://localhost:8080/actuator/health |
| Mailpit (email vé, quên mật khẩu, cảnh báo) | http://localhost:8025 |
| RabbitMQ | http://localhost:15673 (`cineticket` / `cineticket`) |
| Grafana | http://localhost:3001 (quản trị `admin` / `admin`) |

Tài khoản demo:

| Vai trò | Tên đăng nhập | Mật khẩu |
|---|---|---|
| Quản trị | `admin` | `Admin@123` |
| Khách | `khach0001` đến `khach6000` | `Khach@123` |

Dữ liệu mẫu nằm ở `docker/mysql/seed-*.sql` và chỉ được nạp khi volume MySQL còn trống. Nạp lại từ đầu: `docker compose down -v && docker compose up -d --build`. File `seed-z-demo-data.sql` sinh khoảng 6000 khách và các đơn đã thanh toán từ tháng 9/2026 cho trang phân tích, lần nạp đầu mất vài phút.

Dừng: `docker compose down` (thêm `-v` để xóa dữ liệu MySQL). Máy ít RAM có thể tắt phần log: `docker compose stop grafana loki alloy`.

### Thanh toán SePay khi chạy trên máy

Điền `SEPAY_BANK_ACCOUNT`, `SEPAY_BANK_NAME`, `SEPAY_API_TOKEN` (sandbox) vào `.env`. SePay không gọi được webhook về `localhost`, nên dùng sepay CLI để chuyển tiếp và giả lập khách chuyển khoản:

```bash
sepay webhook listen --forward http://localhost:8080/api/v1/payments/sepay/webhook
sepay sandbox simulate payment_in --bank-account <id tài khoản thử> --amount <số tiền> --code <mã CT>
```

Chưa có khóa SePay thì hệ thống dùng cổng giả lập ở `/payment/vnpay-mock` để thử đủ các tình huống.

### Chạy riêng một service ngoài Docker

Cần JDK 17. Bật hạ tầng trước (`docker compose up -d mysql redis rabbitmq mailpit`), đặt biến môi trường của service đó rồi chạy `./mvnw spring-boot:run` trong thư mục service. Cổng: gateway 8080, catalog 8081, booking 8082, auth 8083, payment 8084, notification 8085. MySQL trên máy ở cổng 3307, Redis 6381.

---

## Kiểm thử

```bash
cd api-gateway && ./mvnw test           # 17 test: JWT, phân quyền admin, chặn /internal, giới hạn truy cập
cd auth-service && ./mvnw test          # 7 test: đăng ký, khóa tạm khi sai mật khẩu, quên mật khẩu
cd catalog-service && ./mvnw test       # 9 test: phòng, ghế, suất chiếu, chặn trùng lịch
cd booking-service && ./mvnw test       # 25 test: giữ ghế, tranh ghế đồng thời, thanh toán, hủy, hoàn tiền
cd payment-service && ./mvnw test       # 20 test: chữ ký SePay/VNPay, đối chiếu chuyển khoản, đối soát, sự cố
cd notification-service && ./mvnw test  # 4 test: mã QR, email vé, không gửi trùng
cd frontend && npm test                 # 44 test Vitest: kiểm tra form, định dạng, link trailer
node tests/e2e/api-e2e.mjs              # 25 ca đầu-cuối qua gateway, cần Docker đang chạy
```

Test service dùng H2, đồng hồ giả lập và khóa ghế trong bộ nhớ nên không cần MySQL, Redis hay RabbitMQ. Script E2E chạy trên hệ thống thật: đăng ký, đăng nhập, 2 người tranh 1 ghế, thanh toán SePay sandbox, kiểm email trong Mailpit, các ca 401/403/404/429.

Kế hoạch, bảng ca kiểm thử và kết quả: [docs/KIEM-THU.md](docs/KIEM-THU.md).

---

## Cấu trúc thư mục

```
api-gateway/           Spring Cloud Gateway: định tuyến, kiểm JWT, phân quyền, giới hạn truy cập, CORS, header bảo mật
auth-service/          đăng ký, đăng nhập, refresh, đăng xuất, quên/đặt lại mật khẩu, khóa tạm tài khoản
catalog-service/       phim, rạp, phòng và sơ đồ ghế, suất chiếu, upload poster, thống kê công suất
booking-service/       giữ ghế, loại vé, đơn đặt vé, hủy vé, hoàn tiền, thống kê và phân tích doanh thu
payment-service/       SePay chuyển khoản QR, VNPay, cổng giả lập, job đối soát, sự cố cần xử lý
notification-service/  email vé kèm QR, email hoàn tiền (nhận sự kiện từ RabbitMQ)
frontend/              React: web khách và trang quản trị /admin
docker/mysql/          dữ liệu mẫu seed-*.sql cho từng database
docker/observability/  cấu hình Loki, Alloy, Grafana (dashboard, cảnh báo)
tests/e2e/             script kiểm thử đầu-cuối qua API
docs/                  KIEN-TRUC.md, CHI-TIET-KY-THUAT.md (API, luồng thanh toán, chống trùng ghế), KIEM-THU.md, diagrams/ (sơ đồ .mmd và .png)
docker-compose.yml     toàn bộ hệ thống: 6 service và hạ tầng
```

Danh sách API, luồng thanh toán và cách chống đặt trùng ghế: [docs/CHI-TIET-KY-THUAT.md](docs/CHI-TIET-KY-THUAT.md).

---

## Hạng mục

**Đã xong**
- [x] Hạ tầng: Docker Compose cả hệ thống, MySQL mỗi service một database, Redis, RabbitMQ, Mailpit
- [x] api-gateway: định tuyến, JWT, phân quyền, chặn `/internal`, giới hạn truy cập, CORS, header bảo mật
- [x] auth-service: đăng ký, đăng nhập, refresh, quên mật khẩu, khóa tạm tài khoản
- [x] catalog-service: phim, rạp, phòng và sơ đồ ghế, suất chiếu, upload poster
- [x] booking-service: giữ ghế bằng Redis, loại vé, đơn đặt vé, hủy vé, hoàn tiền, thống kê
- [x] payment-service: SePay chuyển khoản QR, job đối soát 5 phút, sự cố cần xử lý
- [x] notification-service: email vé kèm QR, email hoàn tiền
- [x] Frontend: web khách và trang quản trị (thống kê, phân tích kinh doanh)
- [x] Giám sát: Grafana + Loki + Alloy, cảnh báo qua email
- [x] Kiểm thử: 151 ca (service, frontend, đầu-cuối)

**Còn lại**
- [ ] Deploy lên máy chủ công khai (reverse proxy, HTTPS, email thật)
- [ ] Báo cáo phân tích thiết kế, slide, video demo
