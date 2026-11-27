import { Settlement } from './contract.models';

/** Cách hiển thị số tiền hoàn lại trên màn hình trả phòng. */
export interface RefundDisplay {
  /** Nhãn tiếng Việt cho dòng kết quả cuối. */
  label: string;
  /** Luôn là số không âm để hiển thị. */
  amount: number;
  /** true: khách còn phải trả thêm cho chủ trọ. */
  customerOwes: boolean;
}

/**
 * refundAmount dương/0: chủ trọ hoàn lại tiền cọc cho khách.
 * refundAmount âm: tiền cọc không đủ, khách còn phải trả thêm phần chênh lệch.
 */
export function describeRefund(settlement: Pick<Settlement, 'refundAmount'>): RefundDisplay {
  const refund = settlement.refundAmount;
  return refund < 0
    ? { label: 'Khách còn phải trả thêm', amount: -refund, customerOwes: true }
    : { label: 'Hoàn lại cho khách', amount: refund, customerOwes: false };
}

export const SETTLEMENT_NOTE = 'Chưa bao gồm tiền điện nước và công nợ kỳ trước.';
