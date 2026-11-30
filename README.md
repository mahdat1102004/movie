# Hệ thống đặt vé xem phim — Microservice

Đồ án môn học. Backend Spring Boot (Java 21) theo kiến trúc microservice, frontend React + Vite.

## Tiến độ

| Ngày | Nội dung | Trạng thái |
|---|---|---|
| 1 | Hạ tầng Docker + MySQL, `api-gateway`, `auth-service`, frontend đăng nhập/đăng ký | ✅ |
| 2 | `catalog-service` (phim, rạp, phòng, ghế, suất chiếu), trang phim + lịch chiếu | ⬜ |
| 3 | `booking-service` + Redis giữ ghế, trang chọn ghế | ⬜ |
| 4 | `payment-service`, `notification-service` + RabbitMQ, thanh toán, vé của tôi | ⬜ |
| 5 | Trang quản trị, kiểm thử | ⬜ |
| 6 | Deploy | ⬜ |
| 7 | Báo cáo, slide, video demo | ⬜ |

## Kiến trúc hiện tại (Ngày 1)

```
Trình duyệt (React :5173) ──► api-gateway :8080 ──► auth-service :8083 ──► MySQL (auth_db)
                              (kiểm JWT, CORS,
                               giới hạn request)
```

## Chạy

Cần Docker Desktop và Node.js 20+.

```bash
cp .env.example .env            # điền secret
docker compose up -d --build    # backend: MySQL + auth-service + api-gateway
cd frontend && npm install && npm run dev   # mở http://localhost:5173
```

Kiểm tra: http://localhost:8080/actuator/health trả về `UP`.

## API Ngày 1 (qua gateway)

| Method | Đường dẫn | Mô tả |
|---|---|---|
| POST | `/api/v1/auth/register` | Đăng ký `{userName, email, password}` |
| POST | `/api/v1/auth/login` | Đăng nhập, trả `accessToken`, `refreshToken` |
| POST | `/api/v1/auth/refresh` | Lấy access token mới |
| GET | `/api/v1/auth/me` | Thông tin tài khoản (cần token) |
| POST | `/api/v1/auth/logout` | Thu hồi refresh token |
| POST | `/api/v1/auth/change-password` | Đổi mật khẩu |
