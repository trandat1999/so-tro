# syntax=docker/dockerfile:1

# ---- Giai đoạn build: Angular production (có service worker PWA) ----
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build -- --configuration production

# ---- Giai đoạn chạy: Nginx phục vụ file tĩnh ----
# Đầu ra build của Angular nằm ở dist/frontend/browser (xem angular.json).
FROM nginx:1.27-alpine AS runtime
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html
EXPOSE 80
