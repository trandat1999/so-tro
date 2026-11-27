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
import { VndPipe } from '../../shared/money/vnd.pipe';
import { CurrentPropertyStore } from '../properties/current-property.store';
import { CollectPayment } from './collect-payment.service';
import { sortDebts, totalDebt } from './debts';
import { InvoiceApi } from './invoice.api';
import { RoomDebt } from './invoice.models';

/** Danh sách phòng đang nợ của cơ sở đang chọn, nợ nhiều nhất trước. */
@Component({
  selector: 'app-debts-page',
  imports: [RouterLink, NzAlertModule, NzButtonModule, NzSpinModule, VndPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './debts.page.html',
  styleUrl: './debts.page.scss',
})
export class DebtsPage {
  private readonly api = inject(InvoiceApi);
  private readonly collectPayment = inject(CollectPayment);
  protected readonly store = inject(CurrentPropertyStore);

  protected readonly debts = signal<RoomDebt[]>([]);
  /** Phòng đang tìm hóa đơn để thu tiền (khóa nút để không bấm hai lần). */
  protected readonly collectingRoomId = signal<number | null>(null);
  protected readonly loading = signal(false);
  protected readonly loadFailed = signal(false);

  protected readonly rows = computed(() =>
    sortDebts(this.debts()).map((debt) => ({
      debt,
      roomLink: roomDetailPath(this.store.currentId() ?? 0, debt.roomId),
    })),
  );
  protected readonly total = computed(() => totalDebt(this.debts()));
  protected readonly roomsPath = APP_PATHS.rooms;
  protected readonly invoicesPath = APP_PATHS.invoices;

  private loadSeq = 0;

  constructor() {
    effect(() => {
      const propertyId = this.store.currentId();
      untracked(() => void this.load(propertyId));
    });
  }

  protected reload(): void {
    void this.load(this.store.currentId());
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

  private async load(propertyId: number | null): Promise<void> {
    const seq = ++this.loadSeq;
    this.loadFailed.set(false);
    if (propertyId === null) {
      this.debts.set([]);
      this.loading.set(false);
      return;
    }
    this.loading.set(true);
    try {
      const debts = await firstValueFrom(this.api.debts(propertyId));
      if (seq !== this.loadSeq) return;
      this.debts.set(debts);
    } catch {
      // errorInterceptor đã báo lỗi; hiện nút "Thử lại" để người dùng không bị kẹt.
      if (seq === this.loadSeq) this.loadFailed.set(true);
    } finally {
      if (seq === this.loadSeq) this.loading.set(false);
    }
  }
}
