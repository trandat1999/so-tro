import { Tenant } from './tenant.models';
import {
  ID_NUMBER_PATTERN,
  TenantFormValue,
  buildTenantRequest,
  resolveIdNumber,
  tenantToFormValue,
} from './tenant-request';

function formValue(overrides: Partial<TenantFormValue> = {}): TenantFormValue {
  return {
    fullName: 'Nguyễn Văn A',
    phone: '0912345678',
    idNumber: '',
    clearIdNumber: false,
    idNumberBasisConfirmed: false,
    hometown: 'Bắc Giang',
    birthYear: 1995,
    note: '',
    ...overrides,
  };
}

describe('resolveIdNumber (CCCD khi sửa khách)', () => {
  it('sends null when left blank so the backend keeps the stored CCCD', () => {
    expect(resolveIdNumber({ idNumber: '', clearIdNumber: false })).toBeNull();
    expect(resolveIdNumber({ idNumber: '   ', clearIdNumber: false })).toBeNull();
  });

  it('sends the new number when typed, without spaces', () => {
    expect(resolveIdNumber({ idNumber: '001 095 123 456', clearIdNumber: false })).toBe(
      '001095123456',
    );
  });

  it('sends an empty string only when the user chose to delete the stored CCCD', () => {
    expect(resolveIdNumber({ idNumber: '', clearIdNumber: true })).toBe('');
  });

  it('delete wins over a typed number so the two never conflict', () => {
    expect(resolveIdNumber({ idNumber: '001095123456', clearIdNumber: true })).toBe('');
  });
});

describe('ID_NUMBER_PATTERN', () => {
  it('accepts exactly 9 or 12 digits', () => {
    expect(ID_NUMBER_PATTERN.test('123456789')).toBe(true);
    expect(ID_NUMBER_PATTERN.test('001095123456')).toBe(true);
    expect(ID_NUMBER_PATTERN.test('12345678')).toBe(false);
    expect(ID_NUMBER_PATTERN.test('1234567890')).toBe(false);
    expect(ID_NUMBER_PATTERN.test('00109512345a')).toBe(false);
  });
});

describe('buildTenantRequest', () => {
  it('trims text, turns blank optional fields into null and keeps CCCD untouched when blank', () => {
    const request = buildTenantRequest(
      formValue({ fullName: '  Nguyễn Văn A ', hometown: ' ', note: '' }),
    );

    expect(request).toEqual({
      fullName: 'Nguyễn Văn A',
      phone: '0912345678',
      idNumber: null,
      idNumberBasisConfirmed: false,
      hometown: null,
      birthYear: 1995,
      note: null,
    });
  });

  it('includes a new CCCD for a new tenant', () => {
    expect(buildTenantRequest(formValue({ idNumber: '001095123456' })).idNumber).toBe(
      '001095123456',
    );
  });
});

describe('tenantToFormValue', () => {
  it('never prefills the CCCD because only the masked value is known', () => {
    const tenant: Tenant = {
      id: 1,
      fullName: 'Trần B',
      phone: null,
      idNumberMasked: '********7890',
      hometown: null,
      birthYear: null,
      note: null,
    };

    const value = tenantToFormValue(tenant);

    expect(value.idNumber).toBe('');
    expect(value.clearIdNumber).toBe(false);
    expect(value.phone).toBe('');
    expect(value.fullName).toBe('Trần B');
  });
});
