import { daysBetween, todayIso } from '../../shared/date/dates';
import { DashboardSummary } from './dashboard.models';

/** Thẻ số lượng phòng trên Tổng quan. `tone` quyết định màu viền/chữ (luôn kèm nhãn chữ). */
export interface CountCard {
  key: 'empty' | 'occupied' | 'maintenance' | 'debt';
  label: string;
  value: number;
  tone: 'green' | 'blue' | 'orange' | 'red';
}

export interface MoneyCard {
  key: 'billed' | 'paid' | 'outstanding';
  label: string;
  value: number;
  tone: 'default' | 'green' | 'red';
}

export interface ExpiringRow {
  contractId: number;
  roomId: number;
  roomCode: string;
  tenantName: string;
  plannedEndDate: string;
  daysLeft: number;
  daysLabel: string;
  rentPrice: number;
}

export interface DashboardView {
  counts: CountCard[];
  money: MoneyCard[];
  debtRooms: DashboardSummary['debtRooms'];
  expiring: ExpiringRow[];
}

/** "hôm nay", "ngày mai", "còn 12 ngày", "quá hạn 3 ngày". */
export function daysLeftLabel(daysLeft: number): string {
  if (daysLeft < 0) return `quá hạn ${-daysLeft} ngày`;
  if (daysLeft === 0) return 'hôm nay';
  if (daysLeft === 1) return 'ngày mai';
  return `còn ${daysLeft} ngày`;
}

/**
 * Chuyển phản hồi của backend thành dữ liệu hiển thị: 4 thẻ phòng (trống, đang ở, bảo trì, đang nợ),
 * 3 thẻ tiền, danh sách phòng nợ giữ nguyên thứ tự backend trả về (đã sắp nợ nhiều nhất trước),
 * và hợp đồng sắp hết hạn kèm số ngày còn lại tính theo giờ Việt Nam.
 * Thiếu trường nào thì coi như 0 hoặc rỗng để một phản hồi thiếu không làm hỏng cả trang.
 */
export function buildDashboardView(
  summary: DashboardSummary,
  today: string = todayIso(),
): DashboardView {
  const rooms = summary.rooms ?? { empty: 0, occupied: 0, maintenance: 0 };
  const debtRooms = summary.debtRooms ?? [];
  return {
    counts: [
      { key: 'empty', label: 'Phòng trống', value: rooms.empty ?? 0, tone: 'green' },
      { key: 'occupied', label: 'Đang ở', value: rooms.occupied ?? 0, tone: 'blue' },
      { key: 'maintenance', label: 'Bảo trì', value: rooms.maintenance ?? 0, tone: 'orange' },
      { key: 'debt', label: 'Phòng đang nợ', value: debtRooms.length, tone: 'red' },
    ],
    money: [
      { key: 'billed', label: 'Phải thu', value: summary.billedTotal ?? 0, tone: 'default' },
      { key: 'paid', label: 'Đã thu', value: summary.paidTotal ?? 0, tone: 'green' },
      { key: 'outstanding', label: 'Còn nợ', value: summary.outstandingTotal ?? 0, tone: 'red' },
    ],
    debtRooms,
    expiring: (summary.expiringContracts ?? []).map((contract) => {
      const daysLeft = daysBetween(today, contract.plannedEndDate);
      return {
        contractId: contract.contractId,
        roomId: contract.roomId,
        roomCode: contract.roomCode,
        tenantName: contract.representativeName ?? 'Chưa có người đại diện',
        plannedEndDate: contract.plannedEndDate,
        daysLeft,
        daysLabel: daysLeftLabel(daysLeft),
        rentPrice: contract.rentPrice,
      };
    }),
  };
}
