import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  TemplateRef,
  computed,
  effect,
  inject,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzIconModule } from 'ng-zorro-antd/icon';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NzModalService } from 'ng-zorro-antd/modal';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { firstValueFrom, map } from 'rxjs';
import { toApiError } from '../../core/api/api-error';
import { APP_PATHS } from '../../core/app-paths';
import { periodOrCurrent } from '../../shared/date/period';
import { PeriodPickerComponent } from '../../shared/ui/period-picker.component';
import { CurrentPropertyStore } from '../properties/current-property.store';
import { ROOM_STATUS_LABELS } from '../rooms/room.models';
import { MeterApi, extractMeterWarnings } from './meter.api';
import { MeterWarning } from './meter.models';
import {
  CellErrors,
  MeterCell,
  MeterRow,
  buildBulkPayload,
  buildFocusOrder,
  buildRows,
  cellConsumption,
  formatReading,
  hasErrors,
  isPending,
  mapServerErrors,
  mergeErrors,
  nextCellKey,
  validateCell,
} from './meter-sheet';

type CellEdit = Partial<
  Pick<MeterCell, 'previous' | 'current' | 'replaced' | 'oldFinal' | 'newStart'>
>;

/** Chốt số điện nước hàng loạt cho cơ sở đang chọn: mỗi phòng một thẻ, nhập nhanh bằng bàn phím số. */
@Component({
  selector: 'app-meters-page',
  imports: [
    RouterLink,
    NzAlertModule,
    NzButtonModule,
    NzIconModule,
    NzSpinModule,
    PeriodPickerComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './meters.page.html',
  styleUrl: './meters.page.scss',
})
export class MetersPage {
  private readonly api = inject(MeterApi);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly message = inject(NzMessageService);
  private readonly modal = inject(NzModalService);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  protected readonly store = inject(CurrentPropertyStore);

  private readonly warningsTemplate = viewChild.required<TemplateRef<unknown>>('warningsTemplate');

  protected readonly invoicesPath = APP_PATHS.invoices;
  protected readonly statusLabels = ROOM_STATUS_LABELS;
  protected readonly formatReading = formatReading;

  /** Kỳ lấy từ ?period= (mặc định tháng hiện tại, không cho kỳ tương lai). */
  protected readonly period = toSignal(
    this.route.queryParamMap.pipe(map((params) => periodOrCurrent(params.get('period')))),
    { initialValue: periodOrCurrent(this.route.snapshot.queryParamMap.get('period')) },
  );

  protected readonly rows = signal<MeterRow[]>([]);
  protected readonly loading = signal(false);
  protected readonly loadFailed = signal(false);
  protected readonly saving = signal(false);
  protected readonly savedCount = signal<number | null>(null);
  protected readonly warnings = signal<MeterWarning[]>([]);
  /** Lỗi do backend báo sau lần lưu gần nhất, theo khóa ô; xóa khi ô được sửa. */
  private readonly serverErrors = signal<Record<string, CellErrors>>({});
  protected readonly generalErrors = signal<string[]>([]);

  /** Trạng thái hiển thị của từng ô (lỗi, tiêu thụ), tính một lần cho cả bảng. */
  protected readonly cellState = computed(() => {
    const server = this.serverErrors();
    const state: Record<
      string,
      { errors: CellErrors; invalid: boolean; consumption: number | null }
    > = {};
    for (const row of this.rows()) {
      for (const cell of row.cells) {
        const errors = mergeErrors(validateCell(cell), server[cell.key]);
        state[cell.key] = {
          errors,
          invalid: hasErrors(errors),
          consumption: cellConsumption(cell),
        };
      }
    }
    return state;
  });

  protected readonly pendingCount = computed(
    () =>
      this.rows()
        .flatMap((row) => row.cells)
        .filter(isPending).length,
  );
  protected readonly errorCount = computed(
    () => Object.values(this.cellState()).filter((s) => s.invalid).length,
  );
  protected readonly hasServices = computed(() => this.rows().some((row) => row.cells.length > 0));
  private readonly focusOrder = computed(() => buildFocusOrder(this.rows()));

  /** Chỉ dùng để bỏ qua kết quả của lần tải cũ khi người dùng đổi cơ sở hoặc kỳ giữa chừng. */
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
      untracked(() => void this.load(propertyId, period));
    });
  }

  protected changePeriod(period: string): void {
    void this.router.navigate([], {
      queryParams: { period },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }

  protected reload(): void {
    void this.load(this.store.currentId(), this.period());
  }

  protected edit(cellKey: string, change: CellEdit): void {
    this.rows.update((rows) =>
      rows.map((row) => ({
        ...row,
        cells: row.cells.map((cell) => (cell.key === cellKey ? { ...cell, ...change } : cell)),
      })),
    );
    // Số đã đổi thì lỗi cũ của backend không còn đúng nữa.
    if (this.serverErrors()[cellKey]) {
      this.serverErrors.update(({ [cellKey]: _removed, ...rest }) => rest);
    }
    this.savedCount.set(null);
  }

  protected onInput(
    cellKey: string,
    field: 'previous' | 'current' | 'oldFinal' | 'newStart',
    event: Event,
  ): void {
    this.edit(cellKey, { [field]: (event.target as HTMLInputElement).value });
  }

  protected onReplacedChange(cellKey: string, event: Event): void {
    this.edit(cellKey, { replaced: (event.target as HTMLInputElement).checked });
  }

  /** Enter: sang ô kế tiếp (phòng kế cùng dịch vụ); hết bảng thì dừng ở nút Lưu. */
  protected onEnter(event: Event, cellKey: string): void {
    event.preventDefault();
    const next = nextCellKey(this.focusOrder(), cellKey);
    if (next) {
      this.focusCell(next);
    } else {
      (event.target as HTMLElement).blur();
      this.host.nativeElement.querySelector<HTMLElement>('.save-button')?.focus();
    }
  }

  protected save(): void {
    void this.submit(false);
  }

  private focusCell(key: string): void {
    const input = this.host.nativeElement.querySelector<HTMLInputElement>(
      `[data-cell-key="${key}"]`,
    );
    if (!input) return;
    input.focus();
    input.select();
    // Đưa ô đang nhập ra giữa màn hình để bàn phím điện thoại không che mất.
    input.scrollIntoView?.({ block: 'center', behavior: 'smooth' });
  }

  private async submit(confirmWarnings: boolean): Promise<void> {
    const propertyId = this.store.currentId();
    if (propertyId === null || this.saving()) return;
    const { request, keys } = buildBulkPayload(
      propertyId,
      this.period(),
      this.rows(),
      confirmWarnings,
    );
    if (request.items.length === 0) return;

    this.saving.set(true);
    this.generalErrors.set([]);
    try {
      const response = await firstValueFrom(this.api.saveBulk(request));
      this.savedCount.set(response.savedCount);
      this.serverErrors.set({});
      this.message.success(`Đã lưu ${response.savedCount} chỉ số`);
      await this.load(propertyId, this.period(), true);
    } catch (error) {
      const warnings = extractMeterWarnings(error);
      if (warnings) {
        this.askConfirm(warnings);
      } else {
        this.showFailure(error, keys);
      }
    } finally {
      this.saving.set(false);
    }
  }

  /** Tiêu thụ bất thường: hiện danh sách, chủ trọ xác nhận thì gửi lại cùng dữ liệu kèm confirmWarnings. */
  private askConfirm(warnings: MeterWarning[]): void {
    this.warnings.set(warnings);
    this.modal.confirm({
      nzTitle: 'Tiêu thụ bất thường so với trung bình',
      nzContent: this.warningsTemplate(),
      nzOkText: 'Đúng rồi, vẫn lưu',
      nzCancelText: 'Kiểm tra lại',
      nzCentered: true,
      nzOnOk: () => this.submit(true),
    });
  }

  private showFailure(error: unknown, keys: string[]): void {
    const apiError = toApiError(error);
    if (apiError.fieldErrors.length > 0) {
      const mapped = mapServerErrors(keys, apiError.fieldErrors);
      this.serverErrors.set(mapped.byCell);
      this.generalErrors.set(mapped.general);
      this.message.error(apiError.message);
      this.scrollToFirstError();
    } else {
      // Đã tắt thông báo chung của errorInterceptor cho request này nên tự báo lỗi ở đây.
      this.message.error(apiError.message);
    }
  }

  private scrollToFirstError(): void {
    setTimeout(() => {
      this.host.nativeElement
        .querySelector<HTMLElement>('.cell.has-error')
        ?.scrollIntoView?.({ block: 'center', behavior: 'smooth' });
    });
  }

  private async load(propertyId: number | null, period: string, keepResult = false): Promise<void> {
    const seq = ++this.loadSeq;
    this.loadFailed.set(false);
    this.serverErrors.set({});
    this.generalErrors.set([]);
    if (!keepResult) this.savedCount.set(null);
    if (propertyId === null) {
      this.rows.set([]);
      this.loading.set(false);
      return;
    }
    this.loading.set(true);
    try {
      const sheet = await firstValueFrom(this.api.sheet(propertyId, period));
      if (seq === this.loadSeq) this.rows.set(buildRows(sheet));
    } catch {
      // errorInterceptor đã báo lỗi; hiện nút "Thử lại" để người dùng không bị kẹt.
      if (seq === this.loadSeq) this.loadFailed.set(true);
    } finally {
      if (seq === this.loadSeq) this.loading.set(false);
    }
  }
}
