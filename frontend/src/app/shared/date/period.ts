/**
 * Kỳ tính tiền dạng "YYYY-MM" (CLAUDE.md mục 4). "Tháng hiện tại" luôn tính theo múi giờ
 * Asia/Ho_Chi_Minh, giống backend, để 0h sáng ngày mùng 1 giờ Việt Nam đã chốt được tháng mới.
 */
export const BUSINESS_TIME_ZONE = 'Asia/Ho_Chi_Minh';

const PERIOD_PATTERN = /^(\d{4})-(0[1-9]|1[0-2])$/;

/** Kỳ hiện tại theo giờ Việt Nam, ví dụ "2026-11". */
export function currentPeriod(now: Date = new Date()): string {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: BUSINESS_TIME_ZONE,
    year: 'numeric',
    month: '2-digit',
  }).formatToParts(now);
  const year = parts.find((part) => part.type === 'year')?.value ?? '1970';
  const month = parts.find((part) => part.type === 'month')?.value ?? '01';
  return `${year}-${month}`;
}

export function isValidPeriod(value: string | null | undefined): value is string {
  return typeof value === 'string' && PERIOD_PATTERN.test(value);
}

/** Cùng định dạng YYYY-MM nên so sánh chuỗi cũng là so sánh thời gian. */
export function isFuturePeriod(period: string, now: Date = new Date()): boolean {
  return period > currentPeriod(now);
}

/** Cộng/trừ số tháng: ("2026-01", -1) -> "2025-12". */
export function shiftPeriod(period: string, months: number): string {
  const match = PERIOD_PATTERN.exec(period);
  if (!match) return period;
  const index = Number(match[1]) * 12 + (Number(match[2]) - 1) + months;
  const year = Math.floor(index / 12);
  const month = (index % 12) + 1;
  return `${year}-${String(month).padStart(2, '0')}`;
}

/** "2026-11" -> "Tháng 11/2026". */
export function formatPeriod(period: string | null | undefined): string {
  const match = period ? PERIOD_PATTERN.exec(period) : null;
  return match ? `Tháng ${match[2]}/${match[1]}` : '';
}

/**
 * Kỳ lấy từ đường dẫn (?period=): chỉ nhận kỳ hợp lệ và không ở tương lai,
 * ngược lại dùng tháng hiện tại.
 */
export function periodOrCurrent(value: string | null | undefined, now: Date = new Date()): string {
  return isValidPeriod(value) && !isFuturePeriod(value, now) ? value : currentPeriod(now);
}
