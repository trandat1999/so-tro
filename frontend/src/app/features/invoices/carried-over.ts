import { formatPeriod } from '../../shared/date/period';

/** Nhãn thẻ cho hóa đơn đã chuyển nợ sang hóa đơn kỳ sau: "Đã chuyển nợ sang tháng 12/2026". */
export function carriedOverLabel(carriedToPeriod: string | null | undefined): string {
  const period = formatPeriod(carriedToPeriod);
  return period ? `Đã chuyển nợ sang ${period.toLowerCase()}` : 'Đã chuyển nợ sang kỳ sau';
}

/**
 * Hóa đơn thật sự đã chuyển nợ: backend đánh dấu carriedOver, và vẫn còn nợ chưa thu.
 * Hóa đơn đã thu đủ thì không có khoản nào bị chuyển nên không hiện nhãn/ghi chú "đã chuyển nợ",
 * kể cả khi backend vẫn trả carriedOver=true (vì đã có hóa đơn kỳ sau).
 */
export function isDebtCarriedOver(info: {
  carriedOver?: boolean | null;
  outstanding: number;
}): boolean {
  return info.carriedOver === true && info.outstanding > 0;
}
