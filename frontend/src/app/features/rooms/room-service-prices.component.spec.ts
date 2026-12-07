import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { provideAppUi } from '../../core/ui/ui.providers';
import { RoomServicePricesComponent } from './room-service-prices.component';

const PRICES = [
  {
    serviceId: 1,
    name: 'Tiền điện',
    type: 'ELECTRIC',
    unit: 'kWh',
    defaultPrice: 3500,
    unitPrice: 4000,
    overridden: true,
  },
  {
    serviceId: 2,
    name: 'Tiền nước',
    type: 'WATER',
    unit: 'm³',
    defaultPrice: 20000,
    unitPrice: 20000,
    overridden: false,
  },
];

describe('RoomServicePricesComponent', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<RoomServicePricesComponent>;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideNzI18n(vi_VN), provideAppUi()],
    });
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(RoomServicePricesComponent);
    fixture.componentRef.setInput('propertyId', 7);
    fixture.componentRef.setInput('roomId', 5);
  });

  async function render(): Promise<HTMLElement> {
    fixture.detectChanges();
    backend.expectOne('/api/v1/properties/7/rooms/5/service-prices').flush(PRICES);
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('shows the house price and marks a room that differs', async () => {
    const el = await render();
    const text = el.textContent ?? '';

    expect(text).toContain('Tiền điện');
    expect(text).toContain('Giá riêng');
    expect(text).toContain('Giá nhà: 3.500đ / kWh');
    expect(text).toContain('Tiền nước');
    expect(text).toContain('Giá nhà: 20.000đ / m³');
    expect(el.querySelectorAll('button').length).toBeGreaterThan(0);
    const labels = [...el.querySelectorAll('button')].map((button) => button.textContent?.trim());
    expect(labels).toContain('Dùng giá nhà');
    expect(labels.filter((label) => label === 'Dùng giá nhà')).toHaveLength(1);
  });

  it('saves only prices that differ from the house', async () => {
    const el = await render();
    const reset = [...el.querySelectorAll('button')].find((button) =>
      button.textContent?.includes('Dùng giá nhà'),
    )!;
    reset.click();
    fixture.detectChanges();

    const save = [...el.querySelectorAll('button')].find((button) =>
      button.textContent?.includes('Lưu giá phòng'),
    )!;
    save.click();

    const put = backend.expectOne(
      (request) =>
        request.url === '/api/v1/properties/7/rooms/5/service-prices' && request.method === 'PUT',
    );
    expect(put.request.body).toEqual({ prices: [] });
    put.flush(PRICES.map((price) => ({ ...price, unitPrice: price.defaultPrice, overridden: false })));
    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).not.toContain('Giá riêng');
  });
});
