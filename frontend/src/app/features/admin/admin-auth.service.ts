import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, finalize, map, shareReplay, tap } from 'rxjs';
import { API_BASE } from '../../core/api/api-config';
import { AuthTokens, TokenResponse } from '../../core/auth/auth.models';

const STORAGE_KEY = 'sotro.admin.tokens';

@Injectable({ providedIn: 'root' })
export class AdminAuthService {
  private readonly http = inject(HttpClient);
  private readonly tokens = signal<AuthTokens | null>(readTokens());
  private refreshInFlight: Observable<string> | null = null;

  isAuthenticated(): boolean {
    return this.tokens() !== null;
  }

  accessToken(): string | null {
    return this.tokens()?.accessToken ?? null;
  }

  hasRefreshToken(): boolean {
    return !!this.tokens()?.refreshToken;
  }

  login(phone: string, password: string): Observable<void> {
    return this.http
      .post<TokenResponse>(`${API_BASE}/admin/login`, { phone, password })
      .pipe(tap((response) => this.store(response)), map(() => undefined));
  }

  refresh(): Observable<string> {
    if (this.refreshInFlight) return this.refreshInFlight;
    const refreshToken = this.tokens()?.refreshToken;
    if (!refreshToken) {
      this.clear();
      throw new Error('Không có phiên quản trị');
    }
    this.refreshInFlight = this.http
      .post<TokenResponse>(`${API_BASE}/admin/refresh`, { refreshToken })
      .pipe(
        tap((response) => this.store(response)),
        map((response) => response.accessToken),
        finalize(() => {
          this.refreshInFlight = null;
        }),
        shareReplay(1),
      );
    return this.refreshInFlight;
  }

  logout(): void {
    const refreshToken = this.tokens()?.refreshToken;
    this.clear();
    if (refreshToken) {
      this.http.post(`${API_BASE}/admin/logout`, { refreshToken }).subscribe({ error: () => undefined });
    }
  }

  clear(): void {
    this.tokens.set(null);
    localStorage.removeItem(STORAGE_KEY);
  }

  private store(response: TokenResponse): void {
    const tokens = { accessToken: response.accessToken, refreshToken: response.refreshToken };
    this.tokens.set(tokens);
    localStorage.setItem(STORAGE_KEY, JSON.stringify(tokens));
  }
}

function readTokens(): AuthTokens | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as Partial<AuthTokens>;
    return parsed.accessToken && parsed.refreshToken
      ? { accessToken: parsed.accessToken, refreshToken: parsed.refreshToken }
      : null;
  } catch {
    return null;
  }
}
