import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { TokenStorage } from '../../core/auth/token-storage';
import { provideAppUi } from '../../core/ui/ui.providers';
import { currentPeriod } from '../../shared/date/period';
import { CurrentPropertyStore } from '../properties/current-property.store';
import { InvoicesPage } from './invoices.page';

const LIST = {
  content: [
    {
      id: 5,
      contractId: 1,
      roomId: 1,
      roomCode: '101',
      period: currentPeriod(),
      totalAmount: 2000000,
      paidAmount: 500000,
      outstanding: 1500000,
      status: 'PARTIAL',
      dueDate: '2026-12-05',
    },
    {
      id: 6,
      contractId: 2,
      roomId: 2,
      roomCode: '102',
      period: currentPeriod(),
      totalAmount: 1800000,
      paidAmount: 1800000,
      outstanding: 0,
      status: 'PAID',
      dueDate: '2026-12-05',
    },
  ],
  page: 0,
  size: 20,
  totalElements: 2,
  totalPages: 1,
};

describe('InvoicesPage', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<InvoicesPage>;
  let el: HTMLElement;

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

    fixture = TestBed.createComponent(InvoicesPage);
    el = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    const req = backend.expectOne((r) => r.url === '/api/v1/invoices');
    expect(req.request.params.get('propertyId')).toBe('7');
    expect(req.request.params.get('period')).toBe(currentPeriod());
    expect(req.request.params.has('status')).toBe(false);
    req.flush(LIST);
    await fixture.whenStable();
    fixture.detectChanges();
  });

  afterEach(() => localStorage.clear());

  function generateButton(): HTMLButtonElement {
    return el.querySelector<HTMLButtonElement>('button.generate')!;
  }

  function listRequest() {
    return backend.expectOne((r) => r.url === '/api/v1/invoices' && r.method === 'GET');
  }

  it('shows one card per invoice with money, due date and a Vietnamese status', () => {
    const cards = [...el.querySelectorAll('.invoice')].map((card) =>
      card.textContent?.replace(/\s+/g, ' ').trim(),
    );
    expect(cards).toHaveLength(2);
    expect(cards[0]).toContain('Phòng 101');
    expect(cards[0]).toContain('Thu một phần');
    expect(cards[0]).toContain('Hạn thanh toán 05/12/2026');
    expect(cards[0]).toContain('Tổng tiền2.000.000đ');
    expect(cards[0]).toContain('Còn nợ1.500.000đ');
    expect(cards[1]).toContain('Đã thu đủ');
    expect(generateButton().textContent).toContain('Tạo hóa đơn tháng này');
    expect(el.querySelector('.invoice')?.getAttribute('href')).toBe('/hoa-don/5');
  });

  it('summarizes the result after generating and reloads the list', async () => {
    generateButton().click();
    const req = backend.expectOne((r) => r.url === '/api/v1/invoices/generate');
    expect(req.request.body).toEqual({
      propertyId: 7,
      period: currentPeriod(),
      allowMissingMeters: false,
    });
    req.flush({
      created: 2,
      updated: 1,
      skippedPaid: ['Phòng 102: đã có thanh toán nên không tính lại hóa đơn'],
      skippedLaterPeriod: [],
      meterWarnings: [],
    });
    await fixture.whenStable();
    listRequest().flush(LIST);
    await fixture.whenStable();
    fixture.detectChanges();

    const text = el.querySelector('.result-success')?.textContent ?? '';
    expect(text).toContain('Đã tạo mới 2 hóa đơn.');
    expect(text).toContain('Đã cập nhật 1 hóa đơn');
    expect(text).toContain('Phòng 102: đã có thanh toán nên không tính lại hóa đơn');
  });

  it('lists rooms missing meter readings and offers the temporary invoice path', async () => {
    generateButton().click();
    backend
      .expectOne((r) => r.url === '/api/v1/invoices/generate')
      .flush(
        {
          code: 'MISSING_METER_READINGS',
          message: 'Có 1 phòng chưa có chỉ số điện nước kỳ 2026-11.',
          fieldErrors: [{ field: 'rooms[0]', message: 'Phòng 103 chưa có chỉ số điện, nước' }],
        },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();
    fixture.detectChanges();

    const warning = el.querySelector('.result-warning');
    expect(warning?.textContent).toContain('Phòng 103 chưa có chỉ số điện, nước');
    const link = warning?.querySelector('a');
    expect(link?.textContent).toContain('Chốt chỉ số trước');
    expect(link?.getAttribute('href')).toContain('/chot-so');
    expect(link?.getAttribute('href')).toContain(`period=${currentPeriod()}`);

    const temporary = [...(warning?.querySelectorAll('button') ?? [])].find((b) =>
      b.textContent?.includes('Tạo tạm không có dòng điện nước'),
    )!;
    temporary.click();
    const retry = backend.expectOne((r) => r.url === '/api/v1/invoices/generate');
    expect(retry.request.body.allowMissingMeters).toBe(true);
    retry.flush({
      created: 3,
      updated: 0,
      skippedPaid: [],
      skippedLaterPeriod: [],
      meterWarnings: ['Phòng 103 chưa có chỉ số điện, nước'],
    });
    await fixture.whenStable();
    listRequest().flush(LIST);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(el.querySelector('.result-warning')).toBeNull();
    expect(el.querySelector('.result-success')?.textContent).toContain('Hóa đơn tạm');
  });

  it('tags a carried-over invoice and shows it is not owed any more', async () => {
    const select = fixture.componentInstance as unknown as { changeStatus(s: string): void };
    select.changeStatus('UNPAID');
    await fixture.whenStable();
    listRequest().flush({
      ...LIST,
      content: [
        { ...LIST.content[0], carriedOver: true, carriedToPeriod: '2026-12' },
        { ...LIST.content[1], carriedOver: true, carriedToPeriod: '2026-12' },
      ],
    });
    await fixture.whenStable();
    fixture.detectChanges();

    const [carried, normal] = [...el.querySelectorAll('.invoice')].map((c) =>
      c.textContent?.replace(/\s+/g, ' ').trim(),
    );
    expect(carried).toContain('Đã chuyển nợ sang tháng 12/2026');
    expect(carried).toContain('Còn nợĐã chuyển');
    expect(carried).not.toContain('1.500.000đ');
    // Hóa đơn đã thu đủ dù backend gắn cờ vẫn không hiện nhãn chuyển nợ.
    expect(normal).not.toContain('Đã chuyển nợ');
    expect(normal).toContain('Còn nợ0đ');
    expect(el.querySelectorAll('.invoice .owe')).toHaveLength(0);
  });

  it('shows the carried tag only on invoices the API marks carriedOver (new API shape)', async () => {
    const select = fixture.componentInstance as unknown as { changeStatus(s: string): void };
    select.changeStatus('OPEN');
    await fixture.whenStable();
    listRequest().flush({
      ...LIST,
      content: [
        { ...LIST.content[0], carriedOver: true, carriedToPeriod: '2026-12' },
        { ...LIST.content[0], id: 9, roomCode: '103', carriedOver: false, carriedToPeriod: null },
        { ...LIST.content[1], carriedOver: false, carriedToPeriod: null },
      ],
    });
    await fixture.whenStable();
    fixture.detectChanges();

    const cards = [...el.querySelectorAll('.invoice')].map((c) =>
      c.textContent?.replace(/\s+/g, ' ').trim(),
    );
    expect(cards[0]).toContain('Đã chuyển nợ sang tháng 12/2026');
    expect(cards[0]).toContain('Còn nợĐã chuyển');
    expect(cards[1]).not.toContain('Đã chuyển nợ');
    expect(cards[1]).toContain('Còn nợ1.500.000đ');
    expect(cards[2]).not.toContain('Đã chuyển nợ');
  });

  it('asks for open invoices only with the Chưa thu đủ filter', async () => {
    const select = fixture.componentInstance as unknown as { changeStatus(s: string): void };
    select.changeStatus('OPEN');
    await fixture.whenStable();
    const req = listRequest();
    expect(req.request.params.get('openOnly')).toBe('true');
    expect(req.request.params.has('status')).toBe(false);
    req.flush(LIST);
  });

  it('filters by status through the query parameters', async () => {
    const select = fixture.componentInstance as unknown as { changeStatus(s: string): void };
    select.changeStatus('UNPAID');
    await fixture.whenStable();
    const req = listRequest();
    expect(req.request.params.get('status')).toBe('UNPAID');
    req.flush({ ...LIST, content: [], totalElements: 0 });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(el.textContent).toContain('Không có hóa đơn nào ở trạng thái này');
  });
});
