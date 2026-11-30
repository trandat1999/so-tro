import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';
import { TokenStorage } from './token-storage';

const NEW_TOKENS = {
  accessToken: 'access-2',
  refreshToken: 'refresh-2',
  tokenType: 'Bearer',
  expiresIn: 900,
};

describe('authInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let storage: TokenStorage;
  let navigate: ReturnType<typeof vi.spyOn>;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    storage = TestBed.inject(TokenStorage);
    storage.write({ accessToken: 'access-1', refreshToken: 'refresh-1' });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
    navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
  });

  afterEach(() => {
    backend.verify();
    localStorage.clear();
  });

  it('attaches the Bearer token to API requests', () => {
    http.get('/api/v1/properties').subscribe();
    const req = backend.expectOne('/api/v1/properties');
    expect(req.request.headers.get('Authorization')).toBe('Bearer access-1');
    req.flush({});
  });

  it('does not attach a token to login, register or refresh', () => {
    http.post('/api/v1/auth/login', {}).subscribe();
    const req = backend.expectOne('/api/v1/auth/login');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });

  it('does not attach a token to the public invoice endpoint', () => {
    http.get('/api/v1/public/invoices/tok').subscribe();
    const req = backend.expectOne('/api/v1/public/invoices/tok');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });

  it('refreshes once on 401 and retries the request with the new token', () => {
    let result: unknown;
    http.get('/api/v1/properties').subscribe((value) => (result = value));

    backend.expectOne('/api/v1/properties').flush({}, { status: 401, statusText: 'Unauthorized' });
    const refresh = backend.expectOne('/api/v1/auth/refresh');
    expect(refresh.request.body).toEqual({ refreshToken: 'refresh-1' });
    refresh.flush(NEW_TOKENS);

    const retry = backend.expectOne('/api/v1/properties');
    expect(retry.request.headers.get('Authorization')).toBe('Bearer access-2');
    retry.flush({ ok: true });

    expect(result).toEqual({ ok: true });
    expect(storage.read()).toEqual({ accessToken: 'access-2', refreshToken: 'refresh-2' });
  });

  it('shares ONE refresh between concurrent 401s (refresh tokens are single-use)', () => {
    http.get('/api/v1/properties').subscribe();
    http.get('/api/v1/services').subscribe();

    backend.expectOne('/api/v1/properties').flush({}, { status: 401, statusText: 'Unauthorized' });
    backend.expectOne('/api/v1/services').flush({}, { status: 401, statusText: 'Unauthorized' });

    backend.expectOne('/api/v1/auth/refresh').flush(NEW_TOKENS);

    backend.expectOne('/api/v1/properties').flush({});
    backend.expectOne('/api/v1/services').flush({});
  });

  it('does not loop when the retried request is still 401: ends the session', () => {
    let status: number | undefined;
    http.get('/api/v1/properties').subscribe({ error: (e) => (status = e.status) });

    backend.expectOne('/api/v1/properties').flush({}, { status: 401, statusText: 'Unauthorized' });
    backend.expectOne('/api/v1/auth/refresh').flush(NEW_TOKENS);
    backend.expectOne('/api/v1/properties').flush({}, { status: 401, statusText: 'Unauthorized' });

    // backend.verify() in afterEach fails if a second refresh or retry was attempted.
    expect(status).toBe(401);
    expect(storage.read()).toBeNull();
    expect(TestBed.inject(AuthService).isAuthenticated()).toBe(false);
    expect(navigate).toHaveBeenCalled();
  });

  it('ends the session without retrying when the refresh token is rejected', () => {
    let status: number | undefined;
    http.get('/api/v1/properties').subscribe({ error: (e) => (status = e.status) });

    backend.expectOne('/api/v1/properties').flush({}, { status: 401, statusText: 'Unauthorized' });
    backend
      .expectOne('/api/v1/auth/refresh')
      .flush(
        { code: 'REFRESH_TOKEN_INVALID', message: 'x' },
        { status: 401, statusText: 'Unauthorized' },
      );

    expect(status).toBe(401);
    expect(storage.read()).toBeNull();
    expect(navigate).toHaveBeenCalled();
    // Phiên đã bị từ chối thì không cần gọi thu hồi token.
    backend.expectNone('/api/v1/auth/logout');
  });

  it('keeps the session when the refresh fails only because of the network', () => {
    http.get('/api/v1/properties').subscribe({ error: () => undefined });

    backend.expectOne('/api/v1/properties').flush({}, { status: 401, statusText: 'Unauthorized' });
    backend.expectOne('/api/v1/auth/refresh').error(new ProgressEvent('error'));

    expect(storage.read()).not.toBeNull();
    expect(navigate).not.toHaveBeenCalled();
  });

  it('passes through non-401 errors untouched', () => {
    let status: number | undefined;
    http.get('/api/v1/properties').subscribe({ error: (e) => (status = e.status) });

    backend.expectOne('/api/v1/properties').flush({}, { status: 409, statusText: 'Conflict' });

    expect(status).toBe(409);
    expect(storage.read()).not.toBeNull();
  });

  it('revokes the refresh token on user logout without a Bearer header, then clears the session', () => {
    TestBed.inject(AuthService).logout();

    const req = backend.expectOne('/api/v1/auth/logout');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ refreshToken: 'refresh-1' });
    expect(req.request.headers.has('Authorization')).toBe(false);
    expect(storage.read()).toBeNull();
    expect(navigate).toHaveBeenCalled();
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('still logs out locally when the revoke request fails', () => {
    TestBed.inject(AuthService).logout();

    backend.expectOne('/api/v1/auth/logout').error(new ProgressEvent('error'));

    expect(storage.read()).toBeNull();
    expect(navigate).toHaveBeenCalled();
  });

  describe('single-flight refresh', () => {
    const unauthorized = { status: 401, statusText: 'Unauthorized' };

    it('sends exactly ONE refresh for many concurrent 401s and retries all with the new token', () => {
      const results: unknown[] = [];
      for (const url of ['/api/v1/a', '/api/v1/b', '/api/v1/c']) {
        http.get(url).subscribe((value) => results.push(value));
      }
      for (const url of ['/api/v1/a', '/api/v1/b', '/api/v1/c']) {
        backend.expectOne(url).flush({}, unauthorized);
      }

      const refreshes = backend.match('/api/v1/auth/refresh');
      expect(refreshes).toHaveLength(1);
      refreshes[0].flush(NEW_TOKENS);

      for (const url of ['/api/v1/a', '/api/v1/b', '/api/v1/c']) {
        const retry = backend.expectOne(url);
        expect(retry.request.headers.get('Authorization')).toBe('Bearer access-2');
        retry.flush({ url });
      }
      expect(results).toHaveLength(3);
    });

    it('does not refresh again for a late 401 of a request sent with the already replaced token', () => {
      http.get('/api/v1/slow').subscribe({ error: () => undefined });
      http.get('/api/v1/fast').subscribe();

      backend.expectOne('/api/v1/fast').flush({}, unauthorized);
      backend.expectOne('/api/v1/auth/refresh').flush(NEW_TOKENS);
      backend.expectOne('/api/v1/fast').flush({});

      // Yêu cầu chậm được gửi bằng access-1, trả 401 sau khi refresh đã xong.
      backend.expectOne('/api/v1/slow').flush({}, unauthorized);
      backend.expectNone('/api/v1/auth/refresh');
      const retry = backend.expectOne('/api/v1/slow');
      expect(retry.request.headers.get('Authorization')).toBe('Bearer access-2');
      retry.flush({});
    });

    it('logs out exactly once when the refresh is rejected as REFRESH_TOKEN_REUSED', () => {
      const statuses: number[] = [];
      for (const url of ['/api/v1/a', '/api/v1/b', '/api/v1/c']) {
        http.get(url).subscribe({ error: (e) => statuses.push(e.status) });
      }
      for (const url of ['/api/v1/a', '/api/v1/b', '/api/v1/c']) {
        backend.expectOne(url).flush({}, unauthorized);
      }
      backend
        .expectOne('/api/v1/auth/refresh')
        .flush({ code: 'REFRESH_TOKEN_REUSED', message: 'x' }, unauthorized);

      expect(statuses).toEqual([401, 401, 401]);
      expect(storage.read()).toBeNull();
      expect(navigate).toHaveBeenCalledTimes(1);
      // Không thử lại, không gọi thu hồi, không refresh lần hai (backend.verify ở afterEach).
      backend.expectNone('/api/v1/auth/logout');

      // Một yêu cầu mới sau khi đã đăng xuất không refresh và không điều hướng thêm.
      http.get('/api/v1/d').subscribe({ error: () => undefined });
      backend.expectOne('/api/v1/d').flush({}, unauthorized);
      expect(navigate).toHaveBeenCalledTimes(1);
    });

    it('reuses the token another tab already refreshed instead of calling refresh', () => {
      http.get('/api/v1/properties').subscribe();
      // Tab khác làm mới xong trong lúc yêu cầu này đang bay: localStorage đã có token mới.
      storage.write({ accessToken: 'access-other', refreshToken: 'refresh-other' });

      backend.expectOne('/api/v1/properties').flush({}, unauthorized);

      backend.expectNone('/api/v1/auth/refresh');
      const retry = backend.expectOne('/api/v1/properties');
      expect(retry.request.headers.get('Authorization')).toBe('Bearer access-other');
      retry.flush({});
      expect(TestBed.inject(AuthService).accessToken()).toBe('access-other');
    });

    it('does not call refresh when localStorage already holds a newer refresh token (storage event)', () => {
      const auth = TestBed.inject(AuthService);
      storage.write({ accessToken: 'access-other', refreshToken: 'refresh-other' });
      window.dispatchEvent(new StorageEvent('storage', { key: 'sotro.tokens' }));
      expect(auth.accessToken()).toBe('access-other');

      http.get('/api/v1/properties').subscribe();
      const first = backend.expectOne('/api/v1/properties');
      expect(first.request.headers.get('Authorization')).toBe('Bearer access-other');
      first.flush({}, unauthorized);

      // Token đã là token mới nhất: chỉ khi đó mới refresh, và dùng refresh token của tab khác.
      const refresh = backend.expectOne('/api/v1/auth/refresh');
      expect(refresh.request.body).toEqual({ refreshToken: 'refresh-other' });
      refresh.flush(NEW_TOKENS);
      backend.expectOne('/api/v1/properties').flush({});
    });

    it('goes to login once when another tab logs out', () => {
      const auth = TestBed.inject(AuthService);
      storage.clear();
      window.dispatchEvent(new StorageEvent('storage', { key: 'sotro.tokens' }));

      expect(auth.isAuthenticated()).toBe(false);
      expect(navigate).toHaveBeenCalledTimes(1);
    });

    it('re-reads localStorage inside the Web Lock before refreshing', async () => {
      const request = vi.fn(async (_name: string, callback: () => Promise<unknown>) => {
        // Trong lúc chờ khóa, tab khác đã làm mới xong.
        storage.write({ accessToken: 'access-other', refreshToken: 'refresh-other' });
        return callback();
      });
      Object.defineProperty(navigator, 'locks', { value: { request }, configurable: true });
      try {
        let result: unknown;
        http.get('/api/v1/properties').subscribe((value) => (result = value));
        backend.expectOne('/api/v1/properties').flush({}, unauthorized);
        await new Promise((resolve) => setTimeout(resolve));

        expect(request).toHaveBeenCalledTimes(1);
        backend.expectNone('/api/v1/auth/refresh');
        const retry = backend.expectOne('/api/v1/properties');
        expect(retry.request.headers.get('Authorization')).toBe('Bearer access-other');
        retry.flush({ ok: true });
        expect(result).toEqual({ ok: true });
      } finally {
        delete (navigator as unknown as Record<string, unknown>)['locks'];
      }
    });
  });
});
