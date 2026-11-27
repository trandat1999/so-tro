import { toApiError } from '../../core/api/api-error';
import { formatPeriod } from '../../shared/date/period';
import { GenerateInvoicesResult } from './invoice.models';

/** Mã lỗi backend khi có phòng chưa chốt điện nước và chưa cho phép tạo tạm. */
export const MISSING_METERS_CODE = 'MISSING_METER_READINGS';

export interface ResultSection {
  /** warning: cần chú ý (hóa đơn tạm); info: bỏ qua có lý do. */
  tone: 'warning' | 'info';
  title: string;
  items: string[];
}

export interface GenerateSummary {
  headline: string[];
  sections: ResultSection[];
}

/** Diễn giải kết quả sinh hóa đơn thành các dòng tiếng Việt dễ đọc cho chủ trọ. */
export function summarizeGenerate(result: GenerateInvoicesResult, period: string): GenerateSummary {
  const headline: string[] = [];
  if (result.created > 0) headline.push(`Đã tạo mới ${result.created} hóa đơn.`);
  if (result.updated > 0)
    headline.push(`Đã cập nhật ${result.updated} hóa đơn theo số liệu mới nhất.`);

  const sections: ResultSection[] = [];
  if (result.meterWarnings.length > 0) {
    sections.push({
      tone: 'warning',
      title: 'Hóa đơn tạm, chưa có dòng điện hoặc nước. Chốt số rồi bấm tạo lại để cập nhật:',
      items: result.meterWarnings,
    });
  }
  if (result.skippedPaid.length > 0) {
    sections.push({
      tone: 'info',
      title: 'Giữ nguyên vì đã thu tiền:',
      items: result.skippedPaid,
    });
  }
  if (result.skippedLaterPeriod.length > 0) {
    sections.push({
      tone: 'info',
      title: 'Không lập lại vì đã có hóa đơn kỳ sau:',
      items: result.skippedLaterPeriod,
    });
  }

  if (headline.length === 0 && sections.length === 0) {
    headline.push(
      `Không có hợp đồng nào cần lập hóa đơn trong ${formatPeriod(period).toLowerCase()}.`,
    );
  } else if (headline.length === 0) {
    headline.push('Không có hóa đơn nào được tạo mới hoặc cập nhật.');
  }
  return { headline, sections };
}

export interface MissingMeters {
  message: string;
  /** Mỗi phần tử là một dòng như "Phòng 103 chưa có chỉ số điện, nước". */
  rooms: string[];
}

/** Đọc lỗi 409 MISSING_METER_READINGS thành danh sách phòng thiếu chỉ số; null nếu là lỗi khác. */
export function extractMissingMeters(error: unknown): MissingMeters | null {
  const apiError = toApiError(error);
  if (apiError.code !== MISSING_METERS_CODE) return null;
  return {
    message: apiError.message,
    rooms: apiError.fieldErrors.map((fieldError) => fieldError.message),
  };
}
