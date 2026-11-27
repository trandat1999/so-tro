import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { TokenStorage } from '../../core/auth/token-storage';
import { provideAppUi } from '../../core/ui/ui.providers';
import { CurrentPropertyStore } from '../properties/current-property.store';
import { RoomsPage } from './rooms.page';

describe('RoomsPage', () => {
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
      ],
    });
    // Đã đăng nhập, để store không tự xóa dữ liệu.
    TestBed.inject(TokenStorage).write({ accessToken: 'a', refreshToken: 'r' });
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => localStorage.clear());

  function setProperties(): CurrentPropertyStore {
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
    return store;
  }

  it('renders rooms grouped by floor with Vietnamese status and money', async () => {
    setProperties();
    const fixture = TestBed.createComponent(RoomsPage);
    fixture.detectChanges();

    const req = backend.expectOne((r) => r.url === '/api/v1/properties/7/rooms');
    req.flush({
      content: [
        {
          id: 1,
          propertyId: 7,
          code: '201',
          floor: 2,
          area: null,
          basePrice: 1500000,
          status: 'OCCUPIED',
          note: null,
        },
        {
          id: 2,
          propertyId: 7,
          code: '101',
          floor: 1,
          area: 20,
          basePrice: 1200000,
          status: 'EMPTY',
          note: null,
        },
        {
          id: 3,
          propertyId: 7,
          code: '102',
          floor: 1,
          area: 20,
          basePrice: null,
          status: 'MAINTENANCE',
          note: null,
        },
      ],
      page: 0,
      size: 200,
      totalElements: 3,
      totalPages: 1,
    });
    backend
      .expectOne((r) => r.url === '/api/v1/invoices/debts' && r.params.get('propertyId') === '7')
      .flush([{ roomId: 1, roomCode: '201', debt: 800000, unpaidInvoices: 2 }]);
    await fixture.whenStable();
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    const floorTitles = [...el.querySelectorAll('.floor-title')].map((e) => e.textContent?.trim());
    expect(floorTitles).toEqual(['Tầng 1', 'Tầng 2']);

    const cards = [...el.querySelectorAll('.room')].map((card) =>
      [...card.querySelectorAll('span')].map((span) => span.textContent?.trim()),
    );
    expect(cards).toEqual([
      ['101', 'Trống', '1.200.000đ'],
      ['102', 'Bảo trì'],
      ['201', 'Đang ở', '1.500.000đ', 'Nợ 800.000đ'],
    ]);

    expect(el.querySelector('.room.status-EMPTY')).not.toBeNull();
    expect(el.querySelector('.room.status-OCCUPIED')).not.toBeNull();
    expect(el.querySelector('.legend')?.textContent).toContain('Trống: 1');
    expect(el.querySelector('.legend')?.textContent).toContain('Đang nợ: 1');
    expect(el.querySelectorAll('.room.in-debt')).toHaveLength(1);
    expect(el.querySelector('.room.in-debt .room-code')?.textContent).toBe('201');
    backend.verify();
  });

  it('invites the owner to add the first property when there is none', async () => {
    const store = TestBed.inject(CurrentPropertyStore);
    store.loaded.set(true);
    const fixture = TestBed.createComponent(RoomsPage);
    fixture.detectChanges();
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Thêm cơ sở đầu tiên');
    backend.expectNone((r) => r.url.includes('/rooms'));
  });

  it('still shows the room map when the debts request fails', async () => {
    setProperties();
    const fixture = TestBed.createComponent(RoomsPage);
    fixture.detectChanges();

    backend
      .expectOne((r) => r.url === '/api/v1/properties/7/rooms')
      .flush({
        content: [
          {
            id: 1,
            propertyId: 7,
            code: '101',
            floor: 1,
            area: null,
            basePrice: null,
            status: 'EMPTY',
            note: null,
          },
        ],
        page: 0,
        size: 200,
        totalElements: 1,
        totalPages: 1,
      });
    backend
      .expectOne('/api/v1/invoices/debts?propertyId=7')
      .flush({ message: 'Lỗi' }, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelectorAll('.room')).toHaveLength(1);
    expect(el.querySelector('.room.in-debt')).toBeNull();
    expect(el.textContent).not.toContain('Thử lại');
  });
});
