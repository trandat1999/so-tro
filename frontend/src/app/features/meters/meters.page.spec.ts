import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { TokenStorage } from '../../core/auth/token-storage';
import { provideAppUi } from '../../core/ui/ui.providers';
import { currentPeriod } from '../../shared/date/period';
import { CurrentPropertyStore } from '../properties/current-property.store';
import { MetersPage } from './meters.page';

const SHEET = {
  period: currentPeriod(),
  rows: [
    {
      roomId: 1,
      roomCode: '101',
      floor: 1,
      roomStatus: 'OCCUPIED',
      items: [
        sheetItem(10, 'Điện', 'ELECTRIC', 'kWh', 100),
        sheetItem(20, 'Nước', 'WATER', 'm³', 5),
      ],
    },
    {
      roomId: 2,
      roomCode: '102',
      floor: 1,
      roomStatus: 'EMPTY',
      items: [
        sheetItem(10, 'Điện', 'ELECTRIC', 'kWh', null),
        sheetItem(20, 'Nước', 'WATER', 'm³', 7),
      ],
    },
  ],
};

function sheetItem(
  serviceId: number,
  serviceName: string,
  serviceType: string,
  unit: string,
  previousValue: number | null,
) {
  return {
    serviceId,
    serviceName,
    serviceType,
    unit,
    previousValue,
    previousAutoFilled: previousValue !== null,
    currentValue: null,
    replaced: false,
    oldMeterFinalValue: null,
    newMeterStartValue: null,
    consumption: null,
    saved: false,
  };
}

describe('MetersPage', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<MetersPage>;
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

    fixture = TestBed.createComponent(MetersPage);
    el = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    const req = backend.expectOne((r) => r.url === '/api/v1/meter-readings');
    expect(req.request.params.get('propertyId')).toBe('7');
    expect(req.request.params.get('period')).toBe(currentPeriod());
    req.flush(SHEET);
    await fixture.whenStable();
    fixture.detectChanges();
  });

  afterEach(() => localStorage.clear());

  function input(key: string): HTMLInputElement {
    return el.querySelector<HTMLInputElement>(`[data-cell-key="${key}"]`)!;
  }

  function type(target: HTMLInputElement, value: string): void {
    target.value = value;
    target.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function saveButton(): HTMLButtonElement {
    return el.querySelector<HTMLButtonElement>('.save-button')!;
  }

  it('shows one card per room with the previous reading read-only and an initial input when none exists', () => {
    const cards = el.querySelectorAll('.room-card');
    expect(cards).toHaveLength(2);
    expect(cards[0].textContent).toContain('Phòng 101');
    expect(cards[0].querySelector('.previous')?.textContent).toContain('100');
    expect(cards[1].textContent).toContain('Số đầu (phòng chưa có kỳ trước)');
    expect(saveButton().disabled).toBe(true);
    expect(input('1:10').getAttribute('inputmode')).toBe('decimal');
  });

  it('moves focus to the same field of the next room on Enter', () => {
    input('1:10').dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', bubbles: true }));
    expect(document.activeElement).toBe(input('2:10'));
    input('2:10').dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', bubbles: true }));
    expect(document.activeElement).toBe(input('1:20'));
  });

  it('shows a hard error on the field and blocks saving when the reading decreases', () => {
    type(input('1:10'), '90');
    const cell = el.querySelectorAll('.cell')[0];
    expect(cell.classList).toContain('has-error');
    expect(cell.textContent).toContain('nhỏ hơn số cũ');
    expect(saveButton().disabled).toBe(true);

    type(input('1:10'), '130');
    expect(el.querySelectorAll('.cell')[0].classList).not.toContain('has-error');
    expect(el.querySelectorAll('.cell')[0].textContent).toContain('Dùng: 30');
    expect(saveButton().disabled).toBe(false);
  });

  it('asks for confirmation on anomaly warnings and resends with confirmWarnings', async () => {
    type(input('1:10'), '500');
    saveButton().click();

    const first = backend.expectOne((r) => r.url === '/api/v1/meter-readings/bulk');
    expect(first.request.method).toBe('PUT');
    expect(first.request.body).toEqual({
      propertyId: 7,
      period: currentPeriod(),
      confirmWarnings: false,
      items: [{ roomId: 1, serviceId: 10, currentValue: 500 }],
    });
    first.flush(
      {
        savedCount: 0,
        warnings: [
          {
            roomId: 1,
            roomCode: '101',
            serviceId: 10,
            serviceName: 'Điện',
            consumption: 400,
            recentAverage: 50,
            message: 'Phòng 101 dùng 400 kWh, gấp hơn 3 lần mức trung bình 50 kWh của các kỳ trước',
          },
        ],
      },
      { status: 409, statusText: 'Conflict' },
    );
    await fixture.whenStable();
    fixture.detectChanges();

    const modalText = document.body.querySelector('.ant-modal-confirm')?.textContent ?? '';
    expect(modalText).toContain('Tiêu thụ bất thường so với trung bình');
    expect(modalText).toContain('Phòng 101 dùng 400 kWh');

    document.body
      .querySelector<HTMLButtonElement>('.ant-modal-confirm-btns .ant-btn-primary')!
      .click();
    const second = backend.expectOne((r) => r.url === '/api/v1/meter-readings/bulk');
    expect(second.request.body.confirmWarnings).toBe(true);
    second.flush({ savedCount: 1, warnings: [] });
    await fixture.whenStable();

    // Sau khi lưu, bảng được tải lại để lấy trạng thái "đã chốt".
    backend.expectOne((r) => r.url === '/api/v1/meter-readings').flush(SHEET);
    await fixture.whenStable();
    fixture.detectChanges();
    expect(el.querySelector('.saved-box')?.textContent).toContain('Đã lưu 1 chỉ số');
  });

  it('puts backend field errors on the matching row and field', async () => {
    type(input('2:20'), '8');
    saveButton().click();
    const req = backend.expectOne((r) => r.url === '/api/v1/meter-readings/bulk');
    req.flush(
      {
        code: 'METER_INVALID',
        message: 'Có chỉ số chưa hợp lệ, vui lòng kiểm tra lại',
        fieldErrors: [
          { field: 'items[0].currentValue', message: 'Chỉ số không hợp lệ từ máy chủ' },
        ],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    await fixture.whenStable();
    fixture.detectChanges();

    const cells = [...el.querySelectorAll('.cell')];
    const failing = cells.filter((cell) => cell.classList.contains('has-error'));
    expect(failing).toHaveLength(1);
    expect(failing[0].textContent).toContain('Chỉ số không hợp lệ từ máy chủ');
    expect(saveButton().disabled).toBe(true);

    // Sửa lại số thì lỗi cũ của máy chủ biến mất.
    type(input('2:20'), '9');
    expect(el.querySelectorAll('.cell.has-error')).toHaveLength(0);
  });

  it('shows the extra meter-replacement inputs when "Thay đồng hồ" is ticked', () => {
    const checkbox = el.querySelectorAll<HTMLInputElement>('.replace input')[0];
    checkbox.checked = true;
    checkbox.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    const cell = el.querySelectorAll('.cell')[0];
    expect(cell.textContent).toContain('Số cuối của đồng hồ cũ');
    expect(cell.textContent).toContain('Số đầu của đồng hồ mới');
  });
});
