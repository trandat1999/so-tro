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
