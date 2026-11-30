import { Bank } from './bank.models';

export interface BankOption {
  /** Giá trị lưu vào `bankName`. */
  value: string;
  label: string;
}

export interface BankOptions {
  options: BankOption[];
  /** Tên ngân hàng hiện tại (sau khi chuẩn hóa), rỗng nếu chưa chọn. */
  current: string;
  /** Tên ngân hàng đang lưu nhưng không nằm trong danh sách hỗ trợ QR; null nếu không có. */
  legacy: string | null;
}

export const UNSUPPORTED_BANK_HINT =
  'Ngân hàng này chưa hỗ trợ mã QR tự động; hóa đơn vẫn hiện số tài khoản';

export function bankLabel(bank: Bank): string {
  return `${bank.fullName} (${bank.name})`;
}

/**
 * Tạo danh sách lựa chọn từ danh sách ngân hàng hỗ trợ. Tên đang lưu khớp một ngân hàng (không phân biệt
 * hoa thường) thì dùng tên chuẩn của danh sách; không khớp thì giữ lại thành lựa chọn "Khác (hiện tại): X"
 * để không mất dữ liệu cũ và để chủ trọ tự quyết định.
 */
export function buildBankOptions(banks: Bank[], currentBankName: string | null): BankOptions {
  const options = banks.map((bank) => ({ value: bank.name, label: bankLabel(bank) }));
  const wanted = (currentBankName ?? '').trim();
  if (wanted === '') return { options, current: '', legacy: null };

  const match = banks.find((bank) => bank.name.toLowerCase() === wanted.toLowerCase());
  if (match) return { options, current: match.name, legacy: null };

  return {
    options: [{ value: wanted, label: `Khác (hiện tại): ${wanted}` }, ...options],
    current: wanted,
    legacy: wanted,
  };
}

/** Bỏ dấu tiếng Việt và hoa thường, để gõ "ngoai thuong" vẫn tìm ra "Ngoại thương". */
export function normalizeForSearch(text: string): string {
  return text
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
    .toLowerCase();
}

export function bankMatchesSearch(input: string, label: string): boolean {
  return normalizeForSearch(label).includes(normalizeForSearch(input.trim()));
}
