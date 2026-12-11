# Hướng dẫn triển khai và vận hành Sổ Trọ (production)

Tài liệu cho một VPS nhỏ chạy Docker Compose. Các bước đánh dấu **[CẦN VPS/TÊN MIỀN]** chỉ làm được khi bạn đã có VPS và tên miền thật.

## 1. Kiến trúc

```
Internet ──80/443──> web (Nginx) ──/api/──> backend (Spring Boot :8080) ──> db (Postgres 17)
                      │  └ file tĩnh Angular PWA (nằm trong image web)
                      └ certbot (profile tls, chạy tay)       backup (02:30 hằng ngày) ──> ./backups ──> offsite (rclone, tùy chọn)
```

- **Một container `web` duy nhất** vừa phục vụ file tĩnh Angular (image build từ `frontend/Dockerfile`) vừa làm reverse proxy `/api/` sang backend. Cùng origin nên không cần CORS.
- Chỉ `web` công bố cổng 80/443. `db` và `backend` chỉ truy cập được trong mạng nội bộ Docker.
- Nginx chặn từ bên ngoài các đường `/actuator`, `/v3/api-docs`, `/swagger-ui` (trả 404).
- Rate limit ở Nginx: `/api/v1/auth/` 10 yêu cầu/phút/IP (burst 5), `/api/v1/public/` 60 yêu cầu/phút/IP (burst 20), vượt thì trả 429. Đây là lớp phụ, backend vẫn có rate limit riêng.
- File liên quan: `docker-compose.prod.yml`, `.env.example`, `backend/Dockerfile`, `frontend/Dockerfile`, `deploy/nginx/*`, `deploy/backup/*`.
- Compose production dùng project name riêng `sotro-prod` nên **không đụng** tới volume của `docker-compose.yml` dùng cho dev.

## 2. Chuẩn bị **[CẦN VPS/TÊN MIỀN]**

1. VPS Linux (Ubuntu 22.04/24.04), tối thiểu **1 vCPU, 2 GB RAM, 20 GB ổ đĩa** (backend Java dùng khoảng 400-600 MB; build image cần thêm RAM, nên bật swap 2 GB nếu chỉ có 2 GB).
2. Cài Docker Engine + plugin Compose v2: <https://docs.docker.com/engine/install/ubuntu/>. Kiểm tra: `docker compose version`.
3. Tường lửa chỉ mở **22 (SSH), 80, 443**:
   ```sh
   sudo ufw allow 22/tcp && sudo ufw allow 80/tcp && sudo ufw allow 443/tcp && sudo ufw enable
   ```
   Lưu ý: cổng do Docker công bố có thể bỏ qua UFW. Vì vậy chỉ `web` được phép công bố cổng (đã đúng trong compose), không thêm `ports:` cho `db`/`backend`.
4. DNS: tạo bản ghi **A** `so-tro.example.com` → IP VPS (thay bằng tên miền thật). Đợi DNS lan truyền (`dig +short so-tro.example.com`).
5. Cần: **email** cho Let's Encrypt, và **nơi lưu backup ngoài VPS** (xem mục 7).

## 3. Triển khai lần đầu **[CẦN VPS/TÊN MIỀN]**

```sh
git clone <địa-chỉ-repo> so-tro && cd so-tro
cp .env.example .env
nano .env          # sửa DOMAIN, LETSENCRYPT_EMAIL và mọi giá trị change-me
```

Tạo bí mật (chạy từng lệnh, dán kết quả vào `.env`):

```sh
openssl rand -base64 24   # POSTGRES_PASSWORD
openssl rand -base64 48   # JWT_SECRET
openssl rand -base64 48   # CRYPTO_KEY
```

> **CẢNH BÁO `CRYPTO_KEY`:** mất hoặc đổi khóa này thì mọi số CCCD đã lưu sẽ không đọc lại được, kể cả khi khôi phục backup. Cất một bản sao trong trình quản lý mật khẩu, tách khỏi backup database. Không bao giờ commit `.env`.

Hạn chế quyền: `chmod 600 .env`.

Để các lệnh `docker compose` ngắn gọn, thêm vào đầu `.env` (hoặc export trong shell):

```sh
COMPOSE_FILE=docker-compose.prod.yml
```

Phần dưới viết đầy đủ `-f docker-compose.prod.yml` cho rõ ràng.

### 3.1. Cấp chứng chỉ HTTPS (HTTP-01 qua webroot)

Nginx bản HTTPS cần chứng chỉ trước khi khởi động, nên làm theo thứ tự: chạy tạm bản HTTP, xin chứng chỉ, rồi chuyển sang bản HTTPS.

```sh
# Bước 1: chạy web bản HTTP thuần (nginx.local.conf) để trả thử thách ACME ở cổng 80
mkdir -p deploy/certbot/conf deploy/certbot/www
NGINX_CONF=./deploy/nginx/nginx.local.conf docker compose -f docker-compose.prod.yml up -d --build web

# Bước 2: xin chứng chỉ (thay domain và email, hoặc dùng biến trong .env)
set -a; . ./.env; set +a
docker compose -f docker-compose.prod.yml --profile tls run --rm certbot certonly \
  --webroot -w /var/www/certbot -d "$DOMAIN" \
  --email "$LETSENCRYPT_EMAIL" --agree-tos --no-eff-email

# Bước 3: chạy lại web với cấu hình HTTPS (mặc định), cả stack
docker compose -f docker-compose.prod.yml up -d --build
```

Nếu bước 2 lỗi: kiểm tra DNS đã trỏ đúng IP, cổng 80 đã mở, bước 1 đã chạy. Khi thử nhiều lần nên thêm `--staging` để khỏi dính giới hạn của Let's Encrypt.

Kiểm tra: mở `https://so-tro.example.com`, `http://...` phải chuyển sang HTTPS.

### 3.2. Gia hạn chứng chỉ

Chứng chỉ hết hạn sau 90 ngày. Gia hạn bằng cron (chạy 2 lần/ngày là đủ, lệnh chỉ thực sự gia hạn khi còn dưới 30 ngày):

```sh
crontab -e
# thêm dòng (sửa đường dẫn /home/ubuntu/so-tro cho đúng):
17 3,15 * * * cd /home/ubuntu/so-tro && docker compose -f docker-compose.prod.yml --profile tls run --rm certbot renew --webroot -w /var/www/certbot --quiet && docker compose -f docker-compose.prod.yml exec -T web nginx -s reload
```

Thử khô: `docker compose -f docker-compose.prod.yml --profile tls run --rm certbot renew --dry-run`.

## 4. Cập nhật ứng dụng

```sh
cd ~/so-tro
git pull
docker compose -f docker-compose.prod.yml up -d --build      # build lại backend/web, giữ nguyên db
docker compose -f docker-compose.prod.yml ps                  # backend phải "healthy"
docker compose -f docker-compose.prod.yml logs --tail 50 backend
docker image prune -f                                         # dọn image cũ
```

Flyway tự chạy migration khi backend khởi động. **Hãy backup trước khi cập nhật bản có migration mới** (mục 7). Frontend là PWA: người dùng nhận bản mới sau khi mở lại app (service worker tự cập nhật).

## 5. Kiểm tra sức khỏe, log

`/actuator/health` **không** mở ra internet (Nginx trả 404). Kiểm tra từ bên trong mạng Docker:

```sh
docker compose -f docker-compose.prod.yml exec backend wget -qO- http://localhost:8080/actuator/health
# kỳ vọng: {"status":"UP"}
docker compose -f docker-compose.prod.yml ps        # cột STATUS có (healthy)
```

> Yêu cầu backend đã bật Actuator và cho phép `/actuator/health` không cần đăng nhập. Nếu chưa, healthcheck của image sẽ báo `unhealthy` (ứng dụng vẫn chạy được).

Log (mỗi service tự xoay vòng tối đa 5 file x 10 MB):

```sh
docker compose -f docker-compose.prod.yml logs -f backend
docker compose -f docker-compose.prod.yml logs -f web      # access log + lỗi Nginx
docker compose -f docker-compose.prod.yml logs --tail 100 backup
```

Giám sát: **chưa có công cụ theo dõi lỗi bên ngoài** (Sentry...). Hiện chỉ xem log và health thủ công; nên dùng thêm một dịch vụ ping miễn phí (UptimeRobot, Better Stack) vào trang chủ `https://DOMAIN` để báo khi sập. Đã ghi vào backlog.

## 6. Quản lý bí mật

- `.env` chỉ nằm trên VPS, quyền `600`, không commit, không gửi qua chat.
- Đổi `JWT_SECRET`: mọi người dùng bị đăng xuất, chấp nhận được. Sửa `.env` rồi `up -d`.
- `PASSWORD_RESET_EXPOSE_CODE` phải là `false` trên server. Bật `true` thì API trả mã quên mật khẩu cho người gọi: ai biết số điện thoại cũng đặt lại được mật khẩu. Khi chưa có SMS, chủ trọ quên mật khẩu thì người vận hành đặt lại trong trang quản trị (`/quan-tri`), mục chi tiết chủ trọ.
- `ADMIN_PHONE` và `ADMIN_PASSWORD` (8–72 ký tự) tạo tài khoản quản trị lần đầu. Docker production truyền chuỗi rỗng nếu biến không có trong `.env`, nên không dùng mật khẩu mặc định của máy dev. Tài khoản đã có thì khởi động lại không đổi mật khẩu. Đăng nhập tại `https://DOMAIN/quan-tri/dang-nhap`.
- **Không đổi `CRYPTO_KEY`** trừ khi đã có kế hoạch giải mã lại dữ liệu cũ (đổi là mất CCCD đã lưu).
- Đổi `POSTGRES_PASSWORD` sau khi database đã tạo: phải đổi trong Postgres trước (`docker compose -f docker-compose.prod.yml exec db psql -U sotro -c "ALTER USER sotro PASSWORD '...'"`), rồi mới sửa `.env` và `up -d`.
- Không in/dán nội dung `.env`, token hay số CCCD vào log hoặc issue.

## 7. Sao lưu và khôi phục

### 7.1. Backup tự động

Service `backup` (image `postgres:17-alpine`) chạy `deploy/backup/backup.sh` **mỗi ngày 02:30 giờ Việt Nam**, ghi file `./backups/sotro-<UTC>.dump` (định dạng `pg_dump -Fc`, đã nén sẵn), kiểm tra file đọc được, và xóa bản cũ hơn `BACKUP_RETENTION_DAYS` (mặc định 14 ngày). Vòng lặp backup khởi động cùng `docker compose up -d`, không cần cron của máy chủ. Muốn có một bản ngay lúc khởi động, đặt `BACKUP_RUN_ON_START=true` trong `.env`.

Chạy backup thủ công:

```sh
docker compose -f docker-compose.prod.yml exec backup sh /scripts/backup.sh
ls -lh backups/
```

> Backup chỉ nằm cùng VPS thì chưa an toàn: VPS hỏng là mất cả hai. **Phải bật đẩy ra ngoài (mục 7.2).**

### 7.2. Đẩy backup ra ngoài VPS (rclone) **[CẦN NƠI LƯU TRỮ + THÔNG TIN ĐĂNG NHẬP]**

Dùng rclone, hỗ trợ Google Drive, Cloudflare R2, Backblaze B2, S3, ... Ví dụ cấu hình:

1. Tạo file `deploy/rclone/rclone.conf` (đã nằm trong `.gitignore`, không commit). Cách dễ nhất là chạy trình hướng dẫn:
   ```sh
   docker run --rm -it -v "$PWD/deploy/rclone:/config/rclone" rclone/rclone config
   ```
   Đặt tên remote, ví dụ `offsite`.
2. Trong `.env`:
   ```sh
   OFFSITE_RCLONE_REMOTE=offsite:sotro-backups
   COMPOSE_PROFILES=offsite
   ```
3. Khởi động: `docker compose -f docker-compose.prod.yml up -d`.
4. Thử ngay: `docker compose -f docker-compose.prod.yml run --rm -e OFFSITE_RUN_ON_START=true offsite` (xem log, rồi kiểm tra file xuất hiện trên remote; nhấn Ctrl+C sau dòng "xong").

Service `offsite` chạy lúc **03:00 giờ Việt Nam**, `rclone copy` các file `sotro-*.dump` lên remote và xóa bản trên remote cũ hơn `OFFSITE_RETENTION_DAYS` (30 ngày). Nên mã hóa dữ liệu (remote kiểu `crypt` của rclone) vì backup chứa dữ liệu cá nhân (CCCD đã mã hóa bằng `CRYPTO_KEY`, nhưng tên, số điện thoại thì không).

### 7.3. Diễn tập khôi phục (làm ít nhất mỗi quý một lần)

Khôi phục vào database thử `sotro_restore` (an toàn, không đụng database đang chạy):

```sh
ls backups/                                         # chọn file
docker compose -f docker-compose.prod.yml exec backup \
  sh /scripts/restore.sh /backups/sotro-20261127T193000Z.dump
# kỳ vọng: "[restore] xong: database 'sotro_restore' có N bảng trong schema public"

# kiểm tra dữ liệu
docker compose -f docker-compose.prod.yml exec db psql -U sotro -d sotro_restore -c "select count(*) from owner"
# dọn sau khi kiểm tra
docker compose -f docker-compose.prod.yml exec db psql -U sotro -d postgres -c "DROP DATABASE sotro_restore"
```

Khôi phục thật khi sự cố (**ghi đè dữ liệu hiện tại**, script từ chối nếu thiếu `--yes`):

```sh
docker compose -f docker-compose.prod.yml stop backend
docker compose -f docker-compose.prod.yml exec backup \
  sh /scripts/restore.sh --target-db sotro --yes /backups/<file>.dump
docker compose -f docker-compose.prod.yml start backend
```

Nếu chuyển sang VPS mới: dựng stack như mục 3 (với **cùng `CRYPTO_KEY`**), chép file dump vào `./backups`, chạy lệnh khôi phục thật ở trên.

## 8. Chạy thử cục bộ (không cần tên miền)

```sh
cp .env.example .env.local-test       # điền giá trị thử, KHÔNG commit (đã bị .gitignore)
# thêm vào file: WEB_HTTP_PORT=8088, WEB_HTTPS_PORT=8443, NGINX_CONF=./deploy/nginx/nginx.local.conf
docker compose -f docker-compose.prod.yml --env-file .env.local-test up -d --build
curl -i http://localhost:8088/                 # trang Angular
curl -i http://localhost:8088/api/v1/auth/me   # 401 nghĩa là proxy hoạt động
docker compose -f docker-compose.prod.yml --env-file .env.local-test down -v   # dọn, xóa cả dữ liệu thử
```

## 9. Xử lý sự cố nhanh

| Hiện tượng | Kiểm tra |
|---|---|
| `web` không lên, log báo thiếu `fullchain.pem` | Chưa cấp chứng chỉ: làm mục 3.1, hoặc tạm đặt `NGINX_CONF=./deploy/nginx/nginx.local.conf` |
| Backend restart liên tục | `logs backend`: thường do sai `POSTGRES_PASSWORD` (volume db đã tạo với mật khẩu cũ) hoặc `JWT_SECRET`/`CRYPTO_KEY` ngắn hơn 32 ký tự |
| 502 từ Nginx | Backend chưa khởi động xong (đợi ~30 giây) hoặc đang lỗi |
| 429 khi đăng nhập | Quá giới hạn 10 yêu cầu/phút/IP của Nginx; đợi một phút |
| Trang trắng sau khi nâng Angular, console báo lỗi CSP | Hash của script inline trong `deploy/nginx/nginx.prod.conf` đã đổi, xem mục 10 |
| Ổ đĩa đầy | `docker system df`, `docker image prune -f`, kiểm tra `./backups` |

## 10. Ghi chú về CSP

CSP trong Nginx cho phép: script cùng origin và một đoạn script inline cố định do Angular chèn vào `index.html` (nạp CSS quan trọng), style inline (ng-zorro cần), ảnh từ `self`, `data:` và `https://img.vietqr.io`. Nếu sau khi nâng Angular trang không nạp style, mở console của trình duyệt: lỗi CSP sẽ in ra đúng giá trị `sha256-...` mong đợi. Thay giá trị đó trong `nginx.prod.conf` và `nginx.local.conf`, rồi `docker compose -f docker-compose.prod.yml up -d web`. Nếu thêm font Google hoặc CDN khác thì phải bổ sung nguồn tương ứng vào CSP.

Nếu đặt Nginx sau Cloudflare hoặc proxy khác, `X-Forwarded-For` hiện lấy `$remote_addr` (IP của proxy đó), rate limit sẽ tính theo IP proxy: cần cấu hình `real_ip` trước.

## 11. Danh sách kiểm tra bảo mật

- [ ] `.env` quyền 600, không có trong git (`git status` sạch), đã lưu bản sao `CRYPTO_KEY` ngoài VPS
- [ ] Mọi giá trị `change-me` đã thay; `JWT_SECRET`, `CRYPTO_KEY` dài ≥ 32 ký tự, ngẫu nhiên
- [ ] Tường lửa chỉ mở 22/80/443; SSH dùng khóa, tắt đăng nhập mật khẩu và root
- [ ] `docker compose ps` chỉ `web` có cổng công bố ra ngoài
- [ ] `curl -I https://DOMAIN/actuator/health` và `/v3/api-docs` trả 404
- [ ] HTTP chuyển sang HTTPS; có header HSTS (`curl -I https://DOMAIN`)
- [ ] Chứng chỉ có cron gia hạn, đã chạy `renew --dry-run` thành công
- [ ] Backup chạy hằng ngày, đã đẩy ra ngoài VPS, đã diễn tập khôi phục ít nhất một lần
- [ ] Hệ điều hành cập nhật bản vá (`unattended-upgrades`), Docker cập nhật định kỳ
- [ ] Có ping giám sát trang chủ

## 12. Việc nào cần bạn tự làm

| Việc | Cần |
|---|---|
| Thuê/chuẩn bị VPS, cài Docker, mở tường lửa | VPS |
| Mua tên miền, trỏ bản ghi A | Tên miền |
| Cấp chứng chỉ Let's Encrypt, cron gia hạn | VPS + tên miền + email |
| Điền `.env` bằng giá trị bí mật thật | Tự tạo bằng `openssl` |
| Cấu hình đẩy backup ra ngoài | Tài khoản dịch vụ lưu trữ (Drive/R2/B2/S3) + file `rclone.conf` |
| Tự xác minh quy định bảo vệ dữ liệu cá nhân hiện hành | Người vận hành |
