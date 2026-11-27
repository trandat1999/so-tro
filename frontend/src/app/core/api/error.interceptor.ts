import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { NzMessageService } from 'ng-zorro-antd/message';
import { catchError, throwError } from 'rxjs';
import { SKIP_ERROR_TOAST, isApiUrl } from './api-config';
import { toApiError } from './api-error';

/**
 * Hiển thị thông báo tiếng Việt cho mọi lỗi API. Đặt ngoài cùng (trước auth interceptor) để chỉ báo
 * lỗi cuối cùng, sau khi đã thử refresh token.
 * Lỗi kiểm tra dữ liệu (có fieldErrors) không hiện thông báo chung: form hiển thị cạnh từng trường.
 */
export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const message = inject(NzMessageService);
  return next(req).pipe(
    catchError((error: unknown) => {
      if (
        error instanceof HttpErrorResponse &&
        isApiUrl(req.url) &&
        !req.context.get(SKIP_ERROR_TOAST)
      ) {
        const apiError = toApiError(error);
        if (apiError.fieldErrors.length === 0) {
          message.error(apiError.message);
        }
      }
      return throwError(() => error);
    }),
  );
};
