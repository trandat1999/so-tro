import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { TokenStorage } from '../core/auth/token-storage';
import { provideAppUi } from '../core/ui/ui.providers';
import { ShellComponent } from './shell.component';

describe('ShellComponent', () => {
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
  });

  afterEach(() => localStorage.clear());

  it('shows the app name, logout button and the main menu items once data is loaded', async () => {
    const fixture = TestBed.createComponent(ShellComponent);
    fixture.detectChanges();

    TestBed.inject(HttpTestingController)
      .expectOne((r) => r.url === '/api/v1/properties')
      .flush({ content: [], page: 0, size: 200, totalElements: 0, totalPages: 0 });
    await fixture.whenStable();
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('h1')?.textContent).toContain('Sổ Trọ');
    expect(el.querySelector('button[aria-label="Đăng xuất"]')).not.toBeNull();
    const menu = [...el.querySelectorAll('.shell-nav-item')].map((e) => e.textContent?.trim());
    expect(menu).toEqual(['Tổng quan', 'Phòng', 'Chốt số', 'Hóa đơn', 'Khách thuê', 'Cài đặt']);
  });
});
