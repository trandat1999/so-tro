import { formatPeriod } from '../../shared/date/period';

/** Nhãn thẻ cho hóa đơn đã chuyển nợ sang hóa đơn kỳ sau: "Đã chuyển nợ sang tháng 12/2026". */
export function carriedOverLabel(carriedToPeriod: string | null | undefined): string {
  const period = formatPeriod(carriedToPeriod);
  return period ? `Đã chuyển nợ sang ${period.toLowerCase()}` : 'Đã chuyển nợ sang kỳ sau';
}
