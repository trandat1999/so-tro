export type InvoiceStatus = 'UNPAID' | 'PARTIAL' | 'PAID';

export const INVOICE_STATUS_LABELS: Record<InvoiceStatus, string> = {
  UNPAID: 'Chưa thu',
  PARTIAL: 'Thu một phần',
  PAID: 'Đã thu đủ',
};

/** Màu thẻ trạng thái (tên màu preset của ng-zorro); luôn kèm chữ để không chỉ dựa vào màu. */
export const INVOICE_STATUS_COLORS: Record<InvoiceStatus, string> = {
  UNPAID: 'red',
  PARTIAL: 'orange',
  PAID: 'green',
};

export type InvoiceLineType = 'RENT' | 'ELECTRIC' | 'WATER' | 'FIXED' | 'PER_PERSON' | 'DEBT';

export const INVOICE_LINE_TYPE_LABELS: Record<InvoiceLineType, string> = {
  RENT: 'Tiền phòng',
  ELECTRIC: 'Điện',
  WATER: 'Nước',
  FIXED: 'Phí cố định',
  PER_PERSON: 'Theo người',
  DEBT: 'Công nợ kỳ trước',
};

/** Một dòng trong danh sách hóa đơn. Số tiền là VND nguyên. */
export interface InvoiceSummary {
  id: number;
  contractId: number;
  roomId: number;
  roomCode: string;
  /** YYYY-MM */
  period: string;
  totalAmount: number;
  paidAmount: number;
  outstanding: number;
  status: InvoiceStatus;
  /** yyyy-MM-dd */
  dueDate: string | null;
  /** Nợ chưa thu đã chuyển sang hóa đơn kỳ sau (false với hóa đơn đã thu đủ). Bản API cũ có thể thiếu trường này. */
  carriedOver?: boolean;
  carriedToPeriod?: string | null;
}

export interface InvoiceLine {
  type: InvoiceLineType;
  description: string;
  unit: string | null;
  quantity: number;
  unitPrice: number;
  amount: number;
}

export interface InvoiceDetail {
  id: number;
  contractId: number;
  roomId: number;
  roomCode: string;
  period: string;
  totalAmount: number;
  paidAmount: number;
  outstanding: number;
  status: InvoiceStatus;
  dueDate: string | null;
  /** Ngày kết thúc kỳ: cuối tháng, hoặc ngày trả phòng. */
  billedTo: string | null;
  publicToken: string | null;
  /** Công nợ đã chuyển sang hóa đơn kỳ sau: hóa đơn này không thu thêm được. */
  carriedOver: boolean;
  /** Kỳ (YYYY-MM) của hóa đơn nhận khoản nợ; null nếu chưa chuyển. */
  carriedToPeriod: string | null;
  lines: InvoiceLine[];
}

export interface GenerateInvoicesRequest {
  propertyId: number;
  period: string;
  allowMissingMeters: boolean;
}

export interface GenerateInvoicesResult {
  created: number;
  updated: number;
  skippedPaid: string[];
  skippedLaterPeriod: string[];
  meterWarnings: string[];
}

/** Công nợ của một phòng: số còn thiếu của hóa đơn mới nhất (đã gồm nợ các kỳ trước). */
export interface RoomDebt {
  roomId: number;
  roomCode: string;
  debt: number;
  unpaidInvoices: number;
}

/** Lọc theo trạng thái; ALL = không lọc, OPEN = chưa thu đủ (UNPAID + PARTIAL, gửi openOnly=true). */
export type InvoiceStatusFilter = InvoiceStatus | 'ALL' | 'OPEN';

export const INVOICE_STATUS_FILTERS: { value: InvoiceStatusFilter; label: string }[] = [
  { value: 'ALL', label: 'Tất cả' },
  { value: 'OPEN', label: 'Chưa thu đủ' },
  { value: 'UNPAID', label: INVOICE_STATUS_LABELS.UNPAID },
  { value: 'PARTIAL', label: INVOICE_STATUS_LABELS.PARTIAL },
  { value: 'PAID', label: INVOICE_STATUS_LABELS.PAID },
];

export const INVOICE_PAGE_SIZE = 20;
