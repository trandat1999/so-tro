import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzIconModule } from 'ng-zorro-antd/icon';
import { NzSelectModule } from 'ng-zorro-antd/select';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { APP_PATHS } from '../core/app-paths';
import { AuthService } from '../core/auth/auth.service';
import { CurrentPropertyStore } from '../features/properties/current-property.store';
import { InstallBannerComponent } from './install-banner.component';

/** Màn hình thuộc mục menu "Phòng" dù đường dẫn không bắt đầu bằng /phong: chi tiết phòng và form hợp đồng. */
export function isRoomsSection(url: string): boolean {
  const path = url.split(/[?#]/)[0];
  return (
    path === APP_PATHS.rooms ||
    path.startsWith(APP_PATHS.rooms + '/') ||
    path.startsWith('/co-so/') ||
    path.startsWith('/hop-dong/')
  );
}

/**
 * Khung chung sau khi đăng nhập: thanh trên (tên app, chọn cơ sở, đăng xuất),
 * nội dung, và thanh menu dưới cùng cho điện thoại.
 */
@Component({
  selector: 'app-shell',
  imports: [
    FormsModule,
    InstallBannerComponent,
    RouterLink,
    RouterLinkActive,
    RouterOutlet,
    NzAlertModule,
    NzButtonModule,
    NzIconModule,
    NzSelectModule,
    NzSpinModule,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './shell.component.html',
  styleUrl: './shell.component.scss',
})
export class ShellComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly store = inject(CurrentPropertyStore);

  protected readonly paths = APP_PATHS;
  protected readonly loadFailed = signal(false);
  private readonly url = toSignal(
    this.router.events.pipe(
      filter((e): e is NavigationEnd => e instanceof NavigationEnd),
      map((e) => e.urlAfterRedirects),
    ),
    { initialValue: this.router.url },
  );
  protected readonly roomsActive = computed(() => isRoomsSection(this.url()));

  ngOnInit(): void {
    void this.load();
  }

  protected async load(): Promise<void> {
    this.loadFailed.set(false);
    try {
      await this.store.load();
    } catch {
      // errorInterceptor đã báo lỗi; hiện nút "Thử lại" thay vì để màn hình trống.
      this.loadFailed.set(true);
    }
  }

  protected logout(): void {
    this.auth.logout();
  }
}
