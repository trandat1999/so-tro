import { Injectable } from '@angular/core';
import { AuthTokens } from './auth.models';

const STORAGE_KEY = 'sotro.tokens';

/**
 * Lưu token trong localStorage để giữ đăng nhập khi tải lại trang/đóng tab.
 * Rủi ro: mã XSS đọc được localStorage (xem docs/decisions.md).
 */
@Injectable({ providedIn: 'root' })
export class TokenStorage {
  read(): AuthTokens | null {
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

  write(tokens: AuthTokens): void {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(tokens));
  }

  clear(): void {
    localStorage.removeItem(STORAGE_KEY);
  }
}
