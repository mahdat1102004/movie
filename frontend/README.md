# Frontend — CineTicket (React + Vite)

Giao diện web cho hệ thống đặt vé xem phim, gọi backend qua `api-gateway` (mặc định `http://localhost:8080`).

## Chạy

```bash
cd frontend
npm install
cp .env.example .env   # sửa VITE_API_URL nếu gateway ở chỗ khác
npm run dev            # mở http://localhost:5173
```

Backend phải chạy trước: ở thư mục gốc `docker compose up -d --build`.

## Cấu trúc

```
src/
  api/          axios client (gắn JWT, tự refresh token) và các hàm gọi API
  context/      AuthContext: trạng thái đăng nhập
  components/   Navbar, ProtectedRoute
  pages/        các trang
```
