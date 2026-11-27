import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { APP_PATHS } from '../app-paths';
import { AuthService } from './auth.service';

/** Chặn các màn hình cần đăng nhập; chuyển về trang đăng nhập và nhớ lại trang đang vào. */
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.isAuthenticated()
    ? true
    : router.createUrlTree([APP_PATHS.login], { queryParams: { returnUrl: state.url } });
};

/** Dành cho trang đăng nhập/đăng ký: nếu đã đăng nhập thì vào thẳng trang chủ. */
export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.isAuthenticated() ? router.createUrlTree([APP_PATHS.rooms]) : true;
};
