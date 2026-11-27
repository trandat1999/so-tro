import {
  HttpContextToken,
  HttpErrorResponse,
  HttpInterceptorFn,
  HttpRequest,
} from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { isApiUrl, isPublicAuthUrl } from '../api/api-config';
import { AuthService } from './auth.service';

/** Đánh dấu yêu cầu đã được gửi lại sau khi refresh, để không refresh lặp vô hạn. */
const RETRIED_AFTER_REFRESH = new HttpContextToken<boolean>(() => false);

function withBearer(req: HttpRequest<unknown>, token: string): HttpRequest<unknown> {
  return req.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
}

function isUnauthorized(error: unknown): boolean {
  return error instanceof HttpErrorResponse && error.status === 401;
}

/**
 * Gắn Bearer token cho API. Khi gặp 401: refresh MỘT lần rồi gửi lại yêu cầu đúng một lần.
 * Nếu refresh hoặc lần gửi lại vẫn bị 401 thì kết thúc phiên đăng nhập, không thử tiếp.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!isApiUrl(req.url) || isPublicAuthUrl(req.url)) {
    return next(req);
  }

  const auth = inject(AuthService);
  const router = inject(Router);
  const endSession = () => auth.logout(router.url, false);

  const token = auth.accessToken();
  const authorized = token ? withBearer(req, token) : req;

  return next(authorized).pipe(
    catchError((error: unknown) => {
      if (
        !isUnauthorized(error) ||
        req.context.get(RETRIED_AFTER_REFRESH) ||
        !auth.hasRefreshToken()
      ) {
        if (isUnauthorized(error)) endSession();
        return throwError(() => error);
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
        switchMap((newToken) => {
          const retry = req.clone({ context: req.context.set(RETRIED_AFTER_REFRESH, true) });
          return next(withBearer(retry, newToken)).pipe(
            catchError((retryError: unknown) => {
              if (isUnauthorized(retryError)) endSession();
              return throwError(() => retryError);
            }),
          );
        }),
      );
    }),
  );
};
