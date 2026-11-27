#!/bin/sh
# Khôi phục bản sao lưu của Sổ Trọ.
#
# Cách dùng:
#   restore.sh [--target-db TEN_DB] [--yes] FILE_DUMP
#
#   --target-db  Database đích. Mặc định: sotro_restore (database thử, an toàn).
#   --yes        Bắt buộc khi đích TRÙNG database đang chạy thật (PGDATABASE): lệnh sẽ ghi đè dữ liệu.
#
# Biến môi trường: PGHOST, PGPORT, PGUSER, PGPASSWORD, PGDATABASE (database đang chạy thật).
# Khi khôi phục vào database thật: hãy dừng backend trước (docker compose stop backend).
set -eu

TARGET_DB="sotro_restore"
CONFIRM="no"
FILE=""

while [ $# -gt 0 ]; do
    case "$1" in
        --target-db)
            [ $# -ge 2 ] || { echo "Thiếu giá trị cho --target-db" >&2; exit 2; }
            TARGET_DB="$2"
            shift 2
            ;;
        --yes)
            CONFIRM="yes"
            shift
            ;;
        -h | --help)
            sed -n '2,12p' "$0"
            exit 0
            ;;
        -*)
            echo "Tham số không hợp lệ: $1" >&2
            exit 2
            ;;
        *)
            FILE="$1"
            shift
            ;;
    esac
done

LIVE_DB="${PGDATABASE:?Thiếu PGDATABASE}"

if [ -z "$FILE" ]; then
    echo "Thiếu đường dẫn file dump. Xem: restore.sh --help" >&2
    exit 2
fi
if [ ! -s "$FILE" ]; then
    echo "Không tìm thấy hoặc file dump rỗng: $FILE" >&2
    exit 1
fi

# Tên database chỉ gồm chữ, số, gạch dưới (tránh chèn lệnh SQL).
case "$TARGET_DB" in
    *[!A-Za-z0-9_]* | "")
        echo "Tên database đích không hợp lệ: $TARGET_DB" >&2
        exit 2
        ;;
esac

if [ "$TARGET_DB" = "$LIVE_DB" ] && [ "$CONFIRM" != "yes" ]; then
    echo "TỪ CHỐI: đích '$TARGET_DB' là database đang chạy thật." >&2
    echo "Nếu chắc chắn muốn ghi đè, chạy lại với --yes (và nên dừng backend trước)." >&2
    exit 1
fi

echo "[restore] $(date -u +%FT%TZ) khôi phục '$FILE' vào database '$TARGET_DB'"

# Tạo database đích nếu chưa có (kết nối qua database 'postgres').
exists="$(psql -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname = '$TARGET_DB'")"
if [ "$exists" != "1" ]; then
    psql -d postgres -v ON_ERROR_STOP=1 -c "CREATE DATABASE \"$TARGET_DB\""
fi

# --clean --if-exists: xóa đối tượng cũ rồi tạo lại, chạy lại nhiều lần vẫn được.
pg_restore --dbname="$TARGET_DB" --clean --if-exists --no-owner --exit-on-error "$FILE"

tables="$(psql -d "$TARGET_DB" -tAc "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public'")"
echo "[restore] xong: database '$TARGET_DB' có $tables bảng trong schema public"
