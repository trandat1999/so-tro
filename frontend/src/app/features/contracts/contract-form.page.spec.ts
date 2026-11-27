import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { appConfig } from '../../app.config';
import { TokenStorage } from '../../core/auth/token-storage';
import { ContractFormPage } from './contract-form.page';

const ROOM = {
  id: 5,
  propertyId: 7,
  code: '101',
  floor: 1,
  area: 20,
  basePrice: 1500000,
  status: 'EMPTY',
  note: null,
};

/**
 * Dựng trang với đúng provider của app thật (appConfig): nếu thiếu adapter ngày của ng-zorro 22 thì ô chọn
 * ngày ném lỗi ngay khi hiển thị và spec này đỏ (xem backlog giai đoạn 4).
 */
describe('ContractFormPage (real app providers)', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<ContractFormPage>;
  let el: HTMLElement;
  // Các trường protected của component, chỉ để test truy cập.
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  let page: Record<string, any>;

  beforeEach(async () => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        ...appConfig.providers,
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: {
              paramMap: convertToParamMap({}),
              queryParamMap: convertToParamMap({ roomId: '5', propertyId: '7' }),
            },
          },
        },
      ],
    });
    TestBed.inject(TokenStorage).write({ accessToken: 'a', refreshToken: 'r' });
    backend = TestBed.inject(HttpTestingController);

    fixture = TestBed.createComponent(ContractFormPage);
    el = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    backend.expectOne('/api/v1/properties/7/rooms/5').flush(ROOM);
    await fixture.whenStable();
    fixture.detectChanges();
    page = fixture.componentInstance as unknown as Record<string, any>; // eslint-disable-line @typescript-eslint/no-explicit-any
  });

  afterEach(() => localStorage.clear());

  it('renders the start date and optional planned end date pickers without errors', () => {
    expect(el.querySelectorAll('nz-date-picker')).toHaveLength(2);
    const labels = [...el.querySelectorAll('nz-form-label')].map((l) => l.textContent?.trim());
    expect(labels).toContain('Ngày bắt đầu');
    expect(labels).toContain('Ngày dự kiến hết hạn');
    expect(el.textContent).toContain('Không bắt buộc, dùng để nhắc hợp đồng sắp hết hạn');
    expect(el.querySelectorAll('.ant-picker')).toHaveLength(2);
  });

  it('rejects a planned end date before the start date and accepts it again once fixed', () => {
    page['form'].controls.startDate.setValue(new Date(2026, 10, 5));
    const control = page['form'].controls.plannedEndDate;

    control.setValue(new Date(2026, 10, 1));
    expect(control.errors).toEqual({ message: 'Ngày dự kiến hết hạn phải từ ngày bắt đầu trở đi' });

    control.setValue(new Date(2026, 10, 5));
    expect(control.valid).toBe(true);

    // Dời ngày bắt đầu ra sau thì ngày dự kiến cũ trở nên không hợp lệ.
    page['form'].controls.startDate.setValue(new Date(2026, 10, 20));
    expect(control.valid).toBe(false);
  });

  it('blocks saving while the planned end date is invalid', () => {
    page['tenants'].set([{ id: 1, fullName: 'An', phone: null }]);
    page['representativeId'].set(1);
    page['form'].controls.startDate.setValue(new Date(2026, 10, 5));
    page['form'].controls.plannedEndDate.setValue(new Date(2026, 9, 1));

    page['save']();

    backend.expectNone('/api/v1/contracts');
  });

  it('sends plannedEndDate when chosen and omits it when empty', () => {
    page['tenants'].set([{ id: 1, fullName: 'An', phone: null }]);
    page['representativeId'].set(1);
    page['form'].controls.startDate.setValue(new Date(2026, 10, 5));

    page['save']();
    const withoutPlanned = backend.expectOne('/api/v1/contracts');
    expect('plannedEndDate' in withoutPlanned.request.body).toBe(false);
    withoutPlanned.flush({}, { status: 500, statusText: 'Error' });

    page['form'].controls.plannedEndDate.setValue(new Date(2027, 10, 4));
    page['save']();
    const withPlanned = backend.expectOne('/api/v1/contracts');
    expect(withPlanned.request.body.plannedEndDate).toBe('2027-11-04');
    withPlanned.flush({}, { status: 500, statusText: 'Error' });
  });
});
