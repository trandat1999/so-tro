#!/bin/sh
# Đẩy thư mục backup ra nơi lưu trữ ngoài VPS bằng rclone, mỗi ngày lúc 03:00 giờ Việt Nam (= 20:00 UTC),
# tức sau khi backup.sh (02:30) đã chạy xong.
#
# Biến môi trường:
#   OFFSITE_RCLONE_REMOTE          đích rclone, ví dụ "mydrive:sotro-backups". Để trống = không làm gì.
#   OFFSITE_RETENTION_DAYS         số ngày giữ bản trên remote (mặc định 30)
#   RCLONE_CONFIG                  đường dẫn file cấu hình rclone (mount vào, KHÔNG commit vào git)
set -eu

TARGET_SEC=$((20 * 3600))
DAY=86400
REMOTE="${OFFSITE_RCLONE_REMOTE:-}"
KEEP_DAYS="${OFFSITE_RETENTION_DAYS:-30}"

if [ -z "$REMOTE" ]; then
    echo "[offsite] OFFSITE_RCLONE_REMOTE chưa đặt: không đẩy bản sao lưu ra ngoài. Dừng."
    # Ngủ vô hạn để container không bị restart liên tục.
    exec sleep infinity
fi

run_once() {
    echo "[offsite] $(date -u +%FT%TZ) đẩy /backups lên '$REMOTE'"
    rclone copy /backups "$REMOTE" --include 'sotro-*.dump'
    rclone delete "$REMOTE" --include 'sotro-*.dump' --min-age "${KEEP_DAYS}d"
    echo "[offsite] xong"
}

if [ "${OFFSITE_RUN_ON_START:-false}" = "true" ]; then
    run_once || echo "[offsite] đẩy lần đầu thất bại" >&2
fi

while true; do
    now="$(date -u +%s)"
    sec_of_day=$((now % DAY))
    wait_sec=$(((TARGET_SEC - sec_of_day + DAY) % DAY))
    [ "$wait_sec" -gt 0 ] || wait_sec=$DAY
    echo "[offsite] lần đẩy kế tiếp sau ${wait_sec}s (03:00 giờ Việt Nam)"
    sleep "$wait_sec"
    run_once || echo "[offsite] đẩy thất bại, sẽ thử lại vào ngày mai" >&2
done
