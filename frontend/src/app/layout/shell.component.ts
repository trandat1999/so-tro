import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzIconModule } from 'ng-zorro-antd/icon';
import { NzSelectModule } from 'ng-zorro-antd/select';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { APP_PATHS } from '../core/app-paths';
import { AuthService } from '../core/auth/auth.service';
import { CurrentPropertyStore } from '../features/properties/current-property.store';
import { InstallBannerComponent } from './install-banner.component';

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
  protected readonly store = inject(CurrentPropertyStore);

  protected readonly paths = APP_PATHS;
  protected readonly loadFailed = signal(false);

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
