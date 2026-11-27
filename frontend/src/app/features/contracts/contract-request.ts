import { toIsoDate } from '../../shared/date/dates';
import { TenantSummary } from '../tenants/tenant.models';
import {
  Contract,
  CreateContractRequest,
  MAX_TENANTS_PER_CONTRACT,
  UpdateContractRequest,
} from './contract.models';

/** Giá trị của form hợp đồng (tạo hoặc sửa). */
export interface ContractFormValue {
  startDate: Date | null;
  rentPrice: number | null;
  deposit: number | null;
  billingDay: number | null;
  tenants: TenantSummary[];
  representativeId: number | null;
}

/**
 * Kiểm tra danh sách khách như backend: 1..10 người và người đại diện phải thuộc danh sách.
 * Trả về thông báo lỗi tiếng Việt hoặc null nếu hợp lệ.
 */
export function validateContractTenants(
  tenants: TenantSummary[],
  representativeId: number | null,
): string | null {
  if (tenants.length === 0) return 'Vui lòng chọn ít nhất một khách thuê';
  if (tenants.length > MAX_TENANTS_PER_CONTRACT) {
    return `Một hợp đồng tối đa ${MAX_TENANTS_PER_CONTRACT} người`;
  }
  if (representativeId === null || !tenants.some((tenant) => tenant.id === representativeId)) {
    return 'Vui lòng chọn người đại diện trong số khách đã chọn';
  }
  return null;
}

/** Tiền cọc bỏ trống được hiểu là 0 (không đặt cọc). */
function sharedFields(value: ContractFormValue): UpdateContractRequest {
  return {
    rentPrice: value.rentPrice ?? 0,
    deposit: value.deposit ?? 0,
    billingDay: value.billingDay ?? 1,
    tenantIds: value.tenants.map((tenant) => tenant.id),
    representativeTenantId: value.representativeId ?? 0,
  };
}

export function buildCreateContractRequest(
  roomId: number,
  value: ContractFormValue,
): CreateContractRequest {
  if (!value.startDate) throw new Error('Thiếu ngày bắt đầu');
  return { roomId, startDate: toIsoDate(value.startDate), ...sharedFields(value) };
}

/** Sửa hợp đồng không đổi phòng và ngày bắt đầu nên body không có hai trường này. */
export function buildUpdateContractRequest(value: ContractFormValue): UpdateContractRequest {
  return sharedFields(value);
}

/** Dựng lại danh sách khách đã chọn từ hợp đồng có sẵn (dùng khi sửa). */
export function contractToTenantSummaries(contract: Contract): {
  tenants: TenantSummary[];
  representativeId: number | null;
} {
  return {
    tenants: contract.tenants.map((t) => ({
      id: t.tenantId,
      fullName: t.fullName,
      phone: t.phone,
    })),
    representativeId: contract.tenants.find((t) => t.representative)?.tenantId ?? null,
  };
}
