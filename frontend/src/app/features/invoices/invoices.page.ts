import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzIconModule } from 'ng-zorro-antd/icon';
import { NzPaginationModule } from 'ng-zorro-antd/pagination';
import { NzSelectModule } from 'ng-zorro-antd/select';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { NzTagModule } from 'ng-zorro-antd/tag';
import { firstValueFrom, map } from 'rxjs';
import { APP_PATHS, invoiceDetailPath } from '../../core/app-paths';
import { DisplayDatePipe } from '../../shared/date/display-date.pipe';
import { currentPeriod, formatPeriod, periodOrCurrent } from '../../shared/date/period';
import { VndPipe } from '../../shared/money/vnd.pipe';
import { PeriodPickerComponent } from '../../shared/ui/period-picker.component';
import { CurrentPropertyStore } from '../properties/current-property.store';
import {
  GenerateSummary,
  MissingMeters,
  extractMissingMeters,
  summarizeGenerate,
} from './generate-result';
import { carriedOverLabel, isDebtCarriedOver } from './carried-over';
import { InvoiceApi } from './invoice.api';
import {
  INVOICE_PAGE_SIZE,
  INVOICE_STATUS_COLORS,
  INVOICE_STATUS_FILTERS,
  INVOICE_STATUS_LABELS,
  InvoiceStatusFilter,
  InvoiceSummary,
} from './invoice.models';

function parseStatus(value: string | null): InvoiceStatusFilter {
  return INVOICE_STATUS_FILTERS.some((filter) => filter.value === value)
    ? (value as InvoiceStatusFilter)
    : 'ALL';
}

/** Danh sách hóa đơn của cơ sở đang chọn theo tháng và trạng thái, kèm nút tạo hóa đơn cả tháng. */
@Component({
  selector: 'app-invoices-page',
  imports: [
    FormsModule,
    RouterLink,
    NzAlertModule,
    NzButtonModule,
    NzIconModule,
    NzPaginationModule,
    NzSelectModule,
    NzSpinModule,
    NzTagModule,
    DisplayDatePipe,
    PeriodPickerComponent,
    VndPipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './invoices.page.html',
  styleUrl: './invoices.page.scss',
})
export class InvoicesPage {
  private readonly api = inject(InvoiceApi);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  protected readonly store = inject(CurrentPropertyStore);

  protected readonly metersPath = APP_PATHS.meters;
  protected readonly debtsPath = APP_PATHS.debts;
  protected readonly pageSize = INVOICE_PAGE_SIZE;
  protected readonly statusFilters = INVOICE_STATUS_FILTERS;
  protected readonly statusLabels = INVOICE_STATUS_LABELS;
  protected readonly statusColors = INVOICE_STATUS_COLORS;
  protected readonly formatPeriod = formatPeriod;
  protected readonly detailPath = invoiceDetailPath;

  /** Kỳ và trạng thái lấy từ đường dẫn (?period=&status=) để quay lại hoặc chia sẻ link giữ nguyên bộ lọc. */
  protected readonly period = toSignal(
    this.route.queryParamMap.pipe(map((params) => periodOrCurrent(params.get('period')))),
    { initialValue: periodOrCurrent(this.route.snapshot.queryParamMap.get('period')) },
  );
  protected readonly status = toSignal(
    this.route.queryParamMap.pipe(map((params) => parseStatus(params.get('status')))),
    { initialValue: parseStatus(this.route.snapshot.queryParamMap.get('status')) },
  );

  protected readonly invoices = signal<InvoiceSummary[]>([]);
  protected readonly total = signal(0);
  /** Số trang trên giao diện bắt đầu từ 1 (backend bắt đầu từ 0). */
  protected readonly pageIndex = signal(1);
  protected readonly loading = signal(false);
  protected readonly loadFailed = signal(false);

  protected readonly carriedOverLabel = carriedOverLabel;
  protected readonly isCarried = isDebtCarriedOver;

  protected readonly generating = signal(false);
  protected readonly summary = signal<GenerateSummary | null>(null);
  protected readonly missing = signal<MissingMeters | null>(null);

  protected readonly generateLabel = computed(() =>
    this.period() === currentPeriod()
      ? 'Tạo hóa đơn tháng này'
      : `Tạo hóa đơn ${formatPeriod(this.period()).toLowerCase()}`,
  );

  /** Bỏ qua kết quả của lần tải cũ khi người dùng đổi bộ lọc giữa chừng. */
  private loadSeq = 0;

  constructor() {
    // ?propertyId= (link từ màn hình khác) chọn cơ sở một lần khi mở trang.
    const requested = Number(this.route.snapshot.queryParamMap.get('propertyId'));
    if (requested > 0 && this.store.properties().some((p) => p.id === requested)) {
      this.store.select(requested);
    }
    effect(() => {
      const propertyId = this.store.currentId();
      const period = this.period();
      const status = this.status();
      const page = this.pageIndex();
      untracked(() => void this.load(propertyId, period, status, page));
    });
  }

  protected changePeriod(period: string): void {
    this.clearResult();
    this.setFilter({ period });
  }

  protected changeStatus(status: InvoiceStatusFilter): void {
    this.setFilter({ status: status === 'ALL' ? null : status });
  }

  protected changePage(index: number): void {
    this.pageIndex.set(index);
  }

  protected reload(): void {
    void this.load(this.store.currentId(), this.period(), this.status(), this.pageIndex());
  }

  protected generate(): void {
    void this.runGenerate(false);
  }

  /** Chủ trọ chọn tạo tạm khi còn phòng thiếu chỉ số: hóa đơn không có dòng điện, nước của phòng đó. */
  protected generateWithoutMeters(): void {
    void this.runGenerate(true);
  }

  protected dismissResult(): void {
    this.clearResult();
  }

  private clearResult(): void {
    this.summary.set(null);
    this.missing.set(null);
  }

  private setFilter(filter: { period?: string; status?: string | null }): void {
    this.pageIndex.set(1);
    void this.router.navigate([], {
      queryParams: filter,
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }

  private async runGenerate(allowMissingMeters: boolean): Promise<void> {
    const propertyId = this.store.currentId();
    if (propertyId === null || this.generating()) return;
    const period = this.period();
    this.generating.set(true);
    this.clearResult();
    try {
      const result = await firstValueFrom(
        this.api.generate({ propertyId, period, allowMissingMeters }),
      );
      this.summary.set(summarizeGenerate(result, period));
      this.pageIndex.set(1);
      await this.load(propertyId, period, this.status(), 1);
    } catch (error) {
      // 409 thiếu chỉ số có fieldErrors nên errorInterceptor không báo; các lỗi khác đã được báo sẵn.
      const missing = extractMissingMeters(error);
      if (missing) this.missing.set(missing);
    } finally {
      this.generating.set(false);
    }
  }

  private async load(
    propertyId: number | null,
    period: string,
    status: InvoiceStatusFilter,
    page: number,
  ): Promise<void> {
    const seq = ++this.loadSeq;
    this.loadFailed.set(false);
    if (propertyId === null) {
      this.invoices.set([]);
      this.total.set(0);
      this.loading.set(false);
      return;
    }
    this.loading.set(true);
    try {
      const result = await firstValueFrom(
        this.api.list(propertyId, { period, status }, page - 1, INVOICE_PAGE_SIZE),
      );
      if (seq !== this.loadSeq) return;
      this.invoices.set(result.content);
      this.total.set(result.totalElements);
    } catch {
      // errorInterceptor đã báo lỗi; hiện nút "Thử lại" để người dùng không bị kẹt.
      if (seq === this.loadSeq) this.loadFailed.set(true);
    } finally {
      if (seq === this.loadSeq) this.loading.set(false);
    }
  }
}
