import { RoomStatus } from '../rooms/room.models';

export type MeterServiceType = 'ELECTRIC' | 'WATER';

/** Một ô của bảng chốt: một dịch vụ điện/nước của một phòng. */
export interface MeterSheetItem {
  serviceId: number;
  serviceName: string;
  serviceType: MeterServiceType;
  unit: string | null;
  /** Chỉ số đầu kỳ: tự lấy từ kỳ trước, hoặc đã lưu cùng kỳ này. null = chưa có, phải nhập. */
  previousValue: number | null;
  previousAutoFilled: boolean;
  currentValue: number | null;
  replaced: boolean;
  oldMeterFinalValue: number | null;
  newMeterStartValue: number | null;
  consumption: number | null;
  saved: boolean;
}

export interface MeterSheetRow {
  roomId: number;
  roomCode: string;
  floor: number;
  roomStatus: RoomStatus;
  items: MeterSheetItem[];
}

export interface MeterSheet {
  period: string;
  rows: MeterSheetRow[];
}

export interface MeterBulkItem {
  roomId: number;
  serviceId: number;
  currentValue: number;
  /** Chỉ gửi khi phòng chưa có chỉ số kỳ trước (khách mới vào). */
  previousValue?: number;
  meterReplaced?: boolean;
  oldMeterFinalValue?: number;
  newMeterStartValue?: number;
}

export interface MeterBulkRequest {
  propertyId: number;
  period: string;
  confirmWarnings: boolean;
  items: MeterBulkItem[];
}

/** Cảnh báo tiêu thụ bất thường: backend trả HTTP 409 kèm danh sách này và chưa lưu gì. */
export interface MeterWarning {
  roomId: number;
  roomCode: string;
  serviceId: number;
  serviceName: string;
  consumption: number;
  recentAverage: number;
  message: string;
}

export interface MeterBulkResponse {
  savedCount: number;
  warnings: MeterWarning[];
}

export const MAX_BULK_ITEMS = 500;
