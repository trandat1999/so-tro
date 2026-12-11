export interface Tenant {
  id: number;
  fullName: string;
  phone: string | null;
  /** CCCD đã che (ví dụ "********7890"); backend không bao giờ trả số đầy đủ. */
  idNumberMasked: string | null;
  hometown: string | null;
  birthYear: number | null;
  note: string | null;
}

/**
 * Body tạo/sửa khách. idNumber:
 * - null: giữ nguyên CCCD đã lưu (khi sửa) hoặc không có CCCD (khi tạo)
 * - "": xóa CCCD đã lưu
 * - chuỗi số: CCCD mới
 */
export interface TenantRequest {
  fullName: string;
  phone: string | null;
  idNumber: string | null;
  /** Bắt buộc true khi gửi số CCCD mới. */
  idNumberBasisConfirmed: boolean;
  hometown: string | null;
  birthYear: number | null;
  note: string | null;
}

/** Thông tin tối thiểu của khách để hiển thị/chọn trong hợp đồng. */
export interface TenantSummary {
  id: number;
  fullName: string;
  phone: string | null;
}
