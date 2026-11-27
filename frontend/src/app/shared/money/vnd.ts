/**
 * Định dạng tiền VND theo kiểu Việt Nam: 1.500.000đ. VND không có phần thập phân nên làm tròn về số nguyên.
 */

/** Nhóm chữ số theo hàng nghìn bằng dấu chấm: 1500000 -> "1.500.000". */
export function groupThousands(value: number): string {
  const rounded = Math.round(value);
  const digits = String(Math.abs(rounded)).replace(/\B(?=(\d{3})+(?!\d))/g, '.');
  return rounded < 0 ? `-${digits}` : digits;
}

/** 1500000 -> "1.500.000đ". Giá trị rỗng/không hợp lệ trả về chuỗi rỗng. */
export function formatVnd(value: number | string | null | undefined): string {
  if (value === null || value === undefined || value === '') return '';
  const amount = Number(value);
  return Number.isFinite(amount) ? `${groupThousands(amount)}đ` : '';
}

/** Dùng cho `nzFormatter` của ô nhập tiền: hiển thị 1.500.000 khi đang gõ. */
export function vndInputFormatter(value: number): string {
  return value === null || value === undefined || Number.isNaN(value) ? '' : groupThousands(value);
}

/** Dùng cho `nzParser` của ô nhập tiền: bỏ mọi ký tự không phải chữ số (dấu chấm, chữ "đ"...). */
export function vndInputParser(text: string): number {
  const digits = text.replace(/\D/g, '');
  return digits === '' ? NaN : Number(digits);
}
