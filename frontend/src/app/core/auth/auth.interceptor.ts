import {
  HttpContextToken,
  HttpErrorResponse,
  HttpInterceptorFn,
  HttpRequest,
} from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { isAdminApiUrl, isApiUrl, isPublicAuthUrl } from '../api/api-config';
import { AuthService } from './auth.service';

/** Đánh dấu yêu cầu đã được gửi lại sau khi refresh, để không refresh lặp vô hạn. */
const RETRIED_AFTER_REFRESH = new HttpContextToken<boolean>(() => false);

function withBearer(req: HttpRequest<unknown>, token: string): HttpRequest<unknown> {
  return req.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
}

function isUnauthorized(error: unknown): boolean {
  return error instanceof HttpErrorResponse && error.status === 401;
}

function isAccountDisabled(error: unknown): boolean {
  return (
    error instanceof HttpErrorResponse &&
    error.status === 403 &&
    (error.error as { code?: string } | null)?.code === 'ACCOUNT_DISABLED'
  );
}

/**
 * Gắn Bearer token cho API. Khi gặp 401:
 * - nếu token đã được làm mới trong lúc yêu cầu này đang bay (access token hiện tại khác token đã gửi) thì chỉ
 *   gửi lại bằng token mới, KHÔNG refresh thêm;
 * - ngược lại refresh MỘT lần (mọi yêu cầu 401 đồng thời dùng chung lần refresh đó) rồi gửi lại đúng một lần.
 * Nếu refresh bị server từ chối (kể cả REFRESH_TOKEN_REUSED) hoặc lần gửi lại vẫn 401 thì kết thúc phiên đúng
 * một lần, không thử tiếp.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!isApiUrl(req.url) || isPublicAuthUrl(req.url) || isAdminApiUrl(req.url)) {
    return next(req);
  }

  const auth = inject(AuthService);
  const router = inject(Router);
  const endSession = () => auth.expireSession(router.url);

  const token = auth.accessToken();
  const authorized = token ? withBearer(req, token) : req;

  const retryWith = (newToken: string) => {
    const retry = req.clone({ context: req.context.set(RETRIED_AFTER_REFRESH, true) });
    return next(withBearer(retry, newToken)).pipe(
      catchError((retryError: unknown) => {
        if (isUnauthorized(retryError)) endSession();
        return throwError(() => retryError);
      }),
    );
  };

  return next(authorized).pipe(
    catchError((error: unknown) => {
      if (isAccountDisabled(error)) {
        endSession();
        return throwError(() => error);
      }
      if (
        !isUnauthorized(error) ||
        req.context.get(RETRIED_AFTER_REFRESH) ||
        !auth.hasRefreshToken()
      ) {
        if (isUnauthorized(error)) endSession();
        return throwError(() => error);
      }

      // Đã có lần refresh khác hoàn tất sau khi yêu cầu này được gửi: dùng token mới, không refresh nữa.
      const current = auth.accessToken();
      if (current && current !== token) {
        return retryWith(current);
      }

      return auth.refresh().pipe(
        catchError((refreshError: unknown) => {
          // Chỉ kết thúc phiên khi server từ chối refresh token; mất mạng thì giữ nguyên phiên.
          if (
            refreshError instanceof HttpErrorResponse &&
            refreshError.status >= 400 &&
            refreshError.status < 500
          ) {
            endSession();
          }
          return throwError(() => error);
        }),
        switchMap((newToken) => retryWith(newToken)),
      );
    }),
  );
};
