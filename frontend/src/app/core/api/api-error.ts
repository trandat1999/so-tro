import { HttpErrorResponse } from '@angular/common/http';

export interface FieldError {
  field: string;
  message: string;
}

/** Định dạng lỗi chuẩn của backend: { code, message (tiếng Việt), fieldErrors }. */
export interface ApiError {
  code: string;
  message: string;
  fieldErrors: FieldError[];
}

const NETWORK_ERROR_MESSAGE = 'Không kết nối được máy chủ. Vui lòng kiểm tra mạng và thử lại.';
const SERVER_ERROR_MESSAGE = 'Hệ thống đang gặp sự cố, vui lòng thử lại sau.';
const UNKNOWN_ERROR_MESSAGE = 'Có lỗi xảy ra, vui lòng thử lại.';
const SESSION_EXPIRED_MESSAGE = 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.';

/** Chuyển bất kỳ lỗi nào (thường là HttpErrorResponse) thành ApiError luôn có thông báo tiếng Việt. */
export function toApiError(error: unknown): ApiError {
  if (!(error instanceof HttpErrorResponse)) {
    return { code: 'UNKNOWN', message: UNKNOWN_ERROR_MESSAGE, fieldErrors: [] };
  }
  const body: unknown = error.error;
  if (isApiErrorBody(body)) {
    return {
      code: body.code,
      message: body.message,
      fieldErrors: Array.isArray(body.fieldErrors) ? body.fieldErrors : [],
    };
  }
  return { code: `HTTP_${error.status}`, message: fallbackMessage(error.status), fieldErrors: [] };
}

function isApiErrorBody(body: unknown): body is ApiError {
  return (
    typeof body === 'object' &&
    body !== null &&
    typeof (body as ApiError).code === 'string' &&
    typeof (body as ApiError).message === 'string'
  );
}

function fallbackMessage(status: number): string {
  if (status === 0) return NETWORK_ERROR_MESSAGE;
  if (status === 401) return SESSION_EXPIRED_MESSAGE;
  if (status >= 500) return SERVER_ERROR_MESSAGE;
  return UNKNOWN_ERROR_MESSAGE;
}
