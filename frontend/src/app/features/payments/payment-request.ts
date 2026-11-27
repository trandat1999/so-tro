import { AbstractControl, ValidationErrors } from '@angular/forms';
import { formatVnd } from '../../shared/money/vnd';
import {
  MAX_PAYMENT_NOTE_LENGTH,
  RecordPaymentRequest,
  SelectablePaymentMethod,
} from './payment.models';

/**
 * Kiểm tra số tiền thu giống backend: số nguyên, lớn hơn 0 và không vượt số còn nợ
 * (không cho trả dư). Trả về thông báo tiếng Việt hoặc null nếu hợp lệ.
 */
export function validatePaymentAmount(amount: number | null, outstanding: number): string | null {
  if (amount === null || amount === undefined || Number.isNaN(amount)) {
    return 'Vui lòng nhập số tiền thu';
  }
  if (!Number.isInteger(amount)) {
    return 'Số tiền phải là số nguyên (VND không có phần thập phân)';
  }
  if (amount <= 0) return 'Số tiền thu phải lớn hơn 0';
  if (amount > outstanding) {
    return `Số tiền thu không được vượt quá số còn nợ (${formatVnd(outstanding)})`;
  }
  return null;
}

/** Validator của Angular cho ô số tiền; thông báo nằm ở khóa "message" để FormFieldComponent hiển thị. */
export function paymentAmountValidator(outstanding: number) {
  return (control: AbstractControl<number | null>): ValidationErrors | null => {
    const message = validatePaymentAmount(control.value, outstanding);
    return message ? { message } : null;
  };
}

export interface PaymentFormValue {
  amount: number | null;
  method: SelectablePaymentMethod;
  /** Thời điểm thu người dùng chọn; null/undefined nghĩa là để hệ thống lấy lúc bấm lưu. */
  paidAt: Date | null;
  note: string;
}

/** Dựng request: ghi chú trống thì bỏ qua, thời điểm không chọn thì để backend lấy "bây giờ". */
export function buildPaymentRequest(value: PaymentFormValue): RecordPaymentRequest {
  const request: RecordPaymentRequest = {
    amount: value.amount ?? 0,
    method: value.method,
  };
  if (value.paidAt) request.paidAt = value.paidAt.toISOString();
  const note = value.note.trim();
  if (note !== '') request.note = note.slice(0, MAX_PAYMENT_NOTE_LENGTH);
  return request;
}
