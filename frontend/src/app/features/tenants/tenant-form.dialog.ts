import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { NzCheckboxModule } from 'ng-zorro-antd/checkbox';
import { NzFormModule } from 'ng-zorro-antd/form';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzInputNumberModule } from 'ng-zorro-antd/input-number';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NZ_MODAL_DATA, NzModalRef } from 'ng-zorro-antd/modal';
import { finalize } from 'rxjs';
import { applyServerErrors, validateForm } from '../../shared/form/form-errors';
import { FormFieldComponent } from '../../shared/form/form-field.component';
import { PHONE_ERROR_MESSAGE, PHONE_PATTERN } from '../../shared/form/validators';
import { DialogActionsComponent } from '../../shared/ui/dialog-actions.component';
import { TenantApi } from './tenant.api';
import { Tenant } from './tenant.models';
import {
  ID_NUMBER_PATTERN,
  buildTenantRequest,
  normalizeIdNumber,
  tenantToFormValue,
} from './tenant-request';

export interface TenantFormData {
  /** Bỏ trống khi thêm mới. */
  tenant?: Tenant;
}

function idNumberValidator(control: AbstractControl<string>): ValidationErrors | null {
  const value = normalizeIdNumber(control.value ?? '');
  return value === '' || ID_NUMBER_PATTERN.test(value) ? null : { pattern: true };
}

/** Form thêm/sửa khách thuê. Dùng ở trang Khách thuê và ngay trong form tạo hợp đồng. */
@Component({
  selector: 'app-tenant-form-dialog',
  imports: [
    ReactiveFormsModule,
    NzCheckboxModule,
    NzFormModule,
    NzInputModule,
    NzInputNumberModule,
    FormFieldComponent,
    DialogActionsComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form nz-form nzLayout="vertical" [formGroup]="form" (ngSubmit)="save()">
      <app-form-field label="Họ và tên" [control]="form.controls.fullName" [required]="true">
        <input nz-input nzSize="large" formControlName="fullName" autocomplete="off" />
      </app-form-field>
      <app-form-field
        label="Số điện thoại"
        [control]="form.controls.phone"
        [patternMessage]="phoneError"
      >
        <input
          nz-input
          nzSize="large"
          formControlName="phone"
          type="tel"
          inputmode="tel"
          autocomplete="off"
        />
      </app-form-field>
      <app-form-field
        label="Số CCCD"
        [control]="form.controls.idNumber"
        [hint]="idNumberHint"
        patternMessage="CCCD gồm 9 hoặc 12 chữ số"
      >
        <input
          nz-input
          nzSize="large"
          formControlName="idNumber"
          inputmode="numeric"
          autocomplete="off"
          [placeholder]="data.tenant?.idNumberMasked ?? ''"
        />
      </app-form-field>
      @if (data.tenant?.idNumberMasked) {
        <label nz-checkbox formControlName="clearIdNumber" class="clear-id">
          Xóa số CCCD đã lưu
        </label>
      }
      <app-form-field label="Quê quán" [control]="form.controls.hometown">
        <input nz-input nzSize="large" formControlName="hometown" autocomplete="off" />
      </app-form-field>
      <app-form-field label="Năm sinh" [control]="form.controls.birthYear">
        <nz-input-number
          nzSize="large"
          formControlName="birthYear"
          [nzMin]="1900"
          [nzMax]="2100"
          [nzPrecision]="0"
          [nzControls]="false"
          nzPlaceHolder="Ví dụ: 1995"
        />
      </app-form-field>
      <app-form-field label="Ghi chú" [control]="form.controls.note">
        <textarea nz-input nzSize="large" formControlName="note" rows="2"></textarea>
      </app-form-field>
      <app-dialog-actions [saving]="saving()" (cancelled)="modal.close()" />
    </form>
  `,
  styles: `
    .clear-id {
      display: block;
      margin: -8px 0 16px;
      font-size: 16px;
    }
  `,
})
export class TenantFormDialog {
  private readonly api = inject(TenantApi);
  private readonly message = inject(NzMessageService);
  protected readonly data = inject<TenantFormData>(NZ_MODAL_DATA);
  protected readonly modal = inject<NzModalRef<unknown, Tenant>>(NzModalRef);

  protected readonly phoneError = PHONE_ERROR_MESSAGE;
  protected readonly saving = signal(false);
  protected readonly idNumberHint = this.data.tenant?.idNumberMasked
    ? `Đang lưu: ${this.data.tenant.idNumberMasked}. Để trống nếu không đổi.`
    : 'Không bắt buộc. Gồm 9 hoặc 12 chữ số; chỉ mình bạn xem được.';

  private readonly initial = tenantToFormValue(this.data.tenant);
  protected readonly form = inject(NonNullableFormBuilder).group({
    fullName: [this.initial.fullName, [Validators.required, Validators.maxLength(100)]],
    phone: [this.initial.phone, [Validators.pattern(PHONE_PATTERN), Validators.maxLength(20)]],
    idNumber: [this.initial.idNumber, [idNumberValidator]],
    clearIdNumber: [this.initial.clearIdNumber],
    hometown: [this.initial.hometown, [Validators.maxLength(255)]],
    birthYear: [
      this.initial.birthYear as number | null,
      [Validators.min(1900), Validators.max(2100)],
    ],
    note: [this.initial.note, [Validators.maxLength(500)]],
  });

  constructor() {
    // Chọn "xóa CCCD" thì khóa ô nhập số mới để không gửi mâu thuẫn.
    this.form.controls.clearIdNumber.valueChanges.pipe(takeUntilDestroyed()).subscribe((clear) => {
      const idNumber = this.form.controls.idNumber;
      if (clear) {
        idNumber.setValue('');
        idNumber.disable();
      } else {
        idNumber.enable();
      }
    });
  }

  protected save(): void {
    if (!validateForm(this.form) || this.saving()) return;
    const request = buildTenantRequest(this.form.getRawValue());
    const existing = this.data.tenant;
    const call = existing ? this.api.update(existing.id, request) : this.api.create(request);

    this.saving.set(true);
    call.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: (saved) => this.modal.close(saved),
      error: (error: unknown) => applyServerErrors(this.form, error, this.message),
    });
  }
}
