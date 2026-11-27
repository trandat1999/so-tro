import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { TokenStorage } from '../../core/auth/token-storage';
import { provideAppUi } from '../../core/ui/ui.providers';
import { TenantSummary } from '../tenants/tenant.models';
import { TenantPickerComponent } from './tenant-picker.component';

@Component({
  imports: [TenantPickerComponent],
  template: `<app-tenant-picker [(tenants)]="tenants" [(representativeId)]="representativeId" />`,
})
class HostComponent {
  readonly tenants = signal<TenantSummary[]>([]);
  readonly representativeId = signal<number | null>(null);
}

function tenant(id: number, fullName: string, phone: string | null = null) {
  return { id, fullName, phone, idNumberMasked: null, hometown: null, birthYear: null, note: null };
}

describe('TenantPickerComponent', () => {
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
    TestBed.inject(TokenStorage).write({ accessToken: 'a', refreshToken: 'r' });
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => localStorage.clear());

  async function render() {
    const fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();
    backend
      .expectOne((r) => r.url === '/api/v1/tenants')
      .flush({
        content: [tenant(1, 'Nguyễn Văn An', '0911111111'), tenant(2, 'Trần Thị Bình')],
        page: 0,
        size: 20,
        totalElements: 2,
        totalPages: 1,
      });
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture;
  }

  function clickPick(fixture: Awaited<ReturnType<typeof render>>, index: number) {
    const buttons = (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>(
      '.result button',
    );
    buttons[index].click();
    fixture.detectChanges();
  }

  it('lists existing tenants and the first picked tenant becomes the representative', async () => {
    const fixture = await render();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelectorAll('.result')).toHaveLength(2);

    clickPick(fixture, 0);

    expect(fixture.componentInstance.tenants().map((t) => t.id)).toEqual([1]);
    expect(fixture.componentInstance.representativeId()).toBe(1);
    expect(el.querySelectorAll('.result')).toHaveLength(1); // đã chọn thì ẩn khỏi kết quả
    expect(el.textContent).toContain('Khách thuê (1/10)');
  });

  it('keeps the representative when picking more and reassigns when the representative is removed', async () => {
    const fixture = await render();
    clickPick(fixture, 0);
    clickPick(fixture, 0); // khách còn lại (Bình)

    expect(fixture.componentInstance.tenants().map((t) => t.id)).toEqual([1, 2]);
    expect(fixture.componentInstance.representativeId()).toBe(1);

    const el = fixture.nativeElement as HTMLElement;
    el.querySelector<HTMLButtonElement>('.chosen button')!.click(); // bỏ chọn An (đại diện)
    fixture.detectChanges();

    expect(fixture.componentInstance.tenants().map((t) => t.id)).toEqual([2]);
    expect(fixture.componentInstance.representativeId()).toBe(2);
  });
});
