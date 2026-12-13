import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { InstallPromptService } from '../core/pwa/install-prompt.service';

/** Banner nhỏ mời cài app lên màn hình chính (chỉ hiện khi trình duyệt cho phép, tắt được). */
@Component({
  selector: 'app-install-banner',
  imports: [NzButtonModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (install.canInstall()) {
      <section class="banner" role="region" aria-label="Cài đặt ứng dụng">
        <p class="text">Cài Sổ Trọ lên màn hình chính để mở nhanh như một ứng dụng.</p>
        <div class="actions">
          <button
            nz-button
            nzType="primary"
            nzSize="large"
            type="button"
            (click)="install.install()"
          >
            Cài đặt ứng dụng
          </button>
          <button nz-button nzSize="large" type="button" (click)="install.dismiss()">Để sau</button>
        </div>
      </section>
    }
  `,
  styles: `
    .banner {
      margin-bottom: 16px;
      padding: 12px 16px;
      background: var(--st-primary-soft, #e5f4ec);
      border: 1px solid #9ed4bc;
      border-radius: 12px;
    }
    .text {
      margin: 0 0 8px;
      font-size: 17px;
    }
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: 8px;
    }
  `,
})
export class InstallBannerComponent {
  protected readonly install = inject(InstallPromptService);
}
