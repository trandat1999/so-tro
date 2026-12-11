import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { isAdminApiUrl, isPublicAdminUrl } from '../../core/api/api-config';
import { APP_PATHS } from '../../core/app-paths';
import { AdminAuthService } from './admin-auth.service';

/** Gắn token quản trị và làm mới khi hết hạn. Không đụng phiên chủ trọ. */
export const adminAuthInterceptor: HttpInterceptorFn = (req, next) => {
  if (!isAdminApiUrl(req.url) || isPublicAdminUrl(req.url)) {
    return next(req);
  }

  const admin = inject(AdminAuthService);
  const router = inject(Router);
  const endSession = () => {
    admin.clear();
    void router.navigateByUrl(APP_PATHS.adminLogin);
  };
  const token = admin.accessToken();
  const authorized = token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;

  return next(authorized).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse) || error.status !== 401 || !admin.hasRefreshToken()) {
        if (error instanceof HttpErrorResponse && error.status === 401) endSession();
        return throwError(() => error);
      }
      return admin.refresh().pipe(
        catchError((refreshError: unknown) => {
          endSession();
          return throwError(() => refreshError);
        }),
        switchMap((newToken) =>
          next(req.clone({ setHeaders: { Authorization: `Bearer ${newToken}` } })),
        ),
      );
    }),
  );
};
