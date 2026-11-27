import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, finalize, map, shareReplay, tap, throwError } from 'rxjs';
import { API_BASE } from '../api/api-config';
import { APP_PATHS } from '../app-paths';
import { AuthTokens, LoginRequest, Owner, RegisterRequest, TokenResponse } from './auth.models';
import { TokenStorage } from './token-storage';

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

  loadProfile(): Observable<Owner> {
    return this.http.get<Owner>(`${API_BASE}/auth/me`).pipe(tap((owner) => this.owner.set(owner)));
  }

  /**
   * Làm mới access token. Backend xoay vòng refresh token (mỗi token dùng một lần), nên mọi yêu cầu
   * đồng thời phải dùng chung MỘT lần refresh; gọi song song sẽ làm hỏng phiên đăng nhập.
   */
  refresh(): Observable<string> {
    const current = this.tokens();
    if (!current) return throwError(() => new Error('Chưa đăng nhập'));
    if (!this.refreshInFlight$) {
      this.refreshInFlight$ = this.http
        .post<TokenResponse>(`${API_BASE}/auth/refresh`, { refreshToken: current.refreshToken })
        .pipe(
          tap((response) => this.setTokens(response)),
          map((response) => response.accessToken),
          finalize(() => (this.refreshInFlight$ = null)),
          shareReplay(1),
        );
    }
    return this.refreshInFlight$;
  }

  /** Đăng xuất chủ động hoặc khi phiên hết hạn: xóa token và quay về màn hình đăng nhập. */
  logout(returnUrl?: string): void {
    this.storage.clear();
    this.tokens.set(null);
    this.owner.set(null);
    void this.router.navigate([APP_PATHS.login], returnUrl ? { queryParams: { returnUrl } } : {});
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
