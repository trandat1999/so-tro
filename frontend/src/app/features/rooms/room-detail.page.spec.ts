import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import { provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { TokenStorage } from '../../core/auth/token-storage';
import { provideAppUi } from '../../core/ui/ui.providers';
import { RoomDetailPage } from './room-detail.page';

const ROOM = {
  id: 5,
  propertyId: 7,
  code: '101',
  floor: 1,
  area: 20,
  basePrice: 1500000,
  note: null,
};

const ACTIVE_CONTRACT = {
  id: 11,
  roomId: 5,
  roomCode: '101',
  status: 'ACTIVE',
  startDate: '2026-11-05',
  endDate: null,
  rentPrice: 1500000,
  deposit: 3000000,
  billingDay: 5,
  endedAt: null,
  tenants: [
    { tenantId: 1, fullName: 'Nguyễn Văn An', phone: '0911111111', representative: true },
    { tenantId: 2, fullName: 'Trần Thị Bình', phone: null, representative: false },
  ],
};

const ENDED_CONTRACT = {
  ...ACTIVE_CONTRACT,
  id: 3,
  status: 'ENDED',
  startDate: '2026-01-01',
  endDate: '2026-06-30',
  rentPrice: 1200000,
  deposit: 1000000,
  tenants: [{ tenantId: 9, fullName: 'Lê Văn Cũ', phone: null, representative: true }],
};

describe('RoomDetailPage', () => {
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
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { paramMap: convertToParamMap({ propertyId: '7', roomId: '5' }) } },
        },
      ],
    });
    TestBed.inject(TokenStorage).write({ accessToken: 'a', refreshToken: 'r' });
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => localStorage.clear());

  async function render(
    status: string,
    contracts: unknown[],
    debts: object[] = [],
  ): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(RoomDetailPage);
    fixture.detectChanges();
    backend.expectOne('/api/v1/properties/7/rooms/5').flush({ ...ROOM, status });
    const list = backend.expectOne(
      (r) => r.url === '/api/v1/contracts' && r.params.get('roomId') === '5',
    );
    list.flush({
      content: contracts,
      page: 0,
      size: 200,
      totalElements: contracts.length,
      totalPages: 1,
    });
    await fixture.whenStable();
    backend.expectOne('/api/v1/invoices/debts?propertyId=7').flush(debts);
    await fixture.whenStable();
    await new Promise((resolve) => setTimeout(resolve));
    fixture.detectChanges();
    backend.expectOne('/api/v1/properties/7/rooms/5/service-prices').flush([
      {
        serviceId: 1,
        name: 'Tiền điện',
        type: 'ELECTRIC',
        unit: 'kWh',
        defaultPrice: 3500,
        unitPrice: 3500,
        overridden: false,
      },
    ]);
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  function buttonLabels(el: HTMLElement): string[] {
    return [...el.querySelectorAll('button')].map((b) => b.textContent?.trim() ?? '');
  }

  it('shows the active contract with action buttons and past contracts in the history', async () => {
    const el = await render('OCCUPIED', [ACTIVE_CONTRACT, ENDED_CONTRACT]);
    const text = el.textContent ?? '';

    expect(text).toContain('Phòng 101');
    expect(text).toContain('Đang ở');
    expect(text).toContain('Nguyễn Văn An · 0911111111');
    expect(text).toContain('Trần Thị Bình');
    expect(text).toContain('05/11/2026');
    expect(text).toContain('1.500.000đ / tháng');
    expect(text).toContain('3.000.000đ');
    expect(text).toContain('Ngày 5 hằng tháng');

    const buttons = buttonLabels(el);
    expect(buttons).toContain('Sửa hợp đồng');
    expect(buttons).toContain('Kết thúc hợp đồng');
    expect(buttons).toContain('Hủy hợp đồng');
    expect(buttons).not.toContain('Tạo hợp đồng');

    const history = [...el.querySelectorAll('.row')].map((row) => row.textContent ?? '');
    expect(history).toHaveLength(1);
    expect(history[0]).toContain('01/01/2026 - 30/06/2026');
    expect(history[0]).toContain('Đã kết thúc');
    expect(history[0]).toContain('Lê Văn Cũ');
    backend.verify();
  });

  it('offers to create a contract when the room is empty', async () => {
    const el = await render('EMPTY', [ENDED_CONTRACT]);

    expect(buttonLabels(el)).toContain('Tạo hợp đồng');
    expect(buttonLabels(el)).not.toContain('Kết thúc hợp đồng');
    expect(el.textContent).toContain('Phòng đang trống');
    backend.verify();
  });

  it('does not offer a contract for a room under maintenance and says how to fix it', async () => {
    const el = await render('MAINTENANCE', []);

    expect(buttonLabels(el)).not.toContain('Tạo hợp đồng');
    expect(el.textContent).toContain('Phòng đang bảo trì');
    expect(el.textContent).toContain('Phòng chưa có hợp đồng nào đã kết thúc');
    backend.verify();
  });

  it('shows the room debt and opens the latest open invoice from the collect button', async () => {
    const el = await render(
      'OCCUPIED',
      [ACTIVE_CONTRACT],
      [{ roomId: 5, roomCode: '101', debt: 2000000, unpaidInvoices: 2 }],
    );
    expect(el.querySelector('.kv.debt')?.textContent).toContain('2 hóa đơn chưa thu đủ');
    expect(el.querySelector('.kv.debt')?.textContent).toContain('2.000.000đ');
    const collect = el.querySelector<HTMLButtonElement>('button.collect')!;
    expect(collect.textContent).toContain('Thu tiền');
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    collect.click();
    const req = backend.expectOne((r) => r.url === '/api/v1/invoices');
    expect(req.request.params.get('openOnly')).toBe('true');
    expect(req.request.params.get('roomId')).toBe('5');
    expect(req.request.params.get('propertyId')).toBe('7');
    expect(req.request.params.has('status')).toBe(false);
    const invoice = (id: number, period: string) => ({
      id,
      roomId: 5,
      roomCode: '101',
      period,
      outstanding: 1000000,
      status: 'UNPAID',
    });
    req.flush({
      content: [invoice(30, '2026-10'), invoice(31, '2026-11')],
      page: 0,
      size: 200,
      totalElements: 2,
      totalPages: 1,
    });
    await vi.waitFor(() => expect(navigate).toHaveBeenCalledWith('/hoa-don/31'));
    backend.verify();
  });
  it('hides the debt row when the room owes nothing', async () => {
    const el = await render('OCCUPIED', [ACTIVE_CONTRACT], []);
    expect(el.querySelector('.kv.debt')).toBeNull();
    backend.verify();
  });

  it('shows a retry button when loading fails', async () => {
    const fixture = TestBed.createComponent(RoomDetailPage);
    fixture.detectChanges();
    backend
      .expectOne('/api/v1/properties/7/rooms/5')
      .flush({ message: 'Lỗi' }, { status: 500, statusText: 'Server Error' });
    backend
      .expectOne((r) => r.url === '/api/v1/contracts')
      .flush({}, { status: 500, statusText: 'x' });
    await fixture.whenStable();
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Thử lại');
  });
});
