import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { TokenStorage } from '../../core/auth/token-storage';
import { provideAppUi } from '../../core/ui/ui.providers';
import { InvoiceDetailPage } from './invoice-detail.page';

const INVOICE = {
  id: 5,
  contractId: 1,
  roomId: 1,
  roomCode: '101',
  period: '2026-11',
  totalAmount: 2437500,
  paidAmount: 1000000,
  outstanding: 1437500,
  status: 'PARTIAL',
  dueDate: '2026-12-05',
  billedTo: '2026-11-30',
  publicToken: 'abc',
  lines: [
    {
      type: 'RENT',
      description: 'Tiền phòng tháng 11/2026',
      unit: null,
      quantity: 1,
      unitPrice: 1500000,
      amount: 1500000,
    },
    {
      type: 'ELECTRIC',
      description: 'Tiền điện',
      unit: 'kWh',
      quantity: 125,
      unitPrice: 3500,
      amount: 437500,
    },
    {
      type: 'DEBT',
      description: 'Công nợ kỳ trước',
      unit: null,
      quantity: 1,
      unitPrice: 500000,
      amount: 500000,
    },
  ],
};

describe('InvoiceDetailPage', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<InvoiceDetailPage>;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        provideNzI18n(vi_VN),
        provideAppUi(),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: new Map([['id', '5']]) } } },
      ],
    });
    TestBed.inject(TokenStorage).write({ accessToken: 'a', refreshToken: 'r' });
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => localStorage.clear());

  async function render(invoice: object, payments: object[]): Promise<HTMLElement> {
    fixture = TestBed.createComponent(InvoiceDetailPage);
    fixture.detectChanges();
    backend.expectOne('/api/v1/invoices/5').flush(invoice);
    backend.expectOne('/api/v1/invoices/5/payments').flush(payments);
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  function text(el: HTMLElement): string {
    return el.textContent?.replace(/\s+/g, ' ') ?? '';
  }

  it('shows the lines with Vietnamese type labels, totals and the outstanding amount', async () => {
    const el = await render(INVOICE, []);

    const content = text(el);
    expect(content).toContain('Phòng 101 · Tháng 11/2026');
    expect(content).toContain('Thu một phần');
    expect(content).toContain('Tính đến ngày30/11/2026');
    expect(content).toContain('Hạn thanh toán05/12/2026');
    const types = [...el.querySelectorAll('.line-type')].map((e) => e.textContent?.trim());
    expect(types).toEqual(['Tiền phòng', 'Điện', 'Công nợ kỳ trước']);
    expect(content).toContain('125 kWh × 3.500đ');
    expect(content).toContain('Tổng tiền2.437.500đ');
    expect(content).toContain('Đã thu1.000.000đ');
    expect(content).toContain('Còn nợ1.437.500đ');
    expect(content).toContain('Chưa thu đồng nào cho hóa đơn này');
  });

  it('lists payments with method label, time in Vietnam time and a delete action, except for deposit rows', async () => {
    const el = await render(INVOICE, [
      {
        id: 1,
        invoiceId: 5,
        amount: 500000,
        method: 'CASH',
        paidAt: '2026-11-27T11:30:00Z',
        note: 'Khách đưa trước',
      },
      {
        id: 2,
        invoiceId: 5,
        amount: 500000,
        method: 'TRANSFER',
        paidAt: '2026-11-28T01:05:00Z',
        note: null,
      },
      {
        id: 3,
        invoiceId: 5,
        amount: 1500000,
        method: 'DEPOSIT',
        paidAt: '2026-11-28T02:00:00Z',
        note: null,
      },
    ]);

    const rows = [...el.querySelectorAll('.payment')];
    expect(rows).toHaveLength(3);
    expect(rows[0].textContent).toContain('500.000đ');
    expect(rows[0].textContent).toContain('Tiền mặt · 27/11/2026 18:30');
    expect(rows[0].textContent).toContain('Khách đưa trước');
    expect(rows[1].textContent).toContain('Chuyển khoản · 28/11/2026 08:05');
    expect(rows[2].textContent).toContain('Trừ cọc khi trả phòng');
    expect(rows[0].querySelector('button[aria-label="Xóa lần thu"]')).not.toBeNull();
    expect(rows[1].querySelector('button[aria-label="Xóa lần thu"]')).not.toBeNull();
    expect(rows[2].querySelector('button')).toBeNull();
  });

  it('offers to record a payment only while there is an outstanding amount', async () => {
    const el = await render(INVOICE, []);
    expect(el.querySelector('button.pay')?.textContent).toContain('Ghi nhận thanh toán');
    backend.verify();
  });

  it('shares the public invoice link built from the public token', async () => {
    const share = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'share', { value: share, configurable: true });
    const el = await render(INVOICE, []);

    el.querySelector<HTMLButtonElement>('button.share')!.click();
    await fixture.whenStable();

    expect(share).toHaveBeenCalledTimes(1);
    expect(share.mock.calls[0][0].url).toBe(`${location.origin}/xem-hoa-don/abc`);
    expect(share.mock.calls[0][0].text).toContain('Còn phải trả: 1.437.500đ');
    delete (navigator as unknown as Record<string, unknown>)['share'];
  });

  it('hides the payment button and says so when the invoice is fully paid', async () => {
    const el = await render(
      { ...INVOICE, paidAmount: 2437500, outstanding: 0, status: 'PAID' },
      [],
    );
    expect(el.querySelector('button.pay')).toBeNull();
    expect(text(el)).toContain('Hóa đơn đã thu đủ');
    expect(text(el)).toContain('Đã thu đủ');
  });

  it('marks a carried-over invoice and does not offer to collect on it', async () => {
    const el = await render({ ...INVOICE, carriedOver: true, carriedToPeriod: '2026-12' }, []);
    expect(el.querySelector('.carried-tag')?.textContent).toContain(
      'Đã chuyển nợ sang tháng 12/2026',
    );
    expect(el.querySelector('button.pay')).toBeNull();
    expect(text(el)).toContain('đã chuyển sang hóa đơn Tháng 12/2026');
    expect(text(el)).not.toContain('Hóa đơn đã thu đủ');
  });

  it('does not mark a fully paid invoice as carried over even if the backend flags it', async () => {
    const el = await render(
      {
        ...INVOICE,
        paidAmount: 2437500,
        outstanding: 0,
        status: 'PAID',
        carriedOver: true,
        carriedToPeriod: '2026-12',
      },
      [],
    );
    expect(el.querySelector('.carried-tag')).toBeNull();
    expect(text(el)).toContain('Hóa đơn đã thu đủ');
  });

  it('deletes a payment after confirmation and reloads the invoice', async () => {
    const el = await render(INVOICE, [
      {
        id: 1,
        invoiceId: 5,
        amount: 500000,
        method: 'CASH',
        paidAt: '2026-11-27T11:30:00Z',
        note: null,
      },
    ]);
    el.querySelector<HTMLButtonElement>('button[aria-label="Xóa lần thu"]')!.click();
    fixture.detectChanges();

    const dialog = document.body.querySelector('.ant-modal-confirm');
    expect(dialog?.textContent).toContain('Xóa lần thu này?');
    document.body
      .querySelector<HTMLButtonElement>('.ant-modal-confirm-btns .ant-btn-primary')!
      .click();

    const del = backend.expectOne('/api/v1/payments/1');
    expect(del.request.method).toBe('DELETE');
    del.flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();
    backend
      .expectOne('/api/v1/invoices/5')
      .flush({ ...INVOICE, paidAmount: 0, outstanding: 2437500, status: 'UNPAID' });
    backend.expectOne('/api/v1/invoices/5/payments').flush([]);
    await fixture.whenStable();
    await new Promise((resolve) => setTimeout(resolve));
    fixture.detectChanges();
    expect(text(el)).toContain('Còn nợ2.437.500đ');
  });
});
