import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { TokenStorage } from '../../core/auth/token-storage';
import { provideAppUi } from '../../core/ui/ui.providers';
import { InvoiceDetailPage } from './invoice-detail.page';

describe('InvoiceDetailPage', () => {
  let backend: HttpTestingController;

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

  it('shows the lines with Vietnamese type labels, totals and the outstanding amount', async () => {
    const fixture = TestBed.createComponent(InvoiceDetailPage);
    fixture.detectChanges();
    backend.expectOne('/api/v1/invoices/5').flush({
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
    });
    await fixture.whenStable();
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    const text = el.textContent?.replace(/\s+/g, ' ') ?? '';
    expect(text).toContain('Phòng 101 · Tháng 11/2026');
    expect(text).toContain('Thu một phần');
    expect(text).toContain('Tính đến ngày30/11/2026');
    expect(text).toContain('Hạn thanh toán05/12/2026');
    const types = [...el.querySelectorAll('.line-type')].map((e) => e.textContent?.trim());
    expect(types).toEqual(['Tiền phòng', 'Điện', 'Công nợ kỳ trước']);
    expect(text).toContain('125 kWh × 3.500đ');
    expect(text).toContain('Tổng tiền2.437.500đ');
    expect(text).toContain('Đã thu1.000.000đ');
    expect(text).toContain('Còn nợ1.437.500đ');
  });
});
