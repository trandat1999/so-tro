import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { firstValueFrom } from 'rxjs';
import { APP_PATHS, roomDetailPath } from '../../core/app-paths';
import { DisplayDatePipe } from '../../shared/date/display-date.pipe';
import { currentPeriod } from '../../shared/date/period';
import { VndPipe } from '../../shared/money/vnd.pipe';
import { PeriodPickerComponent } from '../../shared/ui/period-picker.component';
import { CollectPayment } from '../invoices/collect-payment.service';
import { CurrentPropertyStore } from '../properties/current-property.store';
import { DashboardApi } from './dashboard.api';
import { DashboardView, buildDashboardView } from './dashboard';

/** Trang chủ: tổng quan của cơ sở đang chọn theo tháng (phòng, tiền thu, phòng nợ, hợp đồng sắp hết hạn). */
@Component({
  selector: 'app-dashboard-page',
  imports: [
    RouterLink,
    NzAlertModule,
    NzButtonModule,
    NzSpinModule,
    DisplayDatePipe,
    PeriodPickerComponent,
    VndPipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './dashboard.page.html',
  styleUrl: './dashboard.page.scss',
})
export class DashboardPage {
  private readonly api = inject(DashboardApi);
  private readonly collectPayment = inject(CollectPayment);
  protected readonly store = inject(CurrentPropertyStore);

  protected readonly period = signal(currentPeriod());
  protected readonly view = signal<DashboardView | null>(null);
  protected readonly loading = signal(false);
  protected readonly loadFailed = signal(false);
  /** Phòng đang tìm hóa đơn để thu tiền (khóa nút để không bấm hai lần). */
  protected readonly collectingRoomId = signal<number | null>(null);

  protected readonly debtsPath = APP_PATHS.debts;
  protected readonly isEmpty = computed(() => {
    const view = this.view();
    return !!view && view.debtRooms.length === 0 && view.expiring.length === 0;
  });

  /** Bỏ qua kết quả của lần tải cũ khi đổi cơ sở hoặc tháng giữa chừng. */
  private loadSeq = 0;

  constructor() {
    effect(() => {
      const propertyId = this.store.currentId();
      const period = this.period();
      untracked(() => void this.load(propertyId, period));
    });
  }

  protected changePeriod(period: string): void {
    this.period.set(period);
  }

  protected reload(): void {
    void this.load(this.store.currentId(), this.period());
  }

  protected roomPath(roomId: number): string {
    return roomDetailPath(this.store.currentId() ?? 0, roomId);
  }

  protected async collect(roomId: number): Promise<void> {
    const propertyId = this.store.currentId();
    if (propertyId === null || this.collectingRoomId() !== null) return;
    this.collectingRoomId.set(roomId);
    try {
      await this.collectPayment.open(propertyId, roomId);
    } finally {
      this.collectingRoomId.set(null);
    }
  }

  private async load(propertyId: number | null, period: string): Promise<void> {
    const seq = ++this.loadSeq;
    this.loadFailed.set(false);
    if (propertyId === null) {
      this.view.set(null);
      this.loading.set(false);
      return;
    }
    this.loading.set(true);
    try {
      const summary = await firstValueFrom(this.api.summary(propertyId, period));
      if (seq === this.loadSeq) this.view.set(buildDashboardView(summary));
    } catch {
      // errorInterceptor đã báo lỗi; hiện nút "Thử lại" để người dùng không bị kẹt.
      if (seq === this.loadSeq) this.loadFailed.set(true);
    } finally {
      if (seq === this.loadSeq) this.loading.set(false);
    }
  }
}
