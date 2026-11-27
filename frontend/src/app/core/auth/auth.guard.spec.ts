import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  RouterStateSnapshot,
  UrlTree,
  provideRouter,
} from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { authGuard, guestGuard } from './auth.guard';
import { TokenStorage } from './token-storage';

function runGuard(guard: typeof authGuard, url = '/phong') {
  return TestBed.runInInjectionContext(() =>
    guard({} as ActivatedRouteSnapshot, { url } as RouterStateSnapshot),
  );
}

describe('auth guards', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
  });

  afterEach(() => localStorage.clear());

  describe('authGuard', () => {
    it('redirects to login and remembers the target when not signed in', () => {
      const result = runGuard(authGuard, '/cai-dat') as UrlTree;
      expect(result.toString()).toBe('/dang-nhap?returnUrl=%2Fcai-dat');
    });

    it('allows navigation when tokens are stored', () => {
      TestBed.inject(TokenStorage).write({ accessToken: 'a', refreshToken: 'r' });
      expect(runGuard(authGuard)).toBe(true);
    });
  });

  describe('guestGuard', () => {
    it('allows the login page for guests', () => {
      expect(runGuard(guestGuard)).toBe(true);
    });

    it('sends signed-in users to the home page', () => {
      TestBed.inject(TokenStorage).write({ accessToken: 'a', refreshToken: 'r' });
      expect((runGuard(guestGuard) as UrlTree).toString()).toBe('/phong');
    });
  });
});
