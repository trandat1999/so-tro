import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { TokenStorage } from '../../core/auth/token-storage';
import { provideAppUi } from '../../core/ui/ui.providers';
import { currentPeriod, shiftPeriod } from '../../shared/date/period';
import { CurrentPropertyStore } from '../properties/current-property.store';
import { DashboardPage } from './dashboard.page';

const SUMMARY = {
  period: currentPeriod(),
  rooms: { empty: 3, occupied: 8, maintenance: 1 },
  billedTotal: 15000000,
  paidTotal: 9500000,
  outstandingTotal: 5500000,
  debtRooms: [{ roomId: 2, roomCode: '102', debt: 3000000, unpaidInvoices: 2 }],
  expiringContracts: [
    {
      contractId: 10,
      roomId: 5,
      roomCode: '201',
      representativeName: 'Nguyễn Văn An',
      plannedEndDate: '2099-12-10',
      rentPrice: 1500000,
    },
  ],
};

describe('DashboardPage', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<DashboardPage>;
  let el: HTMLElement;

  beforeEach(() => {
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
  });

  afterEach(() => localStorage.clear());

  function summaryRequest() {
    return backend.expectOne((r) => r.url === '/api/v1/dashboard/summary');
  }

  async function render(): Promise<void> {
    fixture = TestBed.createComponent(DashboardPage);
    el = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    const req = summaryRequest();
    expect(req.request.params.get('propertyId')).toBe('7');
    expect(req.request.params.get('period')).toBe(currentPeriod());
    req.flush(SUMMARY);
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function text(): string {
    return el.textContent?.replace(/\s+/g, ' ') ?? '';
  }

  it('shows room counts, monthly totals, debt rooms and expiring contracts', async () => {
    await render();

    const counts = [...el.querySelectorAll('.count')].map((c) =>
      c.textContent?.replace(/\s+/g, ' ').trim(),
    );
    expect(counts).toEqual(['3Phòng trống', '8Đang ở', '1Bảo trì', '1Phòng đang nợ']);
    expect(text()).toContain('Phải thu15.000.000đ');
    expect(text()).toContain('Đã thu9.500.000đ');
    expect(text()).toContain('Còn nợ5.500.000đ');
    expect(text()).toContain('Phòng 102');
    expect(text()).toContain('2 hóa đơn chưa thu đủ');
    expect(text()).toContain('3.000.000đ');
    expect(text()).toContain('Phòng 201');
    expect(text()).toContain('Nguyễn Văn An');
    expect(text()).toContain('Hết hạn 10/12/2099');
    const roomLink = el.querySelector<HTMLAnchorElement>('a.expiring')!;
    expect(roomLink.getAttribute('href')).toBe('/co-so/7/phong/5');
    backend.verify();
  });

  it('reloads the summary for the previous month', async () => {
    await render();
    el.querySelector<HTMLButtonElement>('button[aria-label="Tháng trước"]')!.click();
    fixture.detectChanges();
    await fixture.whenStable();

    const req = summaryRequest();
    expect(req.request.params.get('period')).toBe(shiftPeriod(currentPeriod(), -1));
    req.flush({ ...SUMMARY, debtRooms: [], expiringContracts: [] });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(text()).toContain('Không có phòng nào đang nợ');
    expect(text()).toContain('Chưa có hợp đồng nào sắp hết hạn');
  });

  it('does not allow moving to a future month', async () => {
    await render();
    const next = el.querySelector<HTMLButtonElement>('button[aria-label="Tháng sau"]')!;
    expect(next.disabled).toBe(true);
  });

  it('opens the latest open invoice of the room from "Thu tiền"', async () => {
    await render();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const button = [...el.querySelectorAll('button')].find((b) =>
      b.textContent?.includes('Thu tiền'),
    )!;

    button.click();
    const req = backend.expectOne((r) => r.url === '/api/v1/invoices');
    expect(req.request.params.get('openOnly')).toBe('true');
    expect(req.request.params.get('roomId')).toBe('2');
    const invoice = (id: number, period: string) => ({
      id,
      roomId: 2,
      period,
      outstanding: 1,
      status: 'UNPAID',
    });
    req.flush({
      content: [invoice(40, '2026-10'), invoice(41, '2026-11'), invoice(39, '2026-11')],
      page: 0,
      size: 200,
      totalElements: 3,
      totalPages: 1,
    });

    await vi.waitFor(() => expect(navigate).toHaveBeenCalledWith('/hoa-don/41'));
  });

  it('keeps the page and does not navigate when the room has no open invoice', async () => {
    await render();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const button = [...el.querySelectorAll('button')].find((b) =>
      b.textContent?.includes('Thu tiền'),
    )!;

    button.click();
    backend
      .expectOne((r) => r.url === '/api/v1/invoices')
      .flush({ content: [], page: 0, size: 200, totalElements: 0, totalPages: 0 });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(navigate).not.toHaveBeenCalled();
    expect(text()).toContain('Phòng 102');
  });

  it('shows an error with a retry button when the summary fails', async () => {
    fixture = TestBed.createComponent(DashboardPage);
    el = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    summaryRequest().flush({ message: 'Lỗi' }, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(text()).toContain('Không tải được tổng quan');
    el.querySelector<HTMLButtonElement>('button.retry')!.click();
    summaryRequest().flush(SUMMARY);
    await fixture.whenStable();
    fixture.detectChanges();
    expect(text()).toContain('Phòng trống');
  });

  it('invites the owner to add a property when there is none', async () => {
    TestBed.inject(CurrentPropertyStore).properties.set([]);
    fixture = TestBed.createComponent(DashboardPage);
    el = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    await fixture.whenStable();

    expect(text()).toContain('Hãy thêm cơ sở');
    backend.expectNone((r) => r.url.includes('/dashboard/'));
  });
});
