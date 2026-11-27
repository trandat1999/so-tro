import { APP_PATHS } from '../../core/app-paths';

/** Chỉ cho quay lại đường dẫn nội bộ của app, tránh bị lợi dụng để chuyển sang trang lạ. */
export function safeReturnUrl(raw: string | null): string {
  return raw && raw.startsWith('/') && !raw.startsWith('//') ? raw : APP_PATHS.rooms;
}
