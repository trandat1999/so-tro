/**
 * Tiền tố chung của API. Dùng đường dẫn tương đối: khi dev, proxy.conf.json chuyển /api sang backend;
 * khi deploy, Nginx làm việc đó. Không hard-code địa chỉ backend ở bất kỳ đâu khác.
 */
export const API_BASE = '/api/v1';

const PUBLIC_AUTH_PATHS = ['/auth/login', '/auth/register', '/auth/refresh'];

export function isApiUrl(url: string): boolean {
  return url.startsWith(`${API_BASE}/`);
}

/** Các endpoint đăng nhập/đăng ký/làm mới token: không gắn Bearer và không tự refresh khi lỗi 401. */
export function isPublicAuthUrl(url: string): boolean {
  return PUBLIC_AUTH_PATHS.some((path) => url.startsWith(`${API_BASE}${path}`));
}
