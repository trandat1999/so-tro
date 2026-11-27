import { formatPeriod } from '../date/period';
import { formatVnd } from '../money/vnd';
import { SharePayload } from './share';

export interface InvoiceShareInfo {
  roomCode: string;
  /** YYYY-MM */
  period: string;
  outstanding: number;
  carriedOver: boolean;
}

/**
 * Nội dung chia sẻ hóa đơn qua Zalo. Hóa đơn đã chuyển nợ sang kỳ sau thì không nhắc số "còn phải trả"
 * để khách không chuyển nhầm vào hóa đơn cũ.
 */
export function invoiceSharePayload(info: InvoiceShareInfo, url: string): SharePayload {
  const base = `Hóa đơn tiền trọ phòng ${info.roomCode} - ${formatPeriod(info.period)}.`;
  const owe =
    info.carriedOver || info.outstanding <= 0
      ? ''
      : ` Còn phải trả: ${formatVnd(info.outstanding)}.`;
  return { title: `Hóa đơn tiền trọ phòng ${info.roomCode}`, text: base + owe, url };
}
