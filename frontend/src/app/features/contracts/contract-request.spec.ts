import { TenantSummary } from '../tenants/tenant.models';
import { Contract } from './contract.models';
import {
  ContractFormValue,
  buildCreateContractRequest,
  buildUpdateContractRequest,
  contractToTenantSummaries,
  validateContractTenants,
} from './contract-request';

const A: TenantSummary = { id: 1, fullName: 'An', phone: '0911111111' };
const B: TenantSummary = { id: 2, fullName: 'Bình', phone: null };

function formValue(overrides: Partial<ContractFormValue> = {}): ContractFormValue {
  return {
    startDate: new Date(2026, 10, 5),
    rentPrice: 1500000,
    deposit: 1500000,
    billingDay: 5,
    tenants: [A, B],
    representativeId: 2,
    ...overrides,
  };
}

describe('validateContractTenants', () => {
  it('requires at least one tenant', () => {
    expect(validateContractTenants([], null)).toBe('Vui lòng chọn ít nhất một khách thuê');
  });

  it('allows at most 10 tenants', () => {
    const many = Array.from({ length: 11 }, (_, i) => ({
      id: i + 1,
      fullName: `K${i}`,
      phone: null,
    }));
    expect(validateContractTenants(many, 1)).toBe('Một hợp đồng tối đa 10 người');
  });

  it('requires a representative who is among the chosen tenants', () => {
    expect(validateContractTenants([A, B], null)).toContain('người đại diện');
    expect(validateContractTenants([A, B], 99)).toContain('người đại diện');
  });

  it('accepts a valid selection', () => {
    expect(validateContractTenants([A, B], 2)).toBeNull();
    expect(validateContractTenants([A], 1)).toBeNull();
  });
});

describe('buildCreateContractRequest', () => {
  it('builds the body with an ISO local date and tenant ids in chosen order', () => {
    expect(buildCreateContractRequest(7, formValue())).toEqual({
      roomId: 7,
      startDate: '2026-11-05',
      rentPrice: 1500000,
      deposit: 1500000,
      billingDay: 5,
      tenantIds: [1, 2],
      representativeTenantId: 2,
    });
  });

  it('treats an empty deposit as 0 (no deposit)', () => {
    expect(buildCreateContractRequest(7, formValue({ deposit: null })).deposit).toBe(0);
  });

  it('does not shift the date across timezones (late-evening local time stays the same day)', () => {
    const lateEvening = new Date(2026, 0, 31, 23, 30);
    expect(buildCreateContractRequest(7, formValue({ startDate: lateEvening })).startDate).toBe(
      '2026-01-31',
    );
  });

  it('refuses to build without a start date', () => {
    expect(() => buildCreateContractRequest(7, formValue({ startDate: null }))).toThrow();
  });
});

describe('buildUpdateContractRequest', () => {
  it('omits room and start date because they cannot change', () => {
    const request = buildUpdateContractRequest(formValue());

    expect(request).toEqual({
      rentPrice: 1500000,
      deposit: 1500000,
      billingDay: 5,
      tenantIds: [1, 2],
      representativeTenantId: 2,
    });
    expect('roomId' in request).toBe(false);
    expect('startDate' in request).toBe(false);
  });
});

describe('contractToTenantSummaries', () => {
  it('restores the selection and the representative from an existing contract', () => {
    const contract = {
      tenants: [
        { tenantId: 2, fullName: 'Bình', phone: null, representative: true },
        { tenantId: 1, fullName: 'An', phone: '0911111111', representative: false },
      ],
    } as Contract;

    const { tenants, representativeId } = contractToTenantSummaries(contract);

    expect(tenants.map((t) => t.id)).toEqual([2, 1]);
    expect(representativeId).toBe(2);
  });
});
