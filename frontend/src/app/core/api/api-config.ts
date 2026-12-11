import { HttpContextToken } from '@angular/common/http';

/**
 * Tiền tố chung của API. Dùng đường dẫn tương đối: khi dev, proxy.conf.json chuyển /api sang backend;
 * khi deploy, Nginx làm việc đó. Không hard-code địa chỉ backend ở bất kỳ đâu khác.
 */
export const API_BASE = '/api/v1';

/**
 * Đặt true trong HttpContext của request mà màn hình tự xử lý lỗi (ví dụ 409 kèm cảnh báo cần xác nhận),
 * để errorInterceptor không hiện thêm thông báo lỗi chung.
 */
export const SKIP_ERROR_TOAST = new HttpContextToken<boolean>(() => false);

// /public/: endpoint khách thuê xem hóa đơn, không cần đăng nhập nên không gắn Bearer và không refresh.
const PUBLIC_AUTH_PATHS = [
  '/auth/login',
  '/auth/register',
  '/auth/refresh',
  '/auth/logout',
  '/auth/forgot-password',
  '/auth/reset-password',
  '/public/',
];

export function isApiUrl(url: string): boolean {
  return url.startsWith(`${API_BASE}/`);
}

export function isAdminApiUrl(url: string): boolean {
  return url.startsWith(`${API_BASE}/admin/`);
}

const PUBLIC_ADMIN_PATHS = ['/admin/login', '/admin/refresh', '/admin/logout'];

export function isPublicAdminUrl(url: string): boolean {
  return PUBLIC_ADMIN_PATHS.some((path) => url.startsWith(`${API_BASE}${path}`));
}

/** Các endpoint công khai (đăng nhập/đăng ký/làm mới token, hóa đơn công khai): không gắn Bearer và không tự refresh khi lỗi 401. */
export function isPublicAuthUrl(url: string): boolean {
  return PUBLIC_AUTH_PATHS.some((path) => url.startsWith(`${API_BASE}${path}`));
}
