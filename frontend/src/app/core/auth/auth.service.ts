import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import {
  Observable,
  defer,
  finalize,
  firstValueFrom,
  from,
  map,
  of,
  shareReplay,
  tap,
  throwError,
} from 'rxjs';
import { API_BASE, SKIP_ERROR_TOAST } from '../api/api-config';
import { APP_PATHS } from '../app-paths';
import {
  AuthTokens,
  ChangePasswordRequest,
  ForgotPasswordResponse,
  LoginRequest,
  Owner,
  RegisterRequest,
  ResetPasswordRequest,
  TokenResponse,
} from './auth.models';
import { TOKEN_STORAGE_KEY, TokenStorage } from './token-storage';

/** Tên khóa Web Locks: chỉ một tab được refresh tại một thời điểm. */
const REFRESH_LOCK_NAME = 'sotro-token-refresh';

/** Trạng thái đăng nhập của chủ trọ: token, hồ sơ, đăng nhập/đăng ký/đăng xuất và làm mới token. */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly storage = inject(TokenStorage);

  private readonly tokens = signal<AuthTokens | null>(this.storage.read());
  private refreshInFlight$: Observable<string> | null = null;

  readonly isAuthenticated = computed(() => this.tokens() !== null);
  readonly owner = signal<Owner | null>(null);

  constructor() {
    // Tab khác đăng nhập/làm mới/đăng xuất thì tab này cập nhật theo localStorage,
    // để không dùng lại refresh token cũ (backend coi dùng lại token đã xoay vòng là bị đánh cắp).
    if (typeof window !== 'undefined') {
      window.addEventListener('storage', (event) => {
        if (event.key === TOKEN_STORAGE_KEY || event.key === null) this.syncFromStorage();
      });
    }
  }

  accessToken(): string | null {
    return this.tokens()?.accessToken ?? null;
  }

  hasRefreshToken(): boolean {
    return this.tokens() !== null;
  }

  login(request: LoginRequest): Observable<void> {
    return this.http
      .post<TokenResponse>(`${API_BASE}/auth/login`, request)
      .pipe(this.storeTokens());
  }

  register(request: RegisterRequest): Observable<void> {
    return this.http
      .post<TokenResponse>(`${API_BASE}/auth/register`, request)
      .pipe(this.storeTokens());
  }

  /** Đổi mật khẩu khi đang đăng nhập. Server cấp phiên mới và đăng xuất các thiết bị khác. */
  changePassword(request: ChangePasswordRequest): Observable<void> {
    return this.http
      .post<TokenResponse>(`${API_BASE}/auth/change-password`, request)
      .pipe(this.storeTokens());
  }

  forgotPassword(phone: string): Observable<ForgotPasswordResponse> {
    return this.http.post<ForgotPasswordResponse>(`${API_BASE}/auth/forgot-password`, { phone });
  }

  /** Đặt mật khẩu mới bằng mã 6 số và đăng nhập luôn. */
  resetPassword(request: ResetPasswordRequest): Observable<void> {
    return this.http
      .post<TokenResponse>(`${API_BASE}/auth/reset-password`, request)
      .pipe(this.storeTokens());
  }

  loadProfile(): Observable<Owner> {
    return this.http.get<Owner>(`${API_BASE}/auth/me`).pipe(tap((owner) => this.owner.set(owner)));
  }

  /**
   * Làm mới access token. Backend xoay vòng refresh token (mỗi token dùng một lần) và thu hồi TOÀN BỘ
   * phiên nếu thấy token cũ bị dùng lại (401 REFRESH_TOKEN_REUSED). Vì vậy:
   * - mọi yêu cầu đồng thời dùng chung MỘT lần refresh (observable dùng chung);
   * - nhiều tab: chạy trong Web Lock (nếu trình duyệt có) và đọc lại localStorage ngay trước khi gọi;
   *   nếu tab khác đã làm mới rồi thì dùng token mới đó, không gọi refresh nữa.
   */
  refresh(): Observable<string> {
    if (!this.tokens()) return throwError(() => new Error('Chưa đăng nhập'));
    if (!this.refreshInFlight$) {
      const attemptedWith = this.tokens()!.refreshToken;
      this.refreshInFlight$ = defer(() => this.withRefreshLock(attemptedWith)).pipe(
        finalize(() => (this.refreshInFlight$ = null)),
        shareReplay(1),
      );
    }
    return this.refreshInFlight$;
  }

  /**
   * Kết thúc phiên khi server từ chối (401): chỉ làm một lần dù nhiều yêu cầu cùng lỗi,
   * để không điều hướng/đăng xuất lặp. Đã đăng xuất rồi thì bỏ qua.
   */
  expireSession(returnUrl?: string): void {
    if (!this.tokens()) return;
    this.logout(returnUrl, false);
  }

  /**
   * Đăng xuất: xóa token và quay về màn hình đăng nhập.
   * Đăng xuất chủ động (`revoke` mặc định true) còn báo backend thu hồi refresh token; việc này chạy ngầm,
   * lỗi mạng cũng không chặn đăng xuất. Khi phiên đã hết hạn thì gọi với revoke=false (token vô hiệu rồi).
   */
  logout(returnUrl?: string, revoke = true): void {
    const refreshToken = this.tokens()?.refreshToken;
    if (revoke && refreshToken) {
      this.http
        .post(
          `${API_BASE}/auth/logout`,
          { refreshToken },
          { context: new HttpContext().set(SKIP_ERROR_TOAST, true) },
        )
        .subscribe({ error: () => undefined });
    }
    this.storage.clear();
    this.tokens.set(null);
    this.owner.set(null);
    void this.router.navigate([APP_PATHS.login], returnUrl ? { queryParams: { returnUrl } } : {});
  }

  /** Một lần refresh thật sự: dùng token mới của tab khác nếu có, ngược lại gọi API. */
  private refreshOnce(attemptedWith: string): Observable<string> {
    const stored = this.storage.read();
    if (!stored) {
      // Tab khác đã đăng xuất.
      this.syncFromStorage();
      return throwError(() => new Error('Chưa đăng nhập'));
    }
    if (stored.refreshToken !== attemptedWith) {
      this.tokens.set(stored);
      return of(stored.accessToken);
    }
    return this.http
      .post<TokenResponse>(`${API_BASE}/auth/refresh`, { refreshToken: stored.refreshToken })
      .pipe(
        tap((response) => this.setTokens(response)),
        map((response) => response.accessToken),
      );
  }

  /** Chạy trong Web Lock (nếu có) để hai tab không refresh cùng lúc; đọc lại localStorage khi đã giữ khóa. */
  private withRefreshLock(attemptedWith: string): Observable<string> {
    const locks = typeof navigator === 'undefined' ? undefined : navigator.locks;
    if (!locks) return this.refreshOnce(attemptedWith);
    return from(
      locks.request(REFRESH_LOCK_NAME, () => firstValueFrom(this.refreshOnce(attemptedWith))),
    );
  }
  private syncFromStorage(): void {
    const stored = this.storage.read();
    this.tokens.set(stored);
    if (!stored) {
      this.owner.set(null);
      void this.router.navigate([APP_PATHS.login]);
    }
  }

  private storeTokens() {
    return (source: Observable<TokenResponse>): Observable<void> =>
      source.pipe(
        tap((response) => this.setTokens(response)),
        map(() => undefined),
      );
  }

  private setTokens(response: TokenResponse): void {
    const tokens: AuthTokens = {
      accessToken: response.accessToken,
      refreshToken: response.refreshToken,
    };
    this.storage.write(tokens);
    this.tokens.set(tokens);
  }
}
