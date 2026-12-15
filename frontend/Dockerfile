# syntax=docker/dockerfile:1

# ---- Giai đoạn build: Angular production trên kiến trúc của máy build ----
# File tĩnh không phụ thuộc CPU. BUILDPLATFORM giúp npm và esbuild chạy native.
# Chạy npm dưới QEMU khi cross-build arm64 thường rất chậm hoặc lỗi.
FROM --platform=$BUILDPLATFORM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build -- --configuration production

# ---- Giai đoạn chạy: Nginx đúng kiến trúc đích (amd64 và arm64) ----
# Đầu ra build của Angular nằm ở dist/frontend/browser (xem angular.json).
# Khi deploy, compose ghi đè cấu hình này bằng template trong deploy/nginx/.
FROM nginx:1.27-alpine AS runtime
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html
EXPOSE 80
