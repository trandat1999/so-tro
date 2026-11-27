import { InvoiceLineType, InvoiceStatus } from '../invoices/invoice.models';
import { PaymentMethod } from '../payments/payment.models';

export interface PublicInvoiceLine {
  type: InvoiceLineType;
  description: string;
  quantity: number;
  unitPrice: number;
  amount: number;
}

export interface PublicInvoicePayment {
  /** Thời điểm UTC dạng ISO-8601. */
  paidAt: string;
  method: PaymentMethod;
  amount: number;
}

export interface PublicInvoiceBank {
  bankName: string | null;
  bankAccount: string | null;
  bankAccountName: string | null;
}

/** Hóa đơn công khai cho khách thuê. Backend không trả dữ liệu khách (CCCD, số điện thoại). */
export interface PublicInvoice {
  roomCode: string;
  propertyName: string;
  /** YYYY-MM */
  period: string;
  /** yyyy-MM-dd: ngày kết thúc kỳ tính tiền. */
  billedTo: string | null;
  dueDate: string | null;
  status: InvoiceStatus;
  totalAmount: number;
  paidAmount: number;
  outstandingAmount: number;
  lines: PublicInvoiceLine[];
  payments: PublicInvoicePayment[];
  bank: PublicInvoiceBank | null;
  transferContent: string | null;
  qrImageUrl: string | null;
  /** Công nợ đã chuyển sang hóa đơn kỳ sau (không thu ở hóa đơn này nữa). */
  carriedOver: boolean;
  carriedToPeriod: string | null;
}
