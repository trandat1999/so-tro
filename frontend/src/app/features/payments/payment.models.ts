/** DEPOSIT do hệ thống tự ghi khi kết thúc hợp đồng (trừ cọc vào hóa đơn cuối), chủ trọ không tự ghi hay xóa. */
export type PaymentMethod = 'CASH' | 'TRANSFER' | 'DEPOSIT';

export const PAYMENT_METHOD_LABELS: Record<PaymentMethod, string> = {
  CASH: 'Tiền mặt',
  TRANSFER: 'Chuyển khoản',
  DEPOSIT: 'Trừ cọc khi trả phòng',
};

/** Hình thức chủ trọ được chọn trong form thu tiền (không có DEPOSIT). */
export type SelectablePaymentMethod = Exclude<PaymentMethod, 'DEPOSIT'>;

export const SELECTABLE_PAYMENT_METHODS: { value: SelectablePaymentMethod; label: string }[] = [
  { value: 'CASH', label: PAYMENT_METHOD_LABELS.CASH },
  { value: 'TRANSFER', label: PAYMENT_METHOD_LABELS.TRANSFER },
];

export interface Payment {
  id: number;
  invoiceId: number;
  amount: number;
  method: PaymentMethod;
  /** Thời điểm UTC dạng ISO-8601. */
  paidAt: string;
  note: string | null;
}

export interface RecordPaymentRequest {
  amount: number;
  method: SelectablePaymentMethod;
  /** Bỏ trống để backend lấy thời điểm hiện tại. */
  paidAt?: string;
  note?: string;
}

export const MAX_PAYMENT_NOTE_LENGTH = 255;

/** Mã lỗi khi hóa đơn đã chuyển nợ sang hóa đơn kỳ sau: mọi thao tác thu tiền làm ở hóa đơn mới nhất. */
export const INVOICE_CARRIED_OVER_CODE = 'INVOICE_CARRIED_OVER';
