import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { NzDatePickerModule } from 'ng-zorro-antd/date-picker';
import { NzFormModule } from 'ng-zorro-antd/form';
import { NzInputNumberModule } from 'ng-zorro-antd/input-number';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NZ_MODAL_DATA, NzModalRef } from 'ng-zorro-antd/modal';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { catchError, debounceTime, finalize, of, switchMap, tap } from 'rxjs';
import { DISPLAY_DATE_FORMAT, parseIsoDate, toIsoDate } from '../../shared/date/dates';
import { applyServerErrors, validateForm } from '../../shared/form/form-errors';
import { FormFieldComponent } from '../../shared/form/form-field.component';
import { vndInputFormatter, vndInputParser } from '../../shared/money/vnd';
import { VndPipe } from '../../shared/money/vnd.pipe';
import { DialogActionsComponent } from '../../shared/ui/dialog-actions.component';
import { ContractApi } from './contract.api';
import { Contract, Settlement } from './contract.models';
import { SETTLEMENT_NOTE, describeRefund } from './settlement';

export interface EndContractData {
  contract: Contract;
}

const PREVIEW_DEBOUNCE_MS = 250;

/**
 * Kết thúc hợp đồng: chọn ngày trả phòng và chi phí khác, xem quyết toán trước khi xác nhận.
 * Đóng với kết quả là hợp đồng đã kết thúc.
 */
@Component({
  selector: 'app-end-contract-dialog',
  imports: [
    ReactiveFormsModule,
    NzDatePickerModule,
    NzFormModule,
    NzInputNumberModule,
    NzSpinModule,
    FormFieldComponent,
    DialogActionsComponent,
    VndPipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './end-contract.dialog.html',
  styleUrl: './end-contract.dialog.scss',
})
export class EndContractDialog {
  private readonly api = inject(ContractApi);
  private readonly message = inject(NzMessageService);
  private readonly data = inject<EndContractData>(NZ_MODAL_DATA);
  protected readonly modal = inject<NzModalRef<unknown, Contract>>(NzModalRef);

  protected readonly contract = this.data.contract;
  protected readonly dateFormat = DISPLAY_DATE_FORMAT;
  protected readonly formatter = vndInputFormatter;
  protected readonly parser = vndInputParser;
  protected readonly note = SETTLEMENT_NOTE;

  protected readonly saving = signal(false);
  protected readonly previewing = signal(false);
  protected readonly settlement = signal<Settlement | null>(null);
  protected readonly refund = computed(() => {
    const settlement = this.settlement();
    return settlement ? describeRefund(settlement) : null;
  });

  private readonly startDate = parseIsoDate(this.contract.startDate);

  protected readonly form = inject(NonNullableFormBuilder).group({
    // Mặc định hôm nay; nếu hợp đồng bắt đầu trong tương lai thì lấy ngày bắt đầu.
    endDate: [this.defaultEndDate(), [Validators.required]],
    otherCharges: [0 as number | null, [Validators.required, Validators.min(0)]],
  });

  /** Không cho chọn ngày trả trước ngày bắt đầu hợp đồng. */
  protected readonly disabledDate = (date: Date): boolean => date < this.startDate;

  constructor() {
    this.form.valueChanges
      .pipe(
        // Quyết toán cũ không còn đúng ngay khi người dùng đổi số liệu.
        tap(() => this.settlement.set(null)),
        debounceTime(PREVIEW_DEBOUNCE_MS),
        switchMap(() => this.loadPreview()),
        takeUntilDestroyed(),
      )
      .subscribe((settlement) => this.settlement.set(settlement));
    // Xem trước lần đầu với giá trị mặc định.
    this.loadPreview()
      .pipe(takeUntilDestroyed())
      .subscribe((settlement) => this.settlement.set(settlement));
  }

  protected confirm(): void {
    if (!validateForm(this.form) || this.saving()) return;
    const { endDate, otherCharges } = this.form.getRawValue();
    this.saving.set(true);
    this.api
      .end(this.contract.id, { endDate: toIsoDate(endDate), otherCharges: otherCharges ?? 0 })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (ended) => this.modal.close(ended),
        error: (error: unknown) => applyServerErrors(this.form, error, this.message),
      });
  }

  private loadPreview() {
    const { endDate, otherCharges } = this.form.getRawValue();
    if (!endDate || this.form.invalid) return of(null);
    this.previewing.set(true);
    return this.api.settlement(this.contract.id, toIsoDate(endDate), otherCharges ?? 0).pipe(
      // Lỗi đã được errorInterceptor báo; không có quyết toán thì nút xác nhận vẫn bị khóa.
      catchError(() => of(null)),
      finalize(() => this.previewing.set(false)),
    );
  }

  private defaultEndDate(): Date {
    const start = parseIsoDate(this.data.contract.startDate);
    const today = new Date();
    return today < start ? start : today;
  }
}
