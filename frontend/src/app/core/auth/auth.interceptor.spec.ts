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
});
