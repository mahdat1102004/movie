# Kiến trúc hệ thống CineTicket

Tài liệu mô tả kiến trúc theo từng hạng mục: sơ đồ tổng thể, vai trò của từng thành phần, giao tiếp đồng bộ và bất đồng bộ, dữ liệu và triển khai. Ảnh PNG của các sơ đồ nằm ở [docs/diagrams](diagrams) để đưa vào báo cáo; mã nguồn sơ đồ là các file `.mmd` cùng tên.

---

## 1. Sơ đồ tổng thể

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

Hệ thống gồm một frontend React, một API gateway và 5 service nghiệp vụ Spring Boot. Mọi yêu cầu từ trình duyệt và webhook của SePay đều đi qua gateway. Mỗi service sở hữu database riêng và không đọc database của service khác; khi cần dữ liệu của nhau thì gọi REST nội bộ hoặc trao đổi sự kiện qua RabbitMQ.

| Kiểu giao tiếp | Dùng khi | Ví dụ |
|---|---|---|
| REST qua gateway | Người dùng thao tác trực tiếp | Đăng nhập, xem phim, giữ ghế, tạo giao dịch |
| REST nội bộ (`/internal`, khóa `X-Internal-Secret`) | Cần câu trả lời ngay | payment hỏi booking số tiền của đơn; notification hỏi auth email người dùng |
| Sự kiện RabbitMQ | Việc xảy ra sau, có thể chậm hoặc lỗi | Thanh toán xong thì chốt vé; vé đã chốt thì gửi email |

---

## 2. Các hạng mục

### 2.1 Frontend (React + Vite, cổng 5173)

- Web khách: trang chủ, danh sách và chi tiết phim (trailer), rạp và lịch chiếu, đặt vé nhanh theo Rạp → Phim → Ngày → Suất, sơ đồ ghế (ghế thường, VIP, ghế đôi), chọn loại vé, trang thanh toán QR, Vé của tôi, hồ sơ, đăng ký, quên mật khẩu.
- Trang quản trị `/admin`: phim (upload poster), rạp, phòng và sơ đồ ghế, suất chiếu, đơn đặt vé, thống kê doanh thu, phân tích kinh doanh, sự cố cần xử lý, lịch sử đối soát.
- Chỉ gọi đến gateway (`/api/v1/**`), giữ access token và tự làm mới bằng refresh token.

### 2.2 api-gateway (Spring Cloud Gateway, cổng 8080)

- Cửa vào duy nhất, định tuyến theo đường dẫn tới 4 service có API công khai (auth, catalog, booking, payment).
- Kiểm JWT, gắn `X-User-Id`, `X-User-Role` đáng tin cậy sau khi xóa các header cùng tên do khách gửi; route `/admin` chỉ cho `ADMIN`.
- Chặn mọi đường dẫn `/internal` từ bên ngoài.
- Giới hạn truy cập theo IP và theo tài khoản bằng bộ đếm trong Redis, trả 429 kèm `Retry-After`.
- CORS theo danh sách origin, header bảo mật (CSP, X-Frame-Options, nosniff, Referrer-Policy, HSTS).

### 2.3 auth-service (cổng 8083, auth_db)

- Đăng ký, đăng nhập, refresh, đăng xuất (thu hồi refresh token), đổi mật khẩu, xác minh email.
- Quên mật khẩu bằng token dùng một lần, lưu dạng hash, gửi email qua Mailpit.
- Khóa tạm tài khoản khi đăng nhập sai 5 lần.
- API nội bộ `/internal/users/{id}` cho notification-service lấy email, họ tên.

### 2.4 catalog-service (cổng 8081, catalog_db)

- Phim, rạp, phòng chiếu và sơ đồ ghế (loại ghế NORMAL, VIP, COUPLE), suất chiếu (2D/3D/IMAX).
- Chặn trùng giờ chiếu trong cùng phòng; nhân bản rạp; upload poster lưu ở volume.
- GET công khai, thao tác ghi cần `ADMIN`. booking-service gọi sang để lấy thông tin suất chiếu, ghế và giá.

### 2.5 booking-service (cổng 8082, booking_db)

- Sơ đồ ghế theo suất với trạng thái `AVAILABLE`, `HELD`, `BOOKED`.
- Giữ nhiều ghế trong một lệnh Redis nguyên tử, có TTL; đơn `PENDING` giữ 10 phút, vào bước thanh toán thì `PAYING` thêm 15 phút.
- Không bán trùng: ràng buộc duy nhất mỗi ghế của suất trong database, khóa lạc quan trên đơn.
- Loại vé (Người lớn, HSSV, Cao tuổi, Đôi) và cách tính giá.
- Nhận kết quả thanh toán qua RabbitMQ để chốt vé hoặc hủy đơn; phát `booking.confirmed`, `booking.refund-requested`.
- Hủy vé đã trả trước giờ chiếu 30 phút thì nhả ghế và yêu cầu hoàn tiền.
- Job quét đơn hết hạn mỗi 30 giây; thống kê và phân tích doanh thu cho admin.

### 2.6 payment-service (cổng 8084, payment_db)

- Tạo giao dịch chuyển khoản QR SePay: mỗi đơn một mã `CT` + 8 ký tự, ảnh QR có sẵn số tiền và nội dung.
- Nhận webhook SePay: kiểm chữ ký HMAC, hoặc tra lại `/v2/transactions` khi webhook không ký; xử lý mỗi giao dịch đúng một lần, kiểm đủ số tiền.
- Job đối soát 5 phút tra lại giao dịch treo; tiền về khi ghế đã nhả thì nhận lại ghế nếu còn, không thì tạo yêu cầu hoàn tiền.
- Nghe hàng đợi lỗi của cả hệ thống và tạo sự cố để admin xem, thử lại hoặc đóng.
- VNPay sandbox và cổng giả lập làm phương án dự phòng.

### 2.7 notification-service (cổng 8085, không có database)

- Nghe `booking.confirmed` để gửi email vé, mỗi ghế một mã QR (ZXing); nghe `payment.refunded` để gửi email hoàn tiền.
- Hỏi auth-service email người nhận qua API nội bộ.
- Đánh dấu email đã gửi trong Redis để không gửi trùng khi tin nhắn bị giao lại.

### 2.8 MySQL 8

Một container MySQL, mỗi service một database riêng: `auth_db`, `catalog_db`, `booking_db`, `payment_db`. Dữ liệu mẫu nạp từ `docker/mysql/seed-*.sql` khi volume trống.

### 2.9 Redis

| Dùng bởi | Mục đích |
|---|---|
| booking-service | Khóa giữ ghế theo suất, có TTL |
| api-gateway | Bộ đếm giới hạn truy cập |
| notification-service | Đánh dấu email đã gửi |

### 2.10 RabbitMQ

Mô tả chi tiết ở mục 3. Hai topic exchange cho sự kiện, một dead letter exchange cho tin nhắn lỗi.

### 2.11 Mailpit

Hộp thư thử nhận mọi email của hệ thống (vé, hoàn tiền, quên mật khẩu, xác minh, cảnh báo Grafana), xem ở cổng 8025. Khi chạy thật đổi sang SMTP thật bằng biến môi trường.

### 2.12 SePay (bên ngoài)

Cổng nhận chuyển khoản ngân hàng ở chế độ thử. Khi chạy trên máy, sepay CLI chuyển tiếp webhook về gateway và giả lập khách chuyển khoản.

### 2.13 Giám sát log

Alloy đọc log của các container, đẩy sang Loki; Grafana (cổng 3001) có dashboard tìm log theo mã đơn xuyên qua các service và cảnh báo gửi email khi thanh toán lỗi.

---

## 3. Sự kiện và hàng đợi

```mermaid
flowchart LR
    PAY[payment-service]
    BOOK[booking-service]

    subgraph RabbitMQ
      PEX{{payment.events<br/>topic}}
      BEX{{booking.events<br/>topic}}
      Q1[/booking.payment-result<br/>booking-service: chốt vé, hủy đơn/]
      Q3[/notification.refund-email<br/>notification-service: email hoàn tiền/]
      Q2[/notification.ticket-email<br/>notification-service: email vé QR/]
      Q4[/payment.booking-events<br/>payment-service: ghi nhận, hoàn tiền/]
      DLX{{movie.dlx<br/>direct}}
      DLQ[/booking.dlq · notification.dlq · payment.dlq/]
    end

    INC[payment-service<br/>tạo sự cố cho admin xử lý]

    PAY -->|payment.succeeded<br/>payment.failed<br/>payment.refunded| PEX
    BOOK -->|booking.confirmed<br/>booking.refund-requested| BEX

    PEX -->|succeeded · failed · refunded| Q1
    PEX -->|refunded| Q3
    BEX -->|confirmed| Q2
    BEX -->|confirmed · refund-requested| Q4

    Q1 & Q2 & Q3 & Q4 -.->|lỗi sau 3 lần thử| DLX
    DLX --> DLQ --> INC
```

| Exchange | Routing key | Hàng đợi | Service nhận | Việc làm |
|---|---|---|---|---|
| `payment.events` | `payment.succeeded`, `payment.failed`, `payment.refunded` | `booking.payment-result` | booking | Chốt vé hoặc hủy đơn, nhả ghế |
| `payment.events` | `payment.refunded` | `notification.refund-email` | notification | Email báo đã hoàn tiền |
| `booking.events` | `booking.confirmed` | `notification.ticket-email` | notification | Email vé kèm QR |
| `booking.events` | `booking.confirmed`, `booking.refund-requested` | `payment.booking-events` | payment | Ghi nhận đơn đã chốt, xử lý hoàn tiền |
| `movie.dlx` | tên hàng đợi lỗi | `booking.dlq`, `notification.dlq`, `payment.dlq` | payment | Tạo sự cố cho admin |

Mỗi hàng đợi thử lại 3 lần rồi mới chuyển sang hàng đợi lỗi. Các bên nhận đều xử lý idempotent nên tin nhắn bị giao lại không sinh vé hay email thứ hai.

---

## 4. Luồng đặt vé và thanh toán

```mermaid
sequenceDiagram
    autonumber
    actor K as Khách
    participant FE as Frontend
    participant GW as api-gateway
    participant BK as booking-service
    participant CT as catalog-service
    participant R as Redis
    participant PY as payment-service
    participant SP as SePay
    participant MQ as RabbitMQ
    participant NT as notification-service
    participant AU as auth-service

    K->>FE: chọn suất, ghế, loại vé
    FE->>GW: POST /booking/hold (JWT)
    GW->>BK: chuyển tiếp + X-User-Id
    BK->>CT: lấy suất chiếu, ghế, giá
    BK->>R: giữ tất cả ghế trong một lệnh (TTL)
    BK-->>FE: đơn PENDING, giữ 10 phút
    FE->>GW: POST /booking/{id}/payment/start
    GW->>BK: đơn chuyển PAYING (15 phút)
    FE->>GW: POST /payments/checkout
    GW->>PY: tạo giao dịch
    PY->>BK: GET /internal/bookings/{id} (số tiền)
    PY-->>FE: mã CTxxxxxxxx + ảnh QR chuyển khoản
    K->>SP: quét QR, chuyển khoản
    SP->>GW: webhook giao dịch
    GW->>PY: /payments/sepay/webhook
    PY->>SP: kiểm chữ ký hoặc tra lại giao dịch
    PY->>MQ: payment.succeeded
    MQ->>BK: booking.payment-result
    BK->>BK: đơn PAID, ghi ghế đã bán
    BK->>R: xóa khóa giữ ghế
    BK->>MQ: booking.confirmed
    MQ->>PY: ghi nhận đơn đã chốt
    MQ->>NT: notification.ticket-email
    NT->>AU: GET /internal/users/{id}
    NT->>NT: tạo QR, gửi email vé (Mailpit)
    Note over PY,SP: Không có webhook: job đối soát 5 phút tra lại giao dịch treo.<br/>Tiền về khi ghế đã nhả: nhận lại ghế nếu còn, không thì tạo sự cố hoàn tiền.
```

---

## 5. Dữ liệu theo service

```mermaid
flowchart LR
    subgraph A[auth_db · auth-service]
      a1[users]
      a2[refresh_tokens]
      a3[password_reset_tokens]
      a4[email_verification_tokens]
    end
    subgraph C[catalog_db · catalog-service]
      c1[movies]
      c2[cinemas]
      c3[rooms]
      c4[seats]
      c5[showtimes]
    end
    subgraph B[booking_db · booking-service]
      b1[bookings]
      b2[booking_seats]
    end
    subgraph P[payment_db · payment-service]
      p1[payments]
      p2[reconcile_runs]
      p3[reconcile_items]
      p4[incidents]
      p5[incident_actions]
    end
    a1 -. userId .-> b1
    c5 -. showtimeId .-> b1
    c4 -. seatId .-> b2
    b1 -. bookingId .-> p1
    b1 --- b2
    c2 --- c3 --- c4
    c1 --- c5
    c3 --- c5
    p2 --- p3
    p4 --- p5
```

Đường nét đứt là tham chiếu bằng mã giữa hai database, không có khóa ngoại thật. Ví dụ `bookings.user_id` chỉ lưu mã người dùng của auth_db, booking-service tự lưu thêm `user_name` để không phải hỏi auth-service mỗi lần hiển thị.

---

## 6. Triển khai bằng Docker Compose

```mermaid
flowchart TB
    subgraph May[Máy chạy Docker Desktop]
      FE[frontend Vite<br/>localhost:5173]
      subgraph Net[Docker Compose network]
        GW[api-gateway<br/>8080]
        AUTH[auth-service 8083]
        CAT[catalog-service 8081<br/>volume ảnh poster]
        BOOK[booking-service 8082]
        PAY[payment-service 8084]
        NOTIF[notification-service 8085]
        DB[(mysql-db<br/>3306 → máy 3307)]
        RD[(redis<br/>6379 → máy 6381)]
        MQ[(rabbitmq<br/>5672 → 5673<br/>UI 15673)]
        MP[(mailpit<br/>SMTP 1025 · UI 8025)]
        LK[loki 3100<br/>chỉ trong mạng]
        AL[alloy]
        GF[grafana 3001]
      end
    end
    CLI[sepay CLI<br/>chuyển tiếp webhook]
    SEPAY{{SePay sandbox}}

    FE --> GW
    GW --> AUTH & CAT & BOOK & PAY
    SEPAY --> CLI --> GW
    PAY --> SEPAY
    AUTH & CAT & BOOK & PAY --> DB
    GW & BOOK & NOTIF --> RD
    BOOK & PAY & NOTIF --> MQ
    AUTH & NOTIF & GF --> MP
    AL -->|đọc log container| LK --> GF
```

| Thành phần | Cổng trong mạng Docker | Mở ra máy |
|---|---|---|
| api-gateway | 8080 | 8080 |
| catalog / booking / auth / payment / notification | 8081 / 8082 / 8083 / 8084 / 8085 | không mở, chỉ đi qua gateway |
| mysql-db | 3306 | 3307 |
| redis | 6379 | 6381 |
| rabbitmq | 5672, UI 15672 | 5673, UI 15673 |
| mailpit | SMTP 1025, UI 8025 | 1025, 8025 |
| loki | 3100 | không mở |
| grafana | 3000 | 3001 |

Mỗi service có Dockerfile nhiều tầng (build bằng Maven, chạy trên JRE Temurin, mã biên dịch cho Java 17) và giới hạn heap qua `JAVA_OPTS`. Secret (JWT, khóa nội bộ, khóa SePay) lấy từ file `.env`.
