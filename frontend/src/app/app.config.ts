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
import { NZ_DATE_LOCALE, provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { provideNzIcons } from 'ng-zorro-antd/icon';
import { routes } from './app.routes';
import { errorInterceptor } from './core/api/error.interceptor';
import { authInterceptor } from './core/auth/auth.interceptor';
import { APP_ICONS } from './core/ui/app-icons';

// Giao diện 100% tiếng Việt: dữ liệu locale cho pipe của Angular (ngày, số), ng-zorro và date-fns.
registerLocaleData(localeVi);

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    // errorInterceptor ngoài cùng: chỉ báo lỗi cuối cùng, sau khi authInterceptor đã thử refresh token.
    provideHttpClient(withInterceptors([errorInterceptor, authInterceptor])),
    provideServiceWorker('ngsw-worker.js', {
      enabled: !isDevMode(),
      registrationStrategy: 'registerWhenStable:30000',
    }),
    { provide: LOCALE_ID, useValue: 'vi' },
    provideNzI18n(vi_VN),
    { provide: NZ_DATE_LOCALE, useValue: dateFnsVi },
    provideNzIcons(APP_ICONS),
  ],
};
