export type RoomStatus = 'EMPTY' | 'OCCUPIED' | 'MAINTENANCE';

export interface Room {
  id: number;
  propertyId: number;
  code: string;
  floor: number;
  area: number | null;
  basePrice: number | null;
  status: RoomStatus;
  note: string | null;
}

export interface RoomRequest {
  code: string;
  floor: number;
  area: number | null;
  basePrice: number | null;
  /** null = giữ nguyên trạng thái (dùng cho phòng đang ở, không được đổi tay). */
  status: RoomStatus | null;
  note: string | null;
}

export const ROOM_STATUS_LABELS: Record<RoomStatus, string> = {
  EMPTY: 'Trống',
  OCCUPIED: 'Đang ở',
  MAINTENANCE: 'Bảo trì',
};

/** Trạng thái chủ trọ được tự đặt; "Đang ở" chỉ do hợp đồng quyết định (giai đoạn 4). */
export const SELECTABLE_ROOM_STATUSES: RoomStatus[] = ['EMPTY', 'MAINTENANCE'];
