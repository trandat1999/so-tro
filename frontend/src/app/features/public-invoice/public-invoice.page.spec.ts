import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { provideAppUi } from '../../core/ui/ui.providers';
import { PublicInvoicePage, safeQrUrl } from './public-invoice.page';

const URL = '/api/v1/public/invoices/tok-123';

const INVOICE = {
  roomCode: '101',
  propertyName: 'Dãy A',
  period: '2026-11',
  billedTo: '2026-11-30',
  dueDate: '2026-12-05',
  status: 'PARTIAL',
  totalAmount: 2437500,
  paidAmount: 1000000,
  outstandingAmount: 1437500,
  lines: [
    {
      type: 'RENT',
      description: 'Tiền phòng tháng 11/2026',
      quantity: 1,
      unitPrice: 1500000,
      amount: 1500000,
    },
    { type: 'ELECTRIC', description: 'Tiền điện', quantity: 125, unitPrice: 3500, amount: 437500 },
    {
      type: 'DEBT',
      description: 'Công nợ kỳ trước',
      quantity: 1,
      unitPrice: 500000,
      amount: 500000,
    },
  ],
  payments: [{ paidAt: '2026-11-27T11:30:00Z', method: 'TRANSFER', amount: 1000000 }],
  bank: { bankName: 'Vietcombank', bankAccount: '0123456789', bankAccountName: 'NGUYEN VAN A' },
  transferContent: 'TIEN TRO P101 T11-2026',
  qrImageUrl: 'https://img.vietqr.io/image/VCB-0123456789-compact2.png?amount=1437500',
  carriedOver: false,
  carriedToPeriod: null,
};

describe('PublicInvoicePage', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<PublicInvoicePage>;

  afterEach(() => {
    delete (navigator as unknown as Record<string, unknown>)['clipboard'];
    delete (navigator as unknown as Record<string, unknown>)['share'];
  });

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        provideNzI18n(vi_VN),
        provideAppUi(),
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { paramMap: new Map([['token', 'tok-123']]) } },
        },
      ],
    });
    backend = TestBed.inject(HttpTestingController);
  });

  async function render(
    respond: (req: ReturnType<HttpTestingController['expectOne']>) => void,
  ): Promise<HTMLElement> {
    fixture = TestBed.createComponent(PublicInvoicePage);
    fixture.detectChanges();
    respond(backend.expectOne(URL));
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  const ok = (body: object) => (req: ReturnType<HttpTestingController['expectOne']>) =>
    req.flush(body);

  function text(el: HTMLElement): string {
    return el.textContent?.replace(/\s+/g, ' ') ?? '';
  }

  it('shows a loading skeleton before the invoice arrives', () => {
    fixture = TestBed.createComponent(PublicInvoicePage);
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('.skeleton')).not.toBeNull();
    backend.expectOne(URL);
  });

  it('shows room, period, dates, lines with Vietnamese labels, totals and payments', async () => {
    const el = await render(ok(INVOICE));
    const content = text(el);

    expect(content).toContain('Phòng 101');
    expect(content).toContain('Dãy A');
    expect(content).toContain('Thu một phần');
    expect(content).toContain('Kỳ tính tiềnTháng 11/2026');
    expect(content).toContain('Tính đến ngày30/11/2026');
    expect(content).toContain('Hạn thanh toán05/12/2026');
    const types = [...el.querySelectorAll('.line-type')].map((e) => e.textContent?.trim());
    expect(types).toEqual(['Tiền phòng', 'Điện', 'Công nợ kỳ trước']);
    expect(content).toContain('Tổng tiền2.437.500đ');
    expect(content).toContain('Đã thanh toán1.000.000đ');
    expect(content).toContain('Còn phải trả1.437.500đ');
    expect(content).toContain('Chuyển khoản · 27/11/2026 18:30');
  });

  it('shows the bank block, transfer content and the QR image with alt text', async () => {
    const el = await render(ok(INVOICE));
    const content = text(el);

    expect(content).toContain('Vietcombank');
    expect(content).toContain('0123456789');
    expect(content).toContain('NGUYEN VAN A');
    expect(content).toContain('TIEN TRO P101 T11-2026');
    const img = el.querySelector<HTMLImageElement>('img.qr-image')!;
    expect(img.getAttribute('src')).toBe(INVOICE.qrImageUrl);
    expect(img.getAttribute('alt')).toContain('Mã QR chuyển khoản');
    expect(el.querySelector('button[aria-label="Sao chép số tài khoản"]')).not.toBeNull();
    expect(el.querySelector('button[aria-label="Sao chép nội dung chuyển khoản"]')).not.toBeNull();
  });

  it('copies the account number', async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'clipboard', { value: { writeText }, configurable: true });
    const el = await render(ok(INVOICE));

    el.querySelector<HTMLButtonElement>('button[aria-label="Sao chép số tài khoản"]')!.click();
    await fixture.whenStable();

    expect(writeText).toHaveBeenCalledWith('0123456789');
  });

  it('shows a friendly message instead of the QR when qrImageUrl is null', async () => {
    const el = await render(ok({ ...INVOICE, qrImageUrl: null }));

    expect(el.querySelector('img.qr-image')).toBeNull();
    expect(text(el)).toContain('Chưa có mã QR');
    expect(text(el)).toContain('0123456789');
  });

  it('falls back to the message when the QR image fails to load', async () => {
    const el = await render(ok(INVOICE));
    el.querySelector('img.qr-image')!.dispatchEvent(new Event('error'));
    fixture.detectChanges();

    expect(el.querySelector('img.qr-image')).toBeNull();
    expect(text(el)).toContain('Chưa có mã QR');
  });

  it('says the debt moved to the next period and shows no QR or bank details', async () => {
    const el = await render(
      ok({ ...INVOICE, carriedOver: true, carriedToPeriod: '2026-12', outstandingAmount: 1437500 }),
    );
    const content = text(el);

    expect(content).toContain('Công nợ đã chuyển sang hóa đơn Tháng 12/2026');
    expect(el.querySelector('img.qr-image')).toBeNull();
    expect(el.querySelector('.pay')).toBeNull();
    expect(content).not.toContain('Còn phải trả');
  });

  it('does not say the debt moved when the invoice is already fully paid, even if the backend flags it', async () => {
    const el = await render(
      ok({
        ...INVOICE,
        status: 'PAID',
        paidAmount: 2437500,
        outstandingAmount: 0,
        carriedOver: true,
        carriedToPeriod: '2026-12',
      }),
    );
    expect(text(el)).not.toContain('Công nợ đã được chuyển');
    expect(text(el)).toContain('Đã thu đủ');
  });

  it('thanks the tenant and hides payment instructions when fully paid', async () => {
    const el = await render(
      ok({ ...INVOICE, status: 'PAID', paidAmount: 2437500, outstandingAmount: 0 }),
    );

    expect(text(el)).toContain('Đã thanh toán đủ');
    expect(el.querySelector('img.qr-image')).toBeNull();
    expect(el.querySelector('.pay')).toBeNull();
  });

  it('asks the tenant to contact the owner when there is no bank info', async () => {
    const el = await render(ok({ ...INVOICE, bank: null, qrImageUrl: null }));
    expect(text(el)).toContain('Chủ trọ chưa cập nhật tài khoản ngân hàng');
  });

  it('shows a friendly 404 message', async () => {
    const el = await render((req) =>
      req.flush(
        { code: 'INVOICE_NOT_FOUND', message: 'x', fieldErrors: [] },
        { status: 404, statusText: 'Not Found' },
      ),
    );
    expect(text(el)).toContain('Hóa đơn không tồn tại hoặc đã bị xóa');
  });

  it('shows a rate limit message with a retry button', async () => {
    const el = await render((req) =>
      req.flush(
        { code: 'RATE_LIMITED', message: 'x', fieldErrors: [] },
        { status: 429, statusText: 'Too Many' },
      ),
    );
    expect(text(el)).toContain('quá nhiều lần');
    expect(el.querySelector('button')?.textContent).toContain('Thử lại');
  });

  it('shows a generic error and reloads on retry', async () => {
    const el = await render((req) => req.flush(null, { status: 500, statusText: 'Error' }));
    expect(text(el)).toContain('Không tải được hóa đơn');

    el.querySelector<HTMLButtonElement>('button')!.click();
    backend.expectOne(URL).flush(INVOICE);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(text(el)).toContain('Phòng 101');
  });

  it('shares the current page URL with the Web Share API', async () => {
    const share = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'share', { value: share, configurable: true });
    const el = await render(ok(INVOICE));
    const shareButton = [...el.querySelectorAll('button')].find((b) =>
      b.textContent?.includes('Chia sẻ qua Zalo'),
    )!;

    shareButton.click();
    await fixture.whenStable();

    expect(share).toHaveBeenCalledTimes(1);
    const arg = share.mock.calls[0][0];
    expect(arg.url).toBe(document.location.href);
    expect(arg.title).toContain('phòng 101');
    expect(arg.text).toContain('1.437.500đ');
    delete (navigator as unknown as Record<string, unknown>)['share'];
  });

  it('copies the link when Web Share is unavailable', async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'clipboard', { value: { writeText }, configurable: true });
    const el = await render(ok(INVOICE));
    const shareButton = [...el.querySelectorAll('button')].find((b) =>
      b.textContent?.includes('Chia sẻ qua Zalo'),
    )!;

    shareButton.click();
    await fixture.whenStable();

    expect(writeText).toHaveBeenCalledWith(document.location.href);
  });
});

describe('safeQrUrl', () => {
  it('only accepts https URLs', () => {
    expect(safeQrUrl('https://img.vietqr.io/x.png')).toBe('https://img.vietqr.io/x.png');
    expect(safeQrUrl('http://img.vietqr.io/x.png')).toBeNull();
    expect(safeQrUrl('javascript:alert(1)')).toBeNull();
    expect(safeQrUrl(null)).toBeNull();
  });
});
