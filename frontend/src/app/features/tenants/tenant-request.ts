import { Tenant, TenantRequest } from './tenant.models';

/** Giá trị các ô của form khách (chuỗi như người dùng nhập). */
export interface TenantFormValue {
  fullName: string;
  phone: string;
  idNumber: string;
  /** Chỉ dùng khi sửa: người dùng chủ động muốn xóa CCCD đã lưu. */
  clearIdNumber: boolean;
  /** Chủ trọ xác nhận đã có đồng ý của khách hoặc căn cứ pháp luật. Không được tích sẵn. */
  idNumberBasisConfirmed: boolean;
  hometown: string;
  birthYear: number | null;
  note: string;
}

/** CCCD hợp lệ: đúng 9 chữ số (CMND cũ) hoặc 12 chữ số (CCCD). Cho phép gõ kèm khoảng trắng. */
export const ID_NUMBER_PATTERN = /^(\d{9}|\d{12})$/;

export function normalizeIdNumber(raw: string): string {
  return raw.replace(/\s+/g, '');
}

/**
 * Quyết định gửi gì cho `idNumber`, vì API không bao giờ trả số CCCD đầy đủ nên không thể gửi lại số cũ:
 * - chọn xóa -> "" (backend xóa CCCD)
 * - có nhập số mới -> số đó
 * - để trống -> null (backend giữ nguyên CCCD cũ)
 */
export function resolveIdNumber(
  value: Pick<TenantFormValue, 'idNumber' | 'clearIdNumber'>,
): string | null {
  if (value.clearIdNumber) return '';
  const typed = normalizeIdNumber(value.idNumber);
  return typed === '' ? null : typed;
}

export function buildTenantRequest(value: TenantFormValue): TenantRequest {
  return {
    fullName: value.fullName.trim(),
    phone: blankToNull(value.phone),
    idNumber: resolveIdNumber(value),
    idNumberBasisConfirmed: value.idNumberBasisConfirmed,
    hometown: blankToNull(value.hometown),
    birthYear: value.birthYear,
    note: blankToNull(value.note),
  };
}

/** Giá trị ban đầu của form: CCCD luôn để trống vì chỉ có bản đã che. */
export function tenantToFormValue(tenant?: Tenant): TenantFormValue {
  return {
    fullName: tenant?.fullName ?? '',
    phone: tenant?.phone ?? '',
    idNumber: '',
    clearIdNumber: false,
    idNumberBasisConfirmed: false,
    hometown: tenant?.hometown ?? '',
    birthYear: tenant?.birthYear ?? null,
    note: tenant?.note ?? '',
  };
}

function blankToNull(text: string): string | null {
  const trimmed = text.trim();
  return trimmed === '' ? null : trimmed;
}
