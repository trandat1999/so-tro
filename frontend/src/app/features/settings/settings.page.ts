import { ChangeDetectionStrategy, Component, OnInit, inject } from '@angular/core';
import { AuthService } from '../../core/auth/auth.service';
import { LegalLinksComponent } from '../legal/legal-links.component';
import { PropertyListComponent } from '../properties/property-list.component';
import { ChangePasswordComponent } from './change-password.component';
import { ServiceListComponent } from './services/service-list.component';

/** Cài đặt: tài khoản, danh sách cơ sở (kèm thông tin ngân hàng) và dịch vụ/đơn giá. */
@Component({
  selector: 'app-settings-page',
  imports: [PropertyListComponent, ServiceListComponent, ChangePasswordComponent, LegalLinksComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2 class="title">Cài đặt</h2>
    <app-property-list />
    <app-service-list />
    @if (auth.owner(); as owner) {
      <section class="panel">
        <h2 class="panel-title">Tài khoản</h2>
        <p class="row-line">{{ owner.name }} - {{ owner.phone }}</p>
        <app-legal-links />
      </section>
    }
    <app-change-password />
  `,
})
export class SettingsPage implements OnInit {
  protected readonly auth = inject(AuthService);

  ngOnInit(): void {
    // Thông tin tài khoản chỉ để hiển thị; lỗi (đã được báo chung) không chặn các phần khác.
    if (!this.auth.owner()) this.auth.loadProfile().subscribe({ error: () => undefined });
  }
}
