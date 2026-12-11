import { registerLocaleData } from '@angular/common';
import localeVi from '@angular/common/locales/vi';
import {
  ApplicationConfig,
  LOCALE_ID,
  isDevMode,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { provideServiceWorker } from '@angular/service-worker';
import { vi as dateFnsVi } from 'date-fns/locale/vi';
import { provideNzDateFnsAdapter } from 'ng-zorro-antd/core/time';
import { provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { routes } from './app.routes';
import { errorInterceptor } from './core/api/error.interceptor';
import { authInterceptor } from './core/auth/auth.interceptor';
import { adminAuthInterceptor } from './features/admin/admin-auth.interceptor';
import { provideAppUi } from './core/ui/ui.providers';

// Giao diện 100% tiếng Việt: dữ liệu locale cho pipe của Angular (ngày, số), ng-zorro và date-fns.
registerLocaleData(localeVi);

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    // errorInterceptor ngoài cùng: chỉ báo lỗi cuối cùng, sau khi authInterceptor đã thử refresh token.
    provideHttpClient(withInterceptors([errorInterceptor, adminAuthInterceptor, authInterceptor])),
    provideServiceWorker('ngsw-worker.js', {
      enabled: !isDevMode(),
      registrationStrategy: 'registerWhenStable:30000',
    }),
    { provide: LOCALE_ID, useValue: 'vi' },
    provideNzI18n(vi_VN),
    // Ô chọn ngày của ng-zorro 22 bắt buộc có adapter; dùng date-fns (đã có sẵn) với locale tiếng Việt.
    // Adapter cũng là nơi đặt NZ_DATE_LOCALE nên không khai báo token này riêng nữa.
    provideNzDateFnsAdapter({ locale: dateFnsVi }),
    provideAppUi(),
  ],
};
