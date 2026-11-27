import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { TokenStorage } from '../../core/auth/token-storage';
import { provideAppUi } from '../../core/ui/ui.providers';
import { CurrentPropertyStore } from '../properties/current-property.store';
import { TenantsPage } from './tenants.page';

const LIST = {
  content: [
    {
      id: 1,
      fullName: 'Nguyễn Văn An',
      phone: '0911111111',
      idNumberMasked: '********7890',
      hometown: 'Bắc Giang',
      birthYear: 1995,
      note: null,
    },
  ],
  page: 0,
  size: 20,
  totalElements: 1,
  totalPages: 1,
};

describe('TenantsPage', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<TenantsPage>;
  let el: HTMLElement;
  let createObjectURL: ReturnType<typeof vi.fn>;
  let revokeObjectURL: ReturnType<typeof vi.fn>;

  beforeEach(async () => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        provideNzI18n(vi_VN),
        provideAppUi(),
      ],
    });
    TestBed.inject(TokenStorage).write({ accessToken: 'a', refreshToken: 'r' });
    backend = TestBed.inject(HttpTestingController);
    const store = TestBed.inject(CurrentPropertyStore);
    store.properties.set([
      {
        id: 7,
        name: 'Dãy A',
        address: null,
        bankName: null,
        bankAccount: null,
        bankAccountName: null,
      },
    ]);
    store.loaded.set(true);

    createObjectURL = vi.fn().mockReturnValue('blob:csv');
    revokeObjectURL = vi.fn();
    Object.defineProperty(URL, 'createObjectURL', { value: createObjectURL, configurable: true });
    Object.defineProperty(URL, 'revokeObjectURL', { value: revokeObjectURL, configurable: true });

    fixture = TestBed.createComponent(TenantsPage);
    el = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    backend.expectOne((r) => r.url === '/api/v1/tenants').flush(LIST);
    await fixture.whenStable();
    fixture.detectChanges();
  });

  afterEach(() => {
    localStorage.clear();
    delete (URL as unknown as Record<string, unknown>)['createObjectURL'];
    delete (URL as unknown as Record<string, unknown>)['revokeObjectURL'];
  });

  function exportButton(): HTMLButtonElement {
    return [...el.querySelectorAll('button')].find((b) =>
      b.textContent?.includes('Xuất khai báo tạm trú'),
    )!;
  }

  it('lists tenants with the masked ID number never shown in full, and a note about Excel', () => {
    const text = el.textContent ?? '';
    expect(text).toContain('Nguyễn Văn An');
    expect(text).not.toContain('7890');
    expect(text).toContain('File mở bằng Excel (chọn UTF-8 nếu cần)');
    expect(exportButton()).toBeTruthy();
  });

  it('downloads the CSV for the chosen property using the file name from Content-Disposition', async () => {
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (
      this: HTMLAnchorElement,
    ) {
      expect(this.download).toBe('khach-thue-day-a.csv');
    });

    exportButton().click();
    const req = backend.expectOne((r) => r.url === '/api/v1/tenants/export');
    expect(req.request.params.get('propertyId')).toBe('7');
    expect(req.request.params.get('delimiter')).toBe(';');
    expect(req.request.responseType).toBe('blob');
    req.flush(new Blob(['\uFEFFHọ tên;SĐT\r\n'], { type: 'text/csv' }), {
      headers: { 'Content-Disposition': 'attachment; filename="khach-thue-day-a.csv"' },
    });

    await vi.waitFor(() => expect(click).toHaveBeenCalledTimes(1));
    expect(createObjectURL).toHaveBeenCalledTimes(1);
    expect(createObjectURL.mock.calls[0][0]).toBeInstanceOf(Blob);
    click.mockRestore();
  });

  it('falls back to a default file name when the header is missing', async () => {
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (
      this: HTMLAnchorElement,
    ) {
      expect(this.download).toBe('khach-thue-tam-tru.csv');
    });

    exportButton().click();
    backend
      .expectOne((r) => r.url === '/api/v1/tenants/export')
      .flush(new Blob(['x'], { type: 'text/csv' }));

    await vi.waitFor(() => expect(click).toHaveBeenCalledTimes(1));
    click.mockRestore();
  });

  it('shows the backend message and stays usable when the export fails', async () => {
    exportButton().click();
    backend
      .expectOne((r) => r.url === '/api/v1/tenants/export')
      .flush(
        new Blob([
          JSON.stringify({
            code: 'PROPERTY_NOT_FOUND',
            message: 'Không tìm thấy cơ sở',
            fieldErrors: [],
          }),
        ]),
        {
          status: 404,
          statusText: 'Not Found',
        },
      );
    await fixture.whenStable();
    await new Promise((resolve) => setTimeout(resolve));
    fixture.detectChanges();

    expect(createObjectURL).not.toHaveBeenCalled();
    expect(document.body.textContent).toContain('Không tìm thấy cơ sở');
    expect(exportButton().disabled).toBe(false);
  });
});
