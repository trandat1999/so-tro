import { format, parseISO } from 'date-fns';

/** Định dạng ngày hiển thị cho người dùng (cũng dùng cho ô chọn ngày). */
export const DISPLAY_DATE_FORMAT = 'dd/MM/yyyy';

/** Date (giờ địa phương) -> "yyyy-MM-dd" để gửi cho backend. */
export function toIsoDate(date: Date): string {
  return format(date, 'yyyy-MM-dd');
}

/** "yyyy-MM-dd" -> Date lúc 0 giờ địa phương (không bị lệch múi giờ như `new Date(string)`). */
export function parseIsoDate(iso: string): Date {
  return parseISO(iso);
}

/** "2026-11-27" -> "27/11/2026". Giá trị rỗng trả về chuỗi rỗng. */
export function formatDisplayDate(iso: string | null | undefined): string {
  if (!iso) return '';
  const [year, month, day] = iso.split('-');
  return year && month && day ? `${day}/${month}/${year}` : '';
}

const BUSINESS_TIME_ZONE = 'Asia/Ho_Chi_Minh';

const DATE_TIME_FORMAT = new Intl.DateTimeFormat('en-GB', {
  timeZone: BUSINESS_TIME_ZONE,
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
});

/**
 * Th?i di?m UTC ("2026-11-27T11:30:00Z") -> "27/11/2026 18:30" theo gi? Vi?t Nam (CLAUDE.md m?c 4:
 * luu UTC, hi?n th? Asia/Ho_Chi_Minh). Gi� tr? r?ng ho?c sai d?nh d?ng tr? v? chu?i r?ng.
 */
export function formatDisplayDateTime(instant: string | null | undefined): string {
  if (!instant) return '';
  const date = new Date(instant);
  if (Number.isNaN(date.getTime())) return '';
  const parts = Object.fromEntries(
    DATE_TIME_FORMAT.formatToParts(date).map((part) => [part.type, part.value]),
  );
  return `${parts['day']}/${parts['month']}/${parts['year']} ${parts['hour']}:${parts['minute']}`;
}
