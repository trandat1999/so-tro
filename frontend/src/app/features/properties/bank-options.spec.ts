import { Bank } from './bank.models';
import {
  UNSUPPORTED_BANK_HINT,
  bankLabel,
  bankMatchesSearch,
  buildBankOptions,
  normalizeForSearch,
} from './bank-options';

const BANKS: Bank[] = [
  { name: 'Vietcombank', fullName: 'Ngân hàng TMCP Ngoại thương Việt Nam' },
  { name: 'MB', fullName: 'Ngân hàng TMCP Quân đội' },
];

describe('bank options', () => {
  it('shows "fullName (name)" and stores the short name', () => {
    expect(bankLabel(BANKS[0])).toBe('Ngân hàng TMCP Ngoại thương Việt Nam (Vietcombank)');
    const result = buildBankOptions(BANKS, null);
    expect(result.options).toEqual([
      { value: 'Vietcombank', label: 'Ngân hàng TMCP Ngoại thương Việt Nam (Vietcombank)' },
      { value: 'MB', label: 'Ngân hàng TMCP Quân đội (MB)' },
    ]);
    expect(result.current).toBe('');
    expect(result.legacy).toBeNull();
  });

  it('selects a bank in the list, ignoring case and surrounding spaces, using the canonical name', () => {
    const result = buildBankOptions(BANKS, '  vietcombank ');
    expect(result.current).toBe('Vietcombank');
    expect(result.legacy).toBeNull();
    expect(result.options).toHaveLength(2);
  });

  it('keeps a bank that is not in the list as a visible "Khác (hiện tại)" option on top', () => {
    const result = buildBankOptions(BANKS, 'Ngân hàng Cũ');
    expect(result.legacy).toBe('Ngân hàng Cũ');
    expect(result.current).toBe('Ngân hàng Cũ');
    expect(result.options[0]).toEqual({
      value: 'Ngân hàng Cũ',
      label: 'Khác (hiện tại): Ngân hàng Cũ',
    });
    expect(result.options).toHaveLength(3);
    expect(UNSUPPORTED_BANK_HINT).toBe(
      'Ngân hàng này chưa hỗ trợ mã QR tự động; hóa đơn vẫn hiện số tài khoản',
    );
  });

  it('treats a blank saved bank as no selection', () => {
    expect(buildBankOptions(BANKS, '   ').legacy).toBeNull();
    expect(buildBankOptions([], 'ABC').options.map((o) => o.value)).toEqual(['ABC']);
  });

  it('searches without diacritics or case', () => {
    expect(normalizeForSearch('Ngoại thương Đông Á')).toBe('ngoai thuong dong a');
    expect(bankMatchesSearch('ngoai thuong', bankLabel(BANKS[0]))).toBe(true);
    expect(bankMatchesSearch('  mb', bankLabel(BANKS[1]))).toBe(true);
    expect(bankMatchesSearch('techcom', bankLabel(BANKS[1]))).toBe(false);
  });
});
