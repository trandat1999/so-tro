#!/bin/sh
# Vòng lặp chạy backup.sh mỗi ngày lúc 02:30 giờ Việt Nam (Asia/Ho_Chi_Minh, UTC+7, không có giờ mùa hè).
# 02:30 ICT = 19:30 UTC => tính bằng giây từ nửa đêm UTC, không cần gói tzdata.
# Đặt BACKUP_RUN_ON_START=true để chạy thêm một lần ngay khi container khởi động.
set -eu

TARGET_SEC=$((19 * 3600 + 30 * 60))
DAY=86400

if [ "${BACKUP_RUN_ON_START:-false}" = "true" ]; then
    sh /scripts/backup.sh || echo "[backup-loop] sao lưu lần đầu thất bại" >&2
fi

while true; do
    now="$(date -u +%s)"
    sec_of_day=$((now % DAY))
    wait_sec=$(((TARGET_SEC - sec_of_day + DAY) % DAY))
    # Vừa chạy xong trong cùng giây thì đợi sang ngày hôm sau.
    [ "$wait_sec" -gt 0 ] || wait_sec=$DAY
    echo "[backup-loop] lần sao lưu kế tiếp sau ${wait_sec}s (02:30 giờ Việt Nam)"
    sleep "$wait_sec"
    sh /scripts/backup.sh || echo "[backup-loop] sao lưu thất bại, sẽ thử lại vào ngày mai" >&2
done
