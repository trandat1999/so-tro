import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { TokenStorage } from '../core/auth/token-storage';
import { provideAppUi } from '../core/ui/ui.providers';
import { ShellComponent, isRoomsSection } from './shell.component';

describe('ShellComponent', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: '**', children: [] }]),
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

  it('highlights the Phòng tab on room detail and contract pages, but not on other tabs', async () => {
    const fixture = TestBed.createComponent(ShellComponent);
    const router = TestBed.inject(Router);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController)
      .expectOne((r) => r.url === '/api/v1/properties')
      .flush({ content: [], page: 0, size: 200, totalElements: 0, totalPages: 0 });
    await fixture.whenStable();

    const el = fixture.nativeElement as HTMLElement;
    async function activeTabs(url: string): Promise<(string | undefined)[]> {
      await router.navigateByUrl(url);
      await fixture.whenStable();
      fixture.detectChanges();
      return [...el.querySelectorAll('.shell-nav-item.active')].map((e) => e.textContent?.trim());
    }

    expect(await activeTabs('/co-so/7/phong/3')).toEqual(['Phòng']);
    expect(await activeTabs('/hop-dong/moi?roomId=3')).toEqual(['Phòng']);
    expect(await activeTabs('/phong')).toEqual(['Phòng']);
    expect(await activeTabs('/hoa-don/5')).toEqual(['Hóa đơn']);
    expect(await activeTabs('/chot-so')).toEqual(['Chốt số']);
  });

  it('knows which URLs belong to the rooms section', () => {
    expect(isRoomsSection('/phong')).toBe(true);
    expect(isRoomsSection('/phong?x=1')).toBe(true);
    expect(isRoomsSection('/co-so/1/phong/2')).toBe(true);
    expect(isRoomsSection('/hop-dong/4/sua')).toBe(true);
    expect(isRoomsSection('/phong-khac')).toBe(false);
    expect(isRoomsSection('/')).toBe(false);
  });
});
