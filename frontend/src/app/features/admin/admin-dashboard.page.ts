import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { firstValueFrom } from 'rxjs';
import { APP_PATHS } from '../../core/app-paths';
import { formatPeriod } from '../../shared/date/period';
import { VndPipe } from '../../shared/money/vnd.pipe';
import { AdminApi } from './admin.api';
import { AdminSummary } from './admin.models';

@Component({
  selector: 'app-admin-dashboard-page',
  imports: [RouterLink, NzAlertModule, NzButtonModule, NzSpinModule, VndPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    .counts {
      display: grid;
      grid-template-columns: repeat(2, 1fr);
      gap: 10px;
      margin-bottom: 16px;
    }
    .count {
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      gap: 2px;
      min-height: 88px;
      padding: 8px;
      text-align: center;
      background: #fff;
      border: 2px solid #d9d9d9;
      border-radius: 12px;
    }
    .count strong {
      font-size: 28px;
      line-height: 1.1;
    }
    .count span {
      font-size: 15px;
    }
    .note {
      margin: 0 0 12px;
      font-size: 15px;
      color: #595959;
    }
    .money-row,
    .month-row {
      display: flex;
      justify-content: space-between;
      gap: 12px;
      padding: 8px 0;
      font-size: 16px;
      border-bottom: 1px solid #f0f0f0;
    }
    .month-row span {
      color: #595959;
    }
    .state {
      display: flex;
      justify-content: center;
      padding: 48px 0;
    }
  `,
  template: `
    <h2 class="panel-title">Tình hình phần mềm</h2>

    @if (loadFailed()) {
      <nz-alert nzType="error" nzShowIcon nzMessage="Không tải được tổng quan" />
      <button nz-button nzType="primary" nzSize="large" type="button" (click)="load()">Thử lại</button>
    } @else if (loading() && !summary()) {
      <div class="state"><nz-spin nzSize="large" nzTip="Đang tải..." /></div>
    } @else if (summary(); as data) {
      <section class="counts" aria-label="Số lượng">
        <div class="count">
          <strong>{{ data.ownerCount }}</strong><span>Chủ trọ</span>
        </div>
        <div class="count">
          <strong>{{ data.ownersJoinedThisMonth }}</strong><span>Mới trong tháng</span>
        </div>
        <div class="count">
          <strong>{{ data.propertyCount }}</strong><span>Nhà trọ</span>
        </div>
        <div class="count">
          <strong>{{ data.rooms.occupied }}/{{ roomTotal(data) }}</strong><span>Phòng đang ở</span>
        </div>
        <div class="count">
          <strong>{{ data.rooms.empty }}</strong><span>Phòng trống</span>
        </div>
        <div class="count">
          <strong>{{ data.rooms.maintenance }}</strong><span>Phòng sửa</span>
        </div>
        <div class="count">
          <strong>{{ data.activeContractCount }}</strong><span>Hợp đồng đang ở</span>
        </div>
        <div class="count">
          <strong>{{ data.tenantCount }}</strong><span>Khách thuê</span>
        </div>
        <div class="count">
          <strong>{{ data.disabledOwnerCount }}</strong><span>Tài khoản đang khóa</span>
        </div>
      </section>

      <section class="panel">
        <h3 class="panel-title">Tiền nhà {{ formatPeriod(data.period) }}</h3>
        <p class="note">
          Đây là tiền chủ trọ đã ghi trong sổ, không phải phí sử dụng phần mềm. Phần mềm chưa thu phí.
        </p>
        <div class="money-row"><span>Phải thu</span><strong>{{ data.billedTotal | vnd }}</strong></div>
        <div class="money-row"><span>Đã thu</span><strong>{{ data.paidTotal | vnd }}</strong></div>
        <div class="money-row"><span>Còn nợ</span><strong>{{ data.outstandingTotal | vnd }}</strong></div>
        <a nz-button nzType="primary" nzSize="large" [routerLink]="ownersPath">Xem từng chủ trọ</a>
      </section>

      <section class="panel">
        <h3 class="panel-title">6 tháng gần đây</h3>
        @for (month of data.months; track month.period) {
          <div class="month-row">
            <span>{{ formatPeriod(month.period) }}</span>
            <strong>Thu {{ month.paidTotal | vnd }} / {{ month.billedTotal | vnd }}</strong>
          </div>
        }
      </section>
    }
  `,
})
export class AdminDashboardPage {
  private readonly api = inject(AdminApi);

  protected readonly formatPeriod = formatPeriod;
  protected readonly ownersPath = APP_PATHS.adminOwners;
  protected readonly summary = signal<AdminSummary | null>(null);
  protected readonly loading = signal(false);
  protected readonly loadFailed = signal(false);

  constructor() {
    void this.load();
  }

  protected roomTotal(data: AdminSummary): number {
    return data.rooms.empty + data.rooms.occupied + data.rooms.maintenance;
  }

  protected async load(): Promise<void> {
    this.loading.set(true);
    this.loadFailed.set(false);
    try {
      this.summary.set(await firstValueFrom(this.api.summary()));
    } catch {
      this.loadFailed.set(true);
    } finally {
      this.loading.set(false);
    }
  }
}
