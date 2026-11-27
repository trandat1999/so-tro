import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzDatePickerModule } from 'ng-zorro-antd/date-picker';
import { NzFormModule } from 'ng-zorro-antd/form';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzInputNumberModule } from 'ng-zorro-antd/input-number';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NZ_MODAL_DATA, NzModalRef } from 'ng-zorro-antd/modal';
import { NzRadioModule } from 'ng-zorro-antd/radio';
import { finalize } from 'rxjs';
import { toApiError } from '../../core/api/api-error';
import { applyServerErrors, validateForm } from '../../shared/form/form-errors';
import { FormFieldComponent } from '../../shared/form/form-field.component';
import { vndInputFormatter, vndInputParser } from '../../shared/money/vnd';
import { VndPipe } from '../../shared/money/vnd.pipe';
import { DialogActionsComponent } from '../../shared/ui/dialog-actions.component';
import { PaymentApi } from './payment.api';
import {
  MAX_PAYMENT_NOTE_LENGTH,
  Payment,
  SELECTABLE_PAYMENT_METHODS,
  SelectablePaymentMethod,
} from './payment.models';
import { buildPaymentRequest, paymentAmountValidator } from './payment-request';

export interface RecordPaymentData {
  invoiceId: number;
  roomCode: string;
  /** Mô tả kỳ để hiện đầu hộp thoại, ví dụ "Tháng 11/2026". */
  periodLabel: string;
  outstanding: number;
}

/**
 * Ghi nhận một lần thu tiền cho hóa đơn. Số tiền điền sẵn bằng số còn nợ; thu một phần thì sửa lại.
 * Đóng với kết quả là lần thu vừa ghi.
 */
@Component({
  selector: 'app-record-payment-dialog',
  imports: [
    ReactiveFormsModule,
    NzAlertModule,
    NzDatePickerModule,
    NzFormModule,
    NzInputModule,
    NzInputNumberModule,
    NzRadioModule,
    FormFieldComponent,
    DialogActionsComponent,
    VndPipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './record-payment.dialog.html',
  styleUrl: './record-payment.dialog.scss',
})
export class RecordPaymentDialog {
  private readonly api = inject(PaymentApi);
  private readonly message = inject(NzMessageService);
  protected readonly data = inject<RecordPaymentData>(NZ_MODAL_DATA);
  protected readonly modal = inject<NzModalRef<unknown, Payment>>(NzModalRef);

  protected readonly formatter = vndInputFormatter;
  protected readonly parser = vndInputParser;
  protected readonly methods = SELECTABLE_PAYMENT_METHODS;
  protected readonly maxNote = MAX_PAYMENT_NOTE_LENGTH;
  protected readonly dateTimeFormat = 'dd/MM/yyyy HH:mm';

  protected readonly saving = signal(false);
  /** Lỗi chung từ backend (vượt số nợ, hóa đơn đã chuyển nợ...), hiện ngay trong hộp thoại. */
  protected readonly errorMessage = signal<string | null>(null);

  private readonly openedAt = new Date();

  protected readonly form = inject(NonNullableFormBuilder).group({
    amount: [
      this.data.outstanding as number | null,
      [paymentAmountValidator(this.data.outstanding)],
    ],
    method: ['CASH' as SelectablePaymentMethod],
    paidAt: [this.openedAt as Date | null],
    note: ['', [Validators.maxLength(MAX_PAYMENT_NOTE_LENGTH)]],
  });

  /** Không cho chọn ngày thu ở tương lai. */
  protected readonly disabledDate = (date: Date): boolean => date.getTime() > Date.now();

  protected save(): void {
    if (!validateForm(this.form) || this.saving()) return;
    const value = this.form.getRawValue();
    // Người dùng không đụng đến ô thời điểm thì để hệ thống lấy đúng lúc bấm lưu.
    const changed = value.paidAt?.getTime() !== this.openedAt.getTime();
    const paidAt = changed ? value.paidAt : null;
    this.saving.set(true);
    this.errorMessage.set(null);
    this.api
      .record(this.data.invoiceId, buildPaymentRequest({ ...value, paidAt }))
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (payment) => this.modal.close(payment),
        error: (error: unknown) => {
          const apiError = toApiError(error);
          if (apiError.fieldErrors.length > 0) {
            applyServerErrors(this.form, error, this.message);
          } else {
            this.errorMessage.set(apiError.message);
          }
        },
      });
  }
}
