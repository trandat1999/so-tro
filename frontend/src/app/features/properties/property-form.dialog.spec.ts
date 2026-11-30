import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { NZ_MODAL_DATA, NzModalRef } from 'ng-zorro-antd/modal';
import { TokenStorage } from '../../core/auth/token-storage';
import { provideAppUi } from '../../core/ui/ui.providers';
import { PropertyFormDialog } from './property-form.dialog';
import { Property } from './property.models';

const BANKS = [
  { name: 'Vietcombank', fullName: 'Ngân hàng TMCP Ngoại thương Việt Nam' },
  { name: 'MB', fullName: 'Ngân hàng TMCP Quân đội' },
];

function property(bankName: string | null): Property {
  return {
    id: 7,
    name: 'Dãy A',
    address: null,
    bankName,
    bankAccount: '0123456789',
    bankAccountName: 'NGUYEN THI LAN',
  };
}

describe('PropertyFormDialog bank picker', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<PropertyFormDialog>;
  let el: HTMLElement;
  const close = vi.fn();

  async function open(existing: Property | undefined, banksResponse: object | null = BANKS) {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideNzI18n(vi_VN),
        provideAppUi(),
        { provide: NZ_MODAL_DATA, useValue: { property: existing } },
        { provide: NzModalRef, useValue: { close } },
      ],
    });
    TestBed.inject(TokenStorage).write({ accessToken: 'a', refreshToken: 'r' });
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(PropertyFormDialog);
    el = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    const req = backend.expectOne('/api/v1/banks');
    if (banksResponse) {
      req.flush(banksResponse);
    } else {
      req.flush({}, { status: 500, statusText: 'Server Error' });
    }
    await fixture.whenStable();
    fixture.detectChanges();
  }

  beforeEach(() => {
    close.mockReset();
    localStorage.clear();
  });

  afterEach(() => localStorage.clear());

  const selected = () =>
    el.querySelector('nz-select .ant-select-selection-item')?.textContent?.trim() ?? '';
  const text = () => el.textContent?.replace(/\s+/g, ' ') ?? '';

  it('is a searchable select, not a free-text input', async () => {
    await open(undefined);
    const select = el.querySelector('nz-select');
    expect(select).not.toBeNull();
    expect(select?.classList.contains('ant-select-show-search')).toBe(true);
    expect(el.querySelector('input[formControlName="bankName"]')).toBeNull();
    expect(text()).not.toContain('chưa hỗ trợ mã QR');
  });

  it('shows the saved bank as "fullName (name)" without a warning when it is supported', async () => {
    await open(property('Vietcombank'));
    expect(selected()).toBe('Ngân hàng TMCP Ngoại thương Việt Nam (Vietcombank)');
    expect(text()).not.toContain('chưa hỗ trợ mã QR');
  });

  it('keeps an unsupported saved bank visible as "Khác (hiện tại)" with a hint', async () => {
    await open(property('Ngân hàng Cũ'));
    expect(selected()).toBe('Khác (hiện tại): Ngân hàng Cũ');
    expect(text()).toContain(
      'Ngân hàng này chưa hỗ trợ mã QR tự động; hóa đơn vẫn hiện số tài khoản',
    );
  });

  it('still saves the unsupported bank name unchanged, and stores the short name for supported ones', async () => {
    await open(property('Ngân hàng Cũ'));
    el.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    const req = backend.expectOne('/api/v1/properties/7');
    expect(req.request.body.bankName).toBe('Ngân hàng Cũ');
    req.flush({ ...property('Ngân hàng Cũ') });
    await fixture.whenStable();
    expect(close).toHaveBeenCalled();
  });

  it('normalizes the case of a saved bank name to the list name when saving', async () => {
    await open(property('vietcombank'));
    expect(selected()).toBe('Ngân hàng TMCP Ngoại thương Việt Nam (Vietcombank)');
    el.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    const req = backend.expectOne('/api/v1/properties/7');
    expect(req.request.body.bankName).toBe('Vietcombank');
    req.flush(property('Vietcombank'));
  });

  it('keeps the form usable and says so when the bank list cannot be loaded', async () => {
    await open(property('Techcombank'), null);
    expect(selected()).toBe('Khác (hiện tại): Techcombank');
    expect(text()).toContain('Không tải được danh sách ngân hàng');
    expect(text()).not.toContain('chưa hỗ trợ mã QR');
  });
});
