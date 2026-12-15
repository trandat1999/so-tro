# Sổ Trọ

Web app (PWA) giúp chủ nhà trọ nhỏ quản lý phòng, khách thuê, hợp đồng, chốt điện nước, hóa đơn và công nợ.

Xem thêm bối cảnh, phạm vi và lộ trình trong [CLAUDE.md](CLAUDE.md).

## Cấu trúc

```
so-tro/
├── backend/                 # Spring Boot 4 (Java 21, Maven)
├── frontend/                # Angular PWA
├── deploy/                  # Nginx, backup
├── docs/                    # ghi chú nghiệp vụ, hướng dẫn triển khai
├── docker-compose.yml       # PostgreSQL cho môi trường dev
├── docker-compose.ghcr.yml  # production: kéo image GHCR, đứng sau proxy
├── docker-compose.prod.yml  # production: tự build trên VPS, TLS riêng
└── .github/workflows/       # CI, và đẩy image lên GHCR khi vào main
```

## Yêu cầu

- JDK 21
- Node.js 22.22.3+ hoặc 24.15.0+ (Angular CLI yêu cầu)
- Docker Desktop (chạy PostgreSQL và test Testcontainers)

## Chạy local

### 1. Khởi động PostgreSQL

```bash
docker compose up -d db
```

Thông tin kết nối mặc định (đã khớp với backend): database `sotro`, user `sotro`, mật khẩu `sotro_dev_password`, port `5432`.

### 2. Chạy backend

```bash
cd backend
./mvnw spring-boot:run
```

Trên Windows dùng `mvnw.cmd spring-boot:run`. Có thể ghi đè kết nối bằng các biến môi trường `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`.

### 3. Chạy frontend

```bash
cd frontend
npm install
npm start
```

Mở `http://localhost:4200`. Dev server tự chuyển `/api` sang backend `http://localhost:8080` (`frontend/proxy.conf.json`), nên cần chạy backend trước khi đăng nhập.

## Kiểm thử

```bash
# Backend (cần Docker để chạy Testcontainers)
cd backend && ./mvnw verify

# Frontend
cd frontend && npm test
```

## Build production

```bash
cd frontend && npm run build
```

Bản build PWA nằm trong `frontend/dist/frontend/browser`. Service worker chỉ bật ở bản production.

## Triển khai

Máy chủ LAN kéo image từ GHCR (`ghcr.io/trandat1999/so-tro-backend` và `so-tro-web`), Nginx chỉ mở `127.0.0.1:8081`. Các bước GitHub, PAT, `.env` và Watchtower nằm trong [docs/deploy.md](docs/deploy.md).
