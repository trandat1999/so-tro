export type ContractStatus = 'ACTIVE' | 'ENDED';

export const CONTRACT_STATUS_LABELS: Record<ContractStatus, string> = {
  ACTIVE: 'Đang hiệu lực',
  ENDED: 'Đã kết thúc',
};

export interface ContractTenant {
  tenantId: number;
  fullName: string;
  phone: string | null;
  representative: boolean;
}

export interface Contract {
  id: number;
  roomId: number;
  roomCode: string;
  status: ContractStatus;
  /** Định dạng yyyy-MM-dd. */
  startDate: string;
  endDate: string | null;
  /** Ngày dự kiến hết hạn (yyyy-MM-dd), không bắt buộc; dùng để nhắc hợp đồng sắp hết hạn. */
  plannedEndDate: string | null;
  rentPrice: number;
  deposit: number;
  billingDay: number;
  endedAt: string | null;
  /** Người đại diện đứng đầu danh sách. */
  tenants: ContractTenant[];
}

export interface CreateContractRequest {
  roomId: number;
  startDate: string;
  rentPrice: number;
  deposit: number;
  billingDay: number;
  /** yyyy-MM-dd, phải từ ngày bắt đầu trở đi; bỏ trống = không có ngày dự kiến. */
  plannedEndDate?: string;
  tenantIds: number[];
  representativeTenantId: number;
}

export type UpdateContractRequest = Omit<CreateContractRequest, 'roomId' | 'startDate'>;

export interface EndContractRequest {
  endDate: string;
  otherCharges: number;
}

/** Quyết toán xem trước khi trả phòng (chưa lưu). */
export interface Settlement {
  endDate: string;
  finalRent: number;
  deposit: number;
  otherCharges: number;
  /** Âm nghĩa là khách còn phải trả thêm. */
  refundAmount: number;
}

export const MAX_TENANTS_PER_CONTRACT = 10;
export const MIN_BILLING_DAY = 1;
export const MAX_BILLING_DAY = 28;
