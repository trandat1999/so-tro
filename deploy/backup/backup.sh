#!/bin/sh
# Sao lưu PostgreSQL của Sổ Trọ bằng pg_dump (định dạng custom -Fc, đã nén sẵn).
#
# Biến môi trường (đa số lấy sẵn từ docker-compose.prod.yml):
#   PGHOST, PGPORT, PGUSER, PGPASSWORD, PGDATABASE   kết nối Postgres (chuẩn libpq)
#   BACKUP_DIR            thư mục ghi file (mặc định /backups)
#   BACKUP_RETENTION_DAYS số ngày giữ file (mặc định 14)
#
# Không in mật khẩu ra log. Thoát mã khác 0 nếu sao lưu lỗi.
set -eu

BACKUP_DIR="${BACKUP_DIR:-/backups}"
RETENTION_DAYS="${BACKUP_RETENTION_DAYS:-14}"
DB_NAME="${PGDATABASE:?Thiếu PGDATABASE}"

mkdir -p "$BACKUP_DIR"

stamp="$(date -u +%Y%m%dT%H%M%SZ)"
final="$BACKUP_DIR/sotro-$stamp.dump"
tmp="$final.part"

# Dọn file dở dang nếu script bị ngắt giữa chừng.
trap 'rm -f "$tmp"' EXIT

echo "[backup] $(date -u +%FT%TZ) bắt đầu sao lưu database '$DB_NAME'"
pg_dump --format=custom --no-owner --file="$tmp"

if [ ! -s "$tmp" ]; then
    echo "[backup] LỖI: file sao lưu rỗng" >&2
    exit 1
fi

# Kiểm tra file đọc được (danh mục của dump hợp lệ) trước khi coi là thành công.
if ! pg_restore --list "$tmp" >/dev/null; then
    echo "[backup] LỖI: file sao lưu không hợp lệ" >&2
    exit 1
fi

mv "$tmp" "$final"
size="$(wc -c <"$final" | tr -d ' ')"
echo "[backup] xong: $final ($size byte)"

# Xóa các bản cũ hơn RETENTION_DAYS ngày.
find "$BACKUP_DIR" -maxdepth 1 -type f -name 'sotro-*.dump' -mtime "+$RETENTION_DAYS" -print -delete |
    sed 's/^/[backup] xóa bản cũ: /'
