import { formatVnd } from '../../shared/money/vnd';
import { INVOICE_LINE_TYPE_LABELS, InvoiceLine } from './invoice.models';

const QUANTITY_FORMAT = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 2 });

/** Tên loại dòng bằng tiếng Việt (Tiền phòng, Điện, Nước, ...). */
export function lineTypeLabel(line: InvoiceLine): string {
  return INVOICE_LINE_TYPE_LABELS[line.type] ?? line.type;
}

/**
 * Phép tính của một dòng, ví dụ "125 kWh × 3.500đ". Tiền phòng và công nợ kỳ trước chỉ có thành tiền
 * (tiền phòng có thể tính theo ngày nên số lượng không có ý nghĩa với chủ trọ), nên trả về chuỗi rỗng.
 */
export function lineMath(line: InvoiceLine): string {
  if (line.type === 'RENT' || line.type === 'DEBT') return '';
  const quantity = QUANTITY_FORMAT.format(line.quantity);
  const unit = line.unit ? ` ${line.unit}` : '';
  return `${quantity}${unit} × ${formatVnd(line.unitPrice)}`;
}
