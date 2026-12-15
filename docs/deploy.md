# Hướng dẫn triển khai và vận hành Sổ Trọ

Máy chủ đích hiện tại là một laptop **Ubuntu Server 26.04 x86_64** trong LAN công ty, IP **192.168.1.138**, không có IP công cộng, đã cài Docker. Cùng máy đang chạy **DaysLeft**. DaysLeft đã có **một** Watchtower cho cả server (chế độ label-enable, mount `~/.docker/config.json` để kéo image riêng trên GHCR). Sổ Trọ không chạy Watchtower thứ hai.

Sau này mở ra ngoài bằng **Cloudflare Tunnel** hoặc một site của **Caddy** dùng chung, trỏ về `127.0.0.1:8081`.

Có hai file Compose. Chỉ chạy một file trên một máy.

| | `docker-compose.ghcr.yml` | `docker-compose.prod.yml` |
|---|---|---|
| Dùng khi | Máy LAN này (cách đang dùng) | VPS có IP công cộng, tự build, tự giữ TLS |
| Image | Kéo `ghcr.io/trandat1999/...` | `build:` ngay trên máy |
| Cổng web | `127.0.0.1:8081` → HTTP | 80 và 443, HTTPS Let's Encrypt |
| Watchtower | Chỉ gắn label. Profile `watchtower` tắt | Không gắn label |
| Env mẫu | `.env.ghcr.example` | `.env.example` |

Cả hai dùng project name `sotro-prod` và volume `sotro-db-data`. Chuyển từ file này sang file kia thì dữ liệu Postgres còn. `down -v` của production không đụng volume dev của `docker-compose.yml`.

```
Caddy hoặc cloudflared (trên máy chủ, sau này)
        │  http://127.0.0.1:8081
        ▼
web (Nginx HTTP, tin X-Forwarded-*) ── /api/ ──► backend :8080 ──► db (Postgres 17, không công bố cổng)
        │                                              ▲
        └── file tĩnh Angular                          └── backup 02:30 → ./backups → offsite (rclone, tùy chọn)

Watchtower của DaysLeft thấy label trên backend và web rồi kéo bản :latest mới. Sổ Trọ không bật Watchtower của mình.
```

- Nginx chặn từ bên ngoài `/actuator`, `/v3/api-docs`, `/swagger-ui` (404).
- Rate limit Nginx: `/api/v1/auth/` 10 yêu cầu/phút/IP (burst 5), `/api/v1/public/` 60 yêu cầu/phút/IP (burst 20). Backend vẫn có rate limit riêng.
- Trên đường GHCR, IP khách lấy từ `X-Forwarded-For` của proxy (chỉ tin dải nội bộ). `X-Forwarded-Proto` chỉ nhận `http` hoặc `https`.

## 1. Image

Workflow [Publish images](../.github/workflows/publish-images.yml) chạy khi **push lên `main`** và khi **workflow_dispatch**. Job đầu gọi lại [CI](../.github/workflows/ci.yml) (build và test backend, frontend). Test đỏ thì không build image. CI trên pull request vẫn là workflow `CI`; trên `main` test nằm trong workflow Publish images để khỏi chạy hai lần.

Hai image, đa kiến trúc `linux/amd64` + `linux/arm64` (máy này dùng amd64):

| Image | Việc |
|---|---|
| `ghcr.io/trandat1999/so-tro-backend` | Spring Boot, cổng 8080 trong mạng Docker |
| `ghcr.io/trandat1999/so-tro-web` | Nginx + file tĩnh Angular |

Tag:

- `latest` — bản mới nhất trên `main`. Chỉ được gắn **sau khi cả hai** image cùng SHA đã push xong. Watchtower theo dõi tag này.
- SHA ngắn 7 ký tự, ví dụ `90d3ea6` — gắn với đúng commit, không đổi. Dùng để ghim hoặc rollback.

Maven và `npm` chạy trên kiến trúc của máy build (`--platform=$BUILDPLATFORM`) vì jar và file tĩnh không phụ thuộc CPU. Image chạy vẫn là JRE/Nginx đúng amd64 hoặc arm64.

Gói package trên GHCR phải để **private**. Repo `trandat1999/so-tro` đang public. Package do Actions tạo bằng `GITHUB_TOKEN` **kế thừa quyền nhìn thấy của repo**, nên lần đầu có thể là **public**. Phải vào trang package và chuyển sang private (mục 2).

## 2. Việc làm trên GitHub (một lần)

1. **Quyền workflow.** Vào repo → Settings → Actions → General → Workflow permissions → chọn **Read and write permissions** → Save.
   File workflow chỉ xin `contents: read`, `packages: write` và `actions: write` (cache). Nếu mục này đang là "Read repository contents and packages permissions" thì `packages: write` trong YAML bị hạ xuống read và bước push GHCR trả 403.
2. Merge vào `main` (hoặc bấm Run workflow của "Publish images"). Đợi job xanh.
3. Mở hai package (đổi tên nếu workflow chạy từ tài khoản khác; máy này dùng `trandat1999`):
   - <https://github.com/users/trandat1999/packages/container/so-tro-backend/settings>
   - <https://github.com/users/trandat1999/packages/container/so-tro-web/settings>
4. **Change visibility → Private.** Kiểm tra lại sau mỗi lần tạo package mới. Package public thì ai cũng `docker pull` được.
5. Vẫn ở trang settings: phần Actions access phải có repo `trandat1999/so-tro` quyền **Write**. Push bằng `GITHUB_TOKEN` từ repo đã liên kết thì thường được gắn sẵn. Nếu lần push sau khi chuyển private bị 403, thêm repo đó với quyền write.
6. Package settings không được để "Inherit access from source repository" theo kiểu public. Private + repo được quyền write là đủ để Actions tiếp tục push và để PAT ở mục 3 pull.

Không commit PAT, `.env`, hay `rclone.conf`.

## 3. Đăng nhập GHCR trên máy chủ

Classic PAT của tài khoản có quyền đọc package (chính chủ `trandat1999` là đủ):

- Scope bắt buộc: **`read:packages`**.
- Repo này public. Nếu sau này package gắn với repo **private**, PAT classic còn cần scope **`repo`**, nếu không `docker pull` bị denied.

Tạo token tại GitHub → Settings → Developer settings → Personal access tokens → Tokens (classic). Không dùng fine-grained token: GHCR hiện nhận PAT classic.

Đăng nhập **đúng user Linux mà Watchtower của DaysLeft đang mount `~/.docker/config.json`**. Một lần `docker login` dùng chung cho DaysLeft và Sổ Trọ. Watchtower đọc file đó để kéo image private; không có file này thì nó thấy tag mới nhưng pull lỗi, container giữ bản cũ.

```sh
# Dán token khi được hỏi, hoặc dùng stdin để khỏi nằm trong history.
docker login ghcr.io -u trandat1999
# hoặc:
printf '%s' 'ghp_xxx' | docker login ghcr.io -u trandat1999 --password-stdin
```

Kiểm tra: `docker pull ghcr.io/trandat1999/so-tro-web:latest` (sau khi workflow đã push và package đã private; nếu pull bị denied thì xem lại PAT và visibility).

## 4. Chuẩn bị `.env`

Trên máy chủ không cần JDK hay Node. Cần git để lấy Compose, cấu hình Nginx và script backup. Image lấy từ GHCR.

```sh
git clone https://github.com/trandat1999/so-tro.git ~/so-tro
cd ~/so-tro
cp .env.ghcr.example .env
chmod 600 .env
```

Tạo bí mật, dán vào `.env` (mỗi lệnh một lần):

```sh
openssl rand -base64 24   # POSTGRES_PASSWORD
openssl rand -base64 48   # JWT_SECRET   (ít nhất 32 byte)
openssl rand -base64 48   # CRYPTO_KEY   (ít nhất 32 ký tự)
```

Sửa thêm:

- `ADMIN_PHONE` và `ADMIN_PASSWORD` (8–72 ký tự): tạo tài khoản quản trị lần đầu, đăng nhập tại `/quan-tri/dang-nhap`. Để trống cả hai thì không có trang quản trị. Tài khoản đã có thì khởi động lại không đổi mật khẩu.
- `PASSWORD_RESET_EXPOSE_CODE=false`. Giữ nguyên. `true` thì API trả mã quên mật khẩu: ai biết số điện thoại cũng đặt lại được mật khẩu. Chưa có SMS thì người vận hành đặt lại trong trang quản trị.
- `BACKEND_IMAGE` và `WEB_IMAGE` để tag `latest` cho lần đầu.
- `WEB_HTTP_PORT=127.0.0.1:8081`. Nếu 8081 đã bị chiếm, đổi cổng nhưng **giữ `127.0.0.1:`**. Chỉ ghi `8081` sẽ mở cổng ra cả LAN.

> **CẢNH BÁO `CRYPTO_KEY`:** mất hoặc đổi khóa thì mọi số CCCD đã lưu không đọc lại được, kể cả khi khôi phục backup. Cất một bản sao trong trình quản lý mật khẩu, tách khỏi `.env` trên máy và tách khỏi bản sao lưu database. Không gửi khóa qua chat.

`.env` chỉ nằm trên máy chủ, quyền `600`.

## 5. Chạy lần đầu

```sh
cd ~/so-tro
docker compose -f docker-compose.ghcr.yml pull
docker compose -f docker-compose.ghcr.yml up -d
docker compose -f docker-compose.ghcr.yml ps
docker compose -f docker-compose.ghcr.yml logs --tail 80 backend
```

`ps`: `db` và `backend` phải `(healthy)`, `web` healthy, `backup` đang chạy. Không có container watchtower của Sổ Trọ.

Từ chính máy chủ:

```sh
curl -fsS -o /dev/null -w "trang chủ %{http_code}\n" http://127.0.0.1:8081/
curl -s -o /dev/null -w "api %{http_code}\n" http://127.0.0.1:8081/api/v1/auth/me
# kỳ vọng: trang chủ 200, api 401 (proxy tới backend, chưa đăng nhập)

docker compose -f docker-compose.ghcr.yml exec backend \
  wget -qO- http://localhost:8080/actuator/health
# kỳ vọng: {"status":"UP"}
# Từ máy khác trong LAN, curl 127.0.0.1:8081 sẽ không tới. Đó là đúng: cổng chỉ mở trên loopback.
```

`/actuator/health` qua Nginx trả 404. Health công khai của proxy sau này là trang chủ `http://127.0.0.1:8081/`.

Flyway chạy migration lúc backend khởi động. Backend khoảng 768 MB trần nhớ (`mem_limit`); JVM lấy heap tối đa khoảng 75% (khoảng 576 MB). Log xoay 5 file × 10 MB mỗi service.

## 6. Tự cập nhật

Watchtower **của DaysLeft** (đã chạy trên máy) quét container có label `com.centurylinklabs.watchtower.enable=true`. Sổ Trọ gắn label đó cho **backend** và **web**. `db`, `backup`, `offsite` không có label nên không bị kéo image mới.

Khi workflow trên `main` gắn lại tag `latest`, Watchtower pull bản mới và tạo lại hai container đó. Chúng giữ nguyên env, mạng và volume do Compose đã khai báo. Postgres không tự nâng.

Việc cần khớp với Watchtower đang có:

- Chỉ **một** Watchtower trên máy. Profile `watchtower` của Sổ Trọ **để tắt**. Hai Watchtower không scope sẽ cùng sửa một container.
- Watchtower đó **không** đặt `WATCHTOWER_SCOPE`. Container Sổ Trọ cũng không đặt scope. Nếu DaysLeft đặt scope thì nó bỏ qua container không cùng scope: hoặc bỏ scope, hoặc cả hai app cùng một scope và cùng label `com.centurylinklabs.watchtower.scope`.
- Watchtower phải là chế độ label-enable (DaysLeft đã vậy). Tắt label-enable thì nó còn cập nhật luôn Postgres.
- `docker login` ở mục 3 là của đúng user mà Watchtower mount config. Token hết hạn thì pull private thất bại; container chạy tiếp bản cũ, xem log Watchtower của DaysLeft.

`git pull` trên máy chủ **không** cần cho mỗi bản ứng dụng. Chỉ pull khi đổi Compose, Nginx (`deploy/nginx`) hoặc script backup, rồi:

```sh
cd ~/so-tro
git pull
docker compose -f docker-compose.ghcr.yml up -d
```

Profile `watchtower` của file này chỉ dành cho máy **không** chạy DaysLeft (Sổ Trọ một mình). Lúc đó mới:

```sh
docker compose -f docker-compose.ghcr.yml --profile watchtower up -d
```

Nó dùng `containrrr/watchtower:1.7.1`, `WATCHTOWER_LABEL_ENABLE=true`, `WATCHTOWER_CLEANUP=true` (xóa image cũ trên đĩa sau khi cập nhật), chu kỳ mặc định 300 giây, **không** có `WATCHTOWER_SCOPE`, và đọc `${HOME}/.docker/config.json`. File này phải đã tồn tại (do `docker login` tạo). Nếu chưa có mà vẫn mount, Docker tạo nhầm một thư mục tên `config.json` và Watchtower không đăng nhập được.

## 7. Ghim phiên bản và rollback

Tag SHA không đổi sau khi đã push. Watchtower chỉ kéo khi digest của **tag mà container đang dùng** đổi. Container đang trỏ `:latest` sẽ đi theo bản mới. Container đang trỏ `:90d3ea6` đứng yên.

Xem SHA trên GitHub Actions (bước "Tag SHA ngắn" hoặc 7 ký tự đầu của commit `main`). Rollback cả hai image về cùng một SHA đã biết là chạy tốt:

```sh
cd ~/so-tro
# sửa .env, ví dụ:
# BACKEND_IMAGE=ghcr.io/trandat1999/so-tro-backend:90d3ea6
# WEB_IMAGE=ghcr.io/trandat1999/so-tro-web:90d3ea6
docker compose -f docker-compose.ghcr.yml pull
docker compose -f docker-compose.ghcr.yml up -d
```

Watchtower không kéo hai container này về `latest` nữa vì tag SHA không bị ghi đè. Muốn nhận bản mới trở lại thì sửa `.env` về `:latest` rồi `pull` và `up -d`.

`WATCHTOWER_CLEANUP` có thể đã xóa image cũ trên đĩa. Rollback vẫn được: `pull` lấy lại từ GHCR theo tag SHA. Nên rollback trước khi migration của bản mới đã chạy và không tương thích ngược; Flyway không tự đi lùi. Backup trước khi để `latest` áp migration (mục 8).

## 8. Sao lưu và khôi phục

Service `backup` (image `postgres:17-alpine`) chạy `deploy/backup/backup.sh` **mỗi ngày 02:30 giờ Việt Nam**, ghi `./backups/sotro-<UTC>.dump` (`pg_dump -Fc`, đã nén), kiểm tra file đọc được, xóa bản cũ hơn `BACKUP_RETENTION_DAYS` (14 ngày). Không cần cron của máy. `BACKUP_RUN_ON_START=true` thì có thêm một bản lúc container lên.

```sh
docker compose -f docker-compose.ghcr.yml exec backup sh /scripts/backup.sh
ls -lh backups/
```

Bản chỉ nằm trên laptop thì đĩa hỏng là mất. Bật đẩy ra ngoài.

### 8.1. Offsite (rclone)

Profile `offsite`, tắt mặc định. Remote có thể là Google Drive, Cloudflare R2, Backblaze B2, S3.

1. Tạo `deploy/rclone/rclone.conf` (nằm trong `.gitignore`):
   ```sh
   docker run --rm -it -v "$PWD/deploy/rclone:/config/rclone" rclone/rclone config
   ```
   Đặt tên remote, ví dụ `offsite`.
2. Trong `.env`: `OFFSITE_RCLONE_REMOTE=offsite:sotro-backups`
3. Khởi động: `docker compose -f docker-compose.ghcr.yml --profile offsite up -d`
   Không thêm `watchtower` vào profile này trên máy đang có DaysLeft.
4. Thử ngay:
   ```sh
   docker compose -f docker-compose.ghcr.yml --profile offsite run --rm \
     -e OFFSITE_RUN_ON_START=true offsite
   ```

Service `offsite` chạy lúc **03:00 giờ Việt Nam**, `rclone copy` các file `sotro-*.dump` và xóa bản trên remote cũ hơn `OFFSITE_RETENTION_DAYS` (30 ngày). Nên dùng remote kiểu `crypt` của rclone: backup có dữ liệu cá nhân (CCCD đã mã hóa bằng `CRYPTO_KEY`, tên và số điện thoại thì không).

### 8.2. Diễn tập khôi phục

Vào database thử `sotro_restore` (không đụng database đang chạy):

```sh
docker compose -f docker-compose.ghcr.yml exec backup \
  sh /scripts/restore.sh /backups/sotro-20261127T193000Z.dump
docker compose -f docker-compose.ghcr.yml exec db \
  psql -U sotro -d sotro_restore -c "select count(*) from owner"
docker compose -f docker-compose.ghcr.yml exec db \
  psql -U sotro -d postgres -c "DROP DATABASE sotro_restore"
```

Khôi phục đè database đang dùng (script từ chối nếu thiếu `--yes`). Dùng **cùng `CRYPTO_KEY`** với lúc backup:

```sh
docker compose -f docker-compose.ghcr.yml stop backend web
docker compose -f docker-compose.ghcr.yml exec backup \
  sh /scripts/restore.sh --target-db sotro --yes /backups/<file>.dump
docker compose -f docker-compose.ghcr.yml start backend web
```

## 9. Mở ra ngoài sau này

Ứng dụng không tự xin chứng chỉ và không nghe 443. Proxy trên máy chủ nói HTTP với `127.0.0.1:8081` và tự lo TLS với bên ngoài. Nginx của Sổ Trọ đọc `X-Forwarded-Proto` và `X-Forwarded-For` do proxy đó gửi.

### Cloudflare Tunnel

`cloudflared` chạy trên 192.168.1.138 (systemd hoặc Docker riêng, không thêm vào Compose của Sổ Trọ). Ví dụ `config.yml`:

```yaml
ingress:
  - hostname: so-tro.example.com
    service: http://127.0.0.1:8081
  - service: http_status:404
```

Tunnel ra internet không cần mở port trên router. Hostname trỏ theo bản ghi Cloudflare của tunnel.

### Caddy dùng chung

Một site trong Caddyfile của máy (Caddy đã chạy cho dịch vụ khác thì thêm block, không tạo Caddy thứ hai):

```caddy
so-tro.example.com {
    reverse_proxy 127.0.0.1:8081
}
```

Caddy gửi `X-Forwarded-For` và `X-Forwarded-Proto`. HSTS đặt ở Caddy nếu cần, không đặt trong `nginx.behind-proxy.conf`.

Đổi cổng trong `.env` (`WEB_HTTP_PORT`) thì sửa cùng một số trong tunnel hoặc Caddy.

## 10. Bí mật

- Đổi `JWT_SECRET`: mọi người đăng xuất. Sửa `.env` rồi `up -d`.
- **Không đổi `CRYPTO_KEY`** nếu chưa có kế hoạch giải mã lại. Đổi là mất CCCD đã lưu.
- Đổi `POSTGRES_PASSWORD` sau khi database đã tạo: đổi trong Postgres trước, rồi mới sửa `.env`:
  ```sh
  docker compose -f docker-compose.ghcr.yml exec db \
    psql -U sotro -c "ALTER USER sotro PASSWORD '...'"
  ```
- Không in `.env`, token hay số CCCD vào log hoặc issue.

## 11. Sự cố

| Hiện tượng | Kiểm tra |
|---|---|
| `pull` access denied | PAT `read:packages`, `docker login` đúng user, package đã private và tài khoản được đọc. Repo private thì PAT cần thêm scope `repo` |
| Workflow push 403 | Mục 2: Workflow permissions = Read and write; package settings vẫn cho repo write sau khi chuyển private |
| Package ai cũng pull được | Visibility vẫn public. Vào settings của từng package, chuyển Private |
| `web` restart, log Nginx báo biến rỗng | `NGINX_CONF` phải là `nginx.behind-proxy.conf`. File HTTPS cần chứng chỉ, Compose GHCR không mount certbot |
| Backend restart | `logs backend`: sai `POSTGRES_PASSWORD` (volume đã tạo với mật khẩu cũ), hoặc `JWT_SECRET` / `CRYPTO_KEY` ngắn hơn 32 ký tự |
| Backend bị OOM | `mem_limit` 768m. Tăng `mem_limit` trong `docker-compose.ghcr.yml` (JVM tự theo trần, không cần `-Xmx`). `memswap_limit` lỗi trên daemon không có swap accounting thì xóa dòng đó |
| 502 | Backend chưa xong (đợi health, khoảng một phút) |
| 429 khi đăng nhập | Nginx 10 yêu cầu/phút/IP. Mọi người ra cùng một IP proxy thì chia hạn mức |
| Trang trắng, console báo CSP | Hash script inline trong `nginx.behind-proxy.conf`, `nginx.prod.conf` và `nginx.local.conf` đã cũ. Lấy `sha256-...` trong console, sửa ba file, `up -d web`. Bản GHCR chỉ nhận file Nginx mới sau `git pull` vì file được mount từ máy, không nằm trong image |
| Watchtower không đổi bản | Container không còn tag `latest` (đang ghim SHA), hoặc Watchtower có `WATCHTOWER_SCOPE` khác, hoặc `docker login` hết hạn. Không bật Watchtower thứ hai để "sửa" |
| Ổ đầy | `docker system df`, `docker image prune -f`, thư mục `./backups` |

## 12. Danh sách kiểm tra

- [ ] Workflow permissions của repo là Read and write; lần Publish images trên `main` xanh
- [ ] `so-tro-backend` và `so-tro-web` trên GHCR đang **Private**, repo vẫn có quyền Actions write
- [ ] PAT classic `read:packages` đã `docker login ghcr.io` bằng đúng user của Watchtower DaysLeft
- [ ] `.env` quyền 600, không có trong git; `CRYPTO_KEY` có bản sao ở nơi khác
- [ ] `JWT_SECRET` và `CRYPTO_KEY` dài ≥ 32 ký tự; `PASSWORD_RESET_EXPOSE_CODE=false`
- [ ] `docker compose ps` không có Watchtower của Sổ Trọ; chỉ `web` có cổng, và cổng là `127.0.0.1:8081`
- [ ] `curl http://127.0.0.1:8081/` trả 200; `/api/v1/auth/me` trả 401; `/actuator/health` qua Nginx trả 404
- [ ] DaysLeft giữ một Watchtower, không đặt `WATCHTOWER_SCOPE` (hoặc hai app cùng scope)
- [ ] Backup hằng ngày đã có file trong `./backups`; offsite đã thử nếu có remote
- [ ] Đã diễn tập khôi phục vào `sotro_restore`

## 13. Phụ lục: tự build trên VPS (`docker-compose.prod.yml`)

Dùng khi máy **có IP công cộng**, tự build image, tự xin chứng chỉ Let's Encrypt. Không dùng file này trên laptop 192.168.1.138 (máy đó không build, không mở 443, không chạy certbot).

Env: `cp .env.example .env`, điền `DOMAIN`, `LETSENCRYPT_EMAIL`, và các bí mật cùng quy tắc mục 4 và 10. `chmod 600 .env`.

Tối thiểu 1 vCPU, 2 GB RAM, 20 GB đĩa. Build trên máy 2 GB thì nên có swap khoảng 2 GB. Tường lửa: 22, 80, 443. Cổng Docker công bố có thể đi vòng UFW, nên chỉ `web` có `ports:`.

```sh
# 1. HTTP tạm để ACME
mkdir -p deploy/certbot/conf deploy/certbot/www
NGINX_CONF=./deploy/nginx/nginx.local.conf \
  docker compose -f docker-compose.prod.yml up -d --build web

# 2. Xin chứng chỉ
set -a; . ./.env; set +a
docker compose -f docker-compose.prod.yml --profile tls run --rm certbot certonly \
  --webroot -w /var/www/certbot -d "$DOMAIN" \
  --email "$LETSENCRYPT_EMAIL" --agree-tos --no-eff-email

# 3. Cả stack, Nginx HTTPS (mặc định của file này)
docker compose -f docker-compose.prod.yml up -d --build
```

Gia hạn (sửa đường dẫn):

```cron
17 3,15 * * * cd /home/ubuntu/so-tro && docker compose -f docker-compose.prod.yml --profile tls run --rm certbot renew --webroot -w /var/www/certbot --quiet && docker compose -f docker-compose.prod.yml exec -T web nginx -s reload
```

Cập nhật: `git pull` rồi `docker compose -f docker-compose.prod.yml up -d --build`. Backup và khôi phục giống mục 8, đổi `-f docker-compose.ghcr.yml` thành `-f docker-compose.prod.yml`.

Chạy thử HTTP trên máy dev, không cần tên miền:

```sh
cp .env.example .env.local-test
# thêm WEB_HTTP_PORT=8088, WEB_HTTPS_PORT=8443, NGINX_CONF=./deploy/nginx/nginx.local.conf
docker compose -f docker-compose.prod.yml --env-file .env.local-test up -d --build
curl -i http://localhost:8088/
docker compose -f docker-compose.prod.yml --env-file .env.local-test down -v
```

File `.env.local-test` bị `.gitignore` (mẫu `.env.*`). Đừng commit.

CSP: xem mục 11. Nếu Nginx VPS đứng sau Cloudflare, `$remote_addr` là IP proxy; cần `real_ip` (bản `nginx.behind-proxy.conf` đã làm việc đó cho đường GHCR).
