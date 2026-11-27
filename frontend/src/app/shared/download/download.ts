import { HttpErrorResponse } from '@angular/common/http';
import { ApiError, toApiError } from '../../core/api/api-error';

/**
 * Lấy tên file từ header Content-Disposition (ưu tiên filename*=UTF-8''..., sau đó filename="...").
 * Thiếu header, hoặc tên không dùng được thì trả về tên dự phòng. Luôn bỏ đường dẫn thư mục để
 * tên lạ như "../x.csv" không thể ghi ra ngoài thư mục tải về.
 */
export function fileNameFromContentDisposition(header: string | null, fallback: string): string {
  if (!header) return fallback;
  const extended = /filename\*\s*=\s*(?:UTF-8|utf-8)''([^;]+)/.exec(header);
  const plain = /filename\s*=\s*(?:"([^"]*)"|([^;]+))/.exec(header);
  let name: string | null = null;
  if (extended) {
    try {
      name = decodeURIComponent(extended[1].trim());
    } catch {
      name = null;
    }
  }
  if (!name && plain) name = (plain[1] ?? plain[2] ?? '').trim();
  const clean = (name ?? '').split(/[\\/]/).pop()?.trim() ?? '';
  return clean !== '' ? clean : fallback;
}

/** Cho người dùng tải một blob về máy (tạo liên kết tạm rồi bấm). Cần trình duyệt, nên truyền document để test. */
export function saveBlob(
  blob: Blob,
  fileName: string,
  doc: Document = document,
  urls: Pick<typeof URL, 'createObjectURL' | 'revokeObjectURL'> = URL,
): void {
  const url = urls.createObjectURL(blob);
  const link = doc.createElement('a');
  link.href = url;
  link.download = fileName;
  link.style.display = 'none';
  doc.body.appendChild(link);
  link.click();
  link.remove();
  // Thu hồi sau một nhịp để trình duyệt kịp bắt đầu tải.
  setTimeout(() => urls.revokeObjectURL(url), 0);
}

/**
 * Lỗi của request tải file có body là Blob (responseType 'blob'), nên đọc ra JSON { code, message }
 * của backend để hiện thông báo tiếng Việt đúng.
 */
export async function apiErrorFromBlobError(error: unknown): Promise<ApiError> {
  if (error instanceof HttpErrorResponse && error.error instanceof Blob) {
    try {
      const body: unknown = JSON.parse(await error.error.text());
      return toApiError(
        new HttpErrorResponse({
          error: body,
          status: error.status,
          statusText: error.statusText,
          url: error.url ?? undefined,
        }),
      );
    } catch {
      return toApiError(
        new HttpErrorResponse({ status: error.status, statusText: error.statusText }),
      );
    }
  }
  return toApiError(error);
}
