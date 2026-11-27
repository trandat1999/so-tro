/** Phòng đang nợ trong tổng quan (giống RoomDebt của trang Công nợ). */
export interface DashboardDebtRoom {
  roomId: number;
  roomCode: string;
  debt: number;
  unpaidInvoices: number;
}

export interface DashboardExpiringContract {
  contractId: number;
  roomId: number;
  roomCode: string;
  representativeName: string | null;
  /** yyyy-MM-dd */
  plannedEndDate: string;
  rentPrice: number;
}

/** Phản hồi của GET /dashboard/summary?propertyId=&period=. Số tiền là VND nguyên. */
export interface DashboardSummary {
  /** YYYY-MM */
  period: string;
  rooms: { empty: number; occupied: number; maintenance: number };
  billedTotal: number;
  paidTotal: number;
  outstandingTotal: number;
  debtRooms: DashboardDebtRoom[];
  expiringContracts: DashboardExpiringContract[];
}
