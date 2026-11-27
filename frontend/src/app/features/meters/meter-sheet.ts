import { FieldError } from '../../core/api/api-error';
import {
  MeterBulkItem,
  MeterBulkRequest,
  MeterSheet,
  MeterSheetItem,
  MeterSheetRow,
  MeterServiceType,
} from './meter.models';
import { RoomStatus } from '../rooms/room.models';

/**
 * Logic thuần của bảng chốt điện nước (không phụ thuộc Angular) để dễ kiểm thử:
 * dựng dòng nhập từ dữ liệu backend, kiểm tra từng ô giống backend, dựng request, đi giữa các ô.
 * Mọi ô nhập là chuỗi (đúng thứ người dùng gõ); chỉ đổi sang số khi kiểm tra hoặc gửi đi.
 */

/** Ô lỗi: khóa là ô nhập bị lỗi, "cell" là lỗi chung của cả ô dịch vụ. */
export type CellField = 'previous' | 'current' | 'oldFinal' | 'newStart' | 'cell';
export type CellErrors = Partial<Record<CellField, string>>;

export interface MeterCell {
  /** `${roomId}:${serviceId}`, cũng là khóa để chuyển ô bằng phím Enter. */
  key: string;
  roomId: number;
  serviceId: number;
  serviceName: string;
  serviceType: MeterServiceType;
  unit: string;
  /** Chỉ số đầu kỳ dạng chuỗi; chỉ sửa được khi `previousEditable`. */
  previous: string;
  /** Chưa có chỉ số kỳ trước: chủ trọ phải nhập chỉ số đầu của đồng hồ. */
  previousEditable: boolean;
  /** Chỉ số đầu lấy tự động từ kỳ trước: không gửi lên, backend tự lấy. */
  previousAutoFilled: boolean;
  current: string;
  replaced: boolean;
  oldFinal: string;
  newStart: string;
  saved: boolean;
  /** Ảnh chụp giá trị lúc tải; ô khác ảnh chụp là ô đã sửa và cần lưu. */
  baseline: string;
}

export interface MeterRow {
  roomId: number;
  roomCode: string;
  floor: number;
  roomStatus: RoomStatus;
  cells: MeterCell[];
}

const DECIMAL_PATTERN = /^\d{1,10}([.,]\d{1,2})?$/;

/** Số thập phân đưa vào ô nhập: dấu phẩy kiểu Việt Nam, bỏ số 0 thừa (12.50 -> "12,5"). */
export function toInputText(value: number | null | undefined): string {
  return value === null || value === undefined ? '' : String(value).replace('.', ',');
}

/**
 * Đọc chuỗi người dùng gõ: chấp nhận cả dấu phẩy và dấu chấm làm dấu thập phân (bàn phím điện thoại
 * Việt Nam hiện dấu phẩy), tối đa 2 chữ số lẻ như backend. Rỗng trả về null, sai định dạng trả về NaN.
 */
export function parseReading(text: string): number | null {
  const trimmed = text.trim();
  if (trimmed === '') return null;
  if (!DECIMAL_PATTERN.test(trimmed)) return Number.NaN;
  return Number(trimmed.replace(',', '.'));
}

/** Hiển thị chỉ số chỉ đọc theo kiểu Việt Nam: 1.234,5 */
export function formatReading(value: number | string | null | undefined): string {
  if (value === null || value === undefined || value === '') return '';
  const amount = typeof value === 'number' ? value : parseReading(value);
  if (amount === null || Number.isNaN(amount)) return String(value);
  return new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 2 }).format(amount);
}

export function cellKey(roomId: number, serviceId: number): string {
  return `${roomId}:${serviceId}`;
}

function snapshot(
  cell: Pick<MeterCell, 'previous' | 'current' | 'replaced' | 'oldFinal' | 'newStart'>,
): string {
  return [cell.previous, cell.current, cell.replaced ? '1' : '0', cell.oldFinal, cell.newStart]
    .map((part) => part.trim())
    .join('|');
}

function buildCell(roomId: number, item: MeterSheetItem): MeterCell {
  const cell: Omit<MeterCell, 'baseline'> = {
    key: cellKey(roomId, item.serviceId),
    roomId,
    serviceId: item.serviceId,
    serviceName: item.serviceName,
    serviceType: item.serviceType,
    unit: item.unit ?? '',
    previous: toInputText(item.previousValue),
    previousEditable: item.previousValue === null,
    previousAutoFilled: item.previousAutoFilled,
    current: toInputText(item.currentValue),
    replaced: item.replaced,
    oldFinal: toInputText(item.oldMeterFinalValue),
    newStart: toInputText(item.newMeterStartValue),
    saved: item.saved,
  };
  return { ...cell, baseline: snapshot(cell) };
}

function compareRows(a: MeterSheetRow, b: MeterSheetRow): number {
  return a.floor - b.floor || a.roomCode.localeCompare(b.roomCode, 'vi', { numeric: true });
}

/** Một dòng cho mỗi phòng, xếp theo tầng rồi theo mã phòng (101 trước 102, 2 trước 10). */
export function buildRows(sheet: MeterSheet): MeterRow[] {
  return [...sheet.rows].sort(compareRows).map((row) => ({
    roomId: row.roomId,
    roomCode: row.roomCode,
    floor: row.floor,
    roomStatus: row.roomStatus,
    cells: row.items.map((item) => buildCell(row.roomId, item)),
  }));
}

/** Ô đã có số hiện tại (dòng để trống được hiểu là chưa chốt, bỏ qua). */
export function isFilled(cell: MeterCell): boolean {
  return cell.current.trim() !== '';
}

export function isDirty(cell: MeterCell): boolean {
  return snapshot(cell) !== cell.baseline;
}

/** Ô sẽ được gửi khi bấm Lưu: có số hiện tại và khác với lúc tải. */
export function isPending(cell: MeterCell): boolean {
  return isFilled(cell) && isDirty(cell);
}

const INVALID_NUMBER = 'Số không hợp lệ (tối đa 2 chữ số lẻ)';

/**
 * Kiểm tra một ô giống backend (MeterValues): lỗi cứng, không cho lưu.
 * Ô để trống hoàn toàn thì không có lỗi. Tiêu thụ bất thường không phải lỗi, do backend cảnh báo khi lưu.
 */
export function validateCell(cell: MeterCell): CellErrors {
  const errors: CellErrors = {};
  const touched =
    isFilled(cell) || cell.replaced || cell.oldFinal.trim() !== '' || cell.newStart.trim() !== '';
  if (!touched) return errors;

  const previous = parseReading(cell.previous);
  const current = parseReading(cell.current);
  const oldFinal = parseReading(cell.oldFinal);
  const newStart = parseReading(cell.newStart);

  if (cell.previousEditable) {
    if (previous === null) errors.previous = 'Nhập chỉ số đầu của đồng hồ (phòng chưa có kỳ trước)';
    else if (Number.isNaN(previous)) errors.previous = INVALID_NUMBER;
  }
  if (current === null) errors.current = 'Vui lòng nhập chỉ số hiện tại';
  else if (Number.isNaN(current)) errors.current = INVALID_NUMBER;

  const previousOk = previous !== null && !Number.isNaN(previous);
  const currentOk = current !== null && !Number.isNaN(current);

  if (cell.replaced) {
    if (oldFinal === null) errors.oldFinal = 'Nhập chỉ số cuối của đồng hồ cũ';
    else if (Number.isNaN(oldFinal)) errors.oldFinal = INVALID_NUMBER;
    else if (previousOk && oldFinal < previous) {
      errors.oldFinal = 'Chỉ số cuối của đồng hồ cũ không được nhỏ hơn số cũ';
    }
    if (newStart === null) errors.newStart = 'Nhập chỉ số đầu của đồng hồ mới (thường là 0)';
    else if (Number.isNaN(newStart)) errors.newStart = INVALID_NUMBER;
    else if (currentOk && newStart > current) {
      errors.newStart = 'Chỉ số đầu của đồng hồ mới không được lớn hơn số hiện tại';
    }
  } else if (currentOk && previousOk && current < previous) {
    errors.current = 'Số mới nhỏ hơn số cũ. Nếu đã thay đồng hồ, hãy tích "Thay đồng hồ"';
  }
  return errors;
}

export function hasErrors(errors: CellErrors | undefined): boolean {
  return !!errors && Object.keys(errors).length > 0;
}

/** Lượng tiêu thụ của ô (làm tròn 2 số lẻ), null khi chưa đủ số liệu hoặc ô đang lỗi. */
export function cellConsumption(cell: MeterCell): number | null {
  if (!isFilled(cell) || hasErrors(validateCell(cell))) return null;
  const previous = parseReading(cell.previous);
  const current = parseReading(cell.current);
  if (previous === null || current === null) return null;
  let usage = current - previous;
  if (cell.replaced) {
    const oldFinal = parseReading(cell.oldFinal);
    const newStart = parseReading(cell.newStart);
    if (oldFinal === null || newStart === null) return null;
    usage = oldFinal - previous + (current - newStart);
  }
  return Math.round(usage * 100) / 100;
}

/** Gộp lỗi kiểm tra tại chỗ với lỗi do backend báo (lỗi backend ưu tiên vì là kết quả của lần lưu gần nhất). */
export function mergeErrors(local: CellErrors, server: CellErrors | undefined): CellErrors {
  return { ...local, ...server };
}

export interface BulkPayload {
  request: MeterBulkRequest;
  /** Khóa ô theo đúng thứ tự `items`, để đưa lỗi `items[i]` của backend về đúng ô. */
  keys: string[];
}

/**
 * Dựng request lưu cả bảng: chỉ gửi các ô đã nhập và đã sửa. Chỉ số đầu chỉ gửi khi không phải
 * số tự điền từ kỳ trước (backend tự lấy số kỳ trước, không tin số do client gửi).
 */
export function buildBulkPayload(
  propertyId: number,
  period: string,
  rows: MeterRow[],
  confirmWarnings: boolean,
): BulkPayload {
  const items: MeterBulkItem[] = [];
  const keys: string[] = [];
  for (const row of rows) {
    for (const cell of row.cells) {
      if (!isPending(cell)) continue;
      const item: MeterBulkItem = {
        roomId: cell.roomId,
        serviceId: cell.serviceId,
        currentValue: parseReading(cell.current) ?? 0,
      };
      const previous = parseReading(cell.previous);
      if (!cell.previousAutoFilled && previous !== null) item.previousValue = previous;
      if (cell.replaced) {
        item.meterReplaced = true;
        item.oldMeterFinalValue = parseReading(cell.oldFinal) ?? undefined;
        item.newMeterStartValue = parseReading(cell.newStart) ?? undefined;
      }
      items.push(item);
      keys.push(cell.key);
    }
  }
  return { request: { propertyId, period, confirmWarnings, items }, keys };
}

const SERVER_FIELD_MAP: Record<string, CellField> = {
  currentValue: 'current',
  previousValue: 'previous',
  oldMeterFinalValue: 'oldFinal',
  newMeterStartValue: 'newStart',
  meterReplaced: 'cell',
  roomId: 'cell',
  serviceId: 'cell',
};

export interface MappedServerErrors {
  byCell: Record<string, CellErrors>;
  /** Lỗi không gắn được vào ô nào (ví dụ "propertyId"): hiện thành thông báo chung. */
  general: string[];
}

/** Đưa lỗi `items[i].trường` của backend về đúng ô và đúng ô nhập. */
export function mapServerErrors(keys: string[], fieldErrors: FieldError[]): MappedServerErrors {
  const byCell: Record<string, CellErrors> = {};
  const general: string[] = [];
  for (const error of fieldErrors) {
    const match = /^items\[(\d+)\]\.(\w+)$/.exec(error.field);
    const key = match ? keys[Number(match[1])] : undefined;
    if (!match || key === undefined) {
      general.push(error.message);
      continue;
    }
    const field = SERVER_FIELD_MAP[match[2]] ?? 'cell';
    byCell[key] = { ...byCell[key], [field]: error.message };
  }
  return { byCell, general };
}

/**
 * Thứ tự nhảy ô khi bấm Enter: hết một dịch vụ (ví dụ điện) cho mọi phòng rồi mới sang dịch vụ kế
 * (nước). Như vậy chủ trọ đi một vòng đọc điện, rồi một vòng đọc nước.
 */
export function buildFocusOrder(rows: MeterRow[]): string[] {
  const serviceCount = Math.max(0, ...rows.map((row) => row.cells.length));
  const order: string[] = [];
  for (let s = 0; s < serviceCount; s++) {
    for (const row of rows) {
      const cell = row.cells[s];
      if (cell) order.push(cell.key);
    }
  }
  return order;
}

/** Ô kế tiếp sau `key`; null khi đã hết ô (khi đó đưa con trỏ về nút Lưu). */
export function nextCellKey(order: string[], key: string): string | null {
  const index = order.indexOf(key);
  return index >= 0 && index + 1 < order.length ? order[index + 1] : null;
}
