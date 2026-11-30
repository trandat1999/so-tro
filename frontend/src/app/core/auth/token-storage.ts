import { Injectable } from '@angular/core';
import { AuthTokens } from './auth.models';

/** Khóa localStorage; AuthService nghe sự kiện storage theo khóa này để đồng bộ giữa các tab. */
export const TOKEN_STORAGE_KEY = 'sotro.tokens';

/**
 * Lưu token trong localStorage để giữ đăng nhập khi tải lại trang/đóng tab.
 * Rủi ro: mã XSS đọc được localStorage (xem docs/decisions.md).
 */
@Injectable({ providedIn: 'root' })
export class TokenStorage {
  read(): AuthTokens | null {
    try {
      const raw = localStorage.getItem(TOKEN_STORAGE_KEY);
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
    localStorage.setItem(TOKEN_STORAGE_KEY, JSON.stringify(tokens));
  }

  clear(): void {
    localStorage.removeItem(TOKEN_STORAGE_KEY);
  }
}
