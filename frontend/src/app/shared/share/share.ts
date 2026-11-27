import { publicInvoicePath } from '../../core/app-paths';

/** Nội dung chia sẻ qua Web Share API. */
export interface SharePayload {
  title: string;
  text: string;
  url: string;
}

/**
 * Kết quả chia sẻ:
 * - shared: đã mở bảng chia sẻ của điện thoại và người dùng chọn xong
 * - copied: máy không có Web Share nên đã chép đường dẫn vào bộ nhớ tạm
 * - cancelled: người dùng đóng bảng chia sẻ (không phải lỗi)
 * - failed: không chia sẻ được và cũng không chép được
 */
export type ShareResult = 'shared' | 'copied' | 'cancelled' | 'failed';

/** Đường dẫn công khai của hóa đơn: {origin}/xem-hoa-don/{token}. */
export function publicInvoiceUrl(origin: string, token: string): string {
  return `${origin.replace(/\/+$/, '')}${publicInvoicePath(token)}`;
}

/**
 * Chép văn bản vào bộ nhớ tạm. Ưu tiên Clipboard API (cần HTTPS); nếu không có thì dùng cách cũ
 * (textarea ẩn + execCommand) để vẫn chạy được trên trình duyệt cũ và khi test.
 */
export async function copyText(
  text: string,
  nav: Pick<Navigator, 'clipboard'> | undefined = typeof navigator === 'undefined'
    ? undefined
    : navigator,
  doc: Document | undefined = typeof document === 'undefined' ? undefined : document,
): Promise<boolean> {
  try {
    if (nav?.clipboard?.writeText) {
      await nav.clipboard.writeText(text);
      return true;
    }
  } catch {
    // Rơi xuống cách chép cũ bên dưới.
  }
  if (!doc) return false;
  const area = doc.createElement('textarea');
  area.value = text;
  area.setAttribute('readonly', '');
  area.style.position = 'fixed';
  area.style.opacity = '0';
  doc.body.appendChild(area);
  area.select();
  try {
    return doc.execCommand('copy');
  } catch {
    return false;
  } finally {
    area.remove();
  }
}

/**
 * Chia sẻ đường dẫn bằng Web Share API (bảng chia sẻ của điện thoại, chọn Zalo...). Không có Web Share
 * thì chép đường dẫn để chủ trọ tự dán vào Zalo.
 */
export async function shareLink(
  payload: SharePayload,
  nav: Pick<Navigator, 'share' | 'canShare' | 'clipboard'> | undefined = typeof navigator ===
  'undefined'
    ? undefined
    : navigator,
): Promise<ShareResult> {
  if (nav && typeof nav.share === 'function' && canShare(nav, payload)) {
    try {
      await nav.share(payload);
      return 'shared';
    } catch (error) {
      if (error instanceof DOMException && error.name === 'AbortError') return 'cancelled';
      // Lỗi khác (ví dụ không được phép): thử chép đường dẫn thay thế.
    }
  }
  return (await copyText(payload.url, nav)) ? 'copied' : 'failed';
}

function canShare(nav: Pick<Navigator, 'canShare'>, payload: SharePayload): boolean {
  return typeof nav.canShare !== 'function' || nav.canShare(payload);
}
