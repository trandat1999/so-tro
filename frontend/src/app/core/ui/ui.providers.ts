import { EnvironmentProviders, importProvidersFrom, makeEnvironmentProviders } from '@angular/core';
import { provideNzIcons } from 'ng-zorro-antd/icon';
import { NzModalModule } from 'ng-zorro-antd/modal';
import { APP_ICONS } from './app-icons';

/**
 * Các provider ng-zorro mà service dùng chung cần (NzModalService không tự có sẵn ở root)
 * cùng icon đang dùng. Dùng cả trong app.config và trong test.
 */
export function provideAppUi(): EnvironmentProviders {
  return makeEnvironmentProviders([importProvidersFrom(NzModalModule), provideNzIcons(APP_ICONS)]);
}
