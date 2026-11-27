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
import { APP_PATHS, invoiceDetailPath, roomDetailPath } from '../../core/app-paths';
import { formatPeriod } from '../../shared/date/period';
import { VndPipe } from '../../shared/money/vnd.pipe';
import { CurrentPropertyStore } from '../properties/current-property.store';
import { latestOutstandingInvoiceByRoom, sortDebts, totalDebt } from './debts';
import { InvoiceApi } from './invoice.api';
import { InvoiceSummary, RoomDebt } from './invoice.models';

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
  protected readonly store = inject(CurrentPropertyStore);

  protected readonly debts = signal<RoomDebt[]>([]);
  private readonly latest = signal<Map<number, InvoiceSummary>>(new Map());
  protected readonly loading = signal(false);
  protected readonly loadFailed = signal(false);

  protected readonly rows = computed(() =>
    sortDebts(this.debts()).map((debt) => {
      const invoice = this.latest().get(debt.roomId) ?? null;
      return {
        debt,
        invoice,
        periodLabel: invoice ? formatPeriod(invoice.period) : null,
        // Có hóa đơn chưa thu thì mở thẳng để thu tiền; không thì về chi tiết phòng.
        link: invoice
          ? invoiceDetailPath(invoice.id)
          : roomDetailPath(this.store.currentId() ?? 0, debt.roomId),
      };
    }),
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
      const [debts, outstanding] = await Promise.all([
        firstValueFrom(this.api.debts(propertyId)),
        firstValueFrom(this.api.listOutstanding(propertyId)),
      ]);
      if (seq !== this.loadSeq) return;
      this.debts.set(debts);
      this.latest.set(latestOutstandingInvoiceByRoom(outstanding));
    } catch {
      // errorInterceptor đã báo lỗi; hiện nút "Thử lại" để người dùng không bị kẹt.
      if (seq === this.loadSeq) this.loadFailed.set(true);
    } finally {
      if (seq === this.loadSeq) this.loading.set(false);
    }
  }
}
