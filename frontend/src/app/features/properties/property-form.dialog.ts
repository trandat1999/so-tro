import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { NzFormModule } from 'ng-zorro-antd/form';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NZ_MODAL_DATA, NzModalRef } from 'ng-zorro-antd/modal';
import { finalize } from 'rxjs';
import { applyServerErrors, validateForm } from '../../shared/form/form-errors';
import { FormFieldComponent } from '../../shared/form/form-field.component';
import { DialogActionsComponent } from '../../shared/ui/dialog-actions.component';
import { PropertyApi } from './property.api';
import { Property, PropertyRequest } from './property.models';

export interface PropertyFormData {
  /** Bỏ trống khi thêm mới. */
  property?: Property;
}

/** Form thêm/sửa cơ sở, kèm thông tin ngân hàng để sau này tạo mã QR thanh toán. */
@Component({
  selector: 'app-property-form-dialog',
  imports: [
    ReactiveFormsModule,
    NzFormModule,
    NzInputModule,
    FormFieldComponent,
    DialogActionsComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form nz-form nzLayout="vertical" [formGroup]="form" (ngSubmit)="save()">
      <app-form-field label="Tên cơ sở" [control]="form.controls.name" [required]="true">
        <input
          nz-input
          nzSize="large"
          formControlName="name"
          placeholder="Ví dụ: Dãy trọ Tiên Sơn"
        />
      </app-form-field>
      <app-form-field label="Địa chỉ" [control]="form.controls.address">
        <input nz-input nzSize="large" formControlName="address" autocomplete="street-address" />
      </app-form-field>
      <app-form-field label="Ngân hàng" [control]="form.controls.bankName">
        <input
          nz-input
          nzSize="large"
          formControlName="bankName"
          placeholder="Ví dụ: Vietcombank"
        />
      </app-form-field>
      <app-form-field label="Số tài khoản" [control]="form.controls.bankAccount">
        <input nz-input nzSize="large" formControlName="bankAccount" inputmode="numeric" />
      </app-form-field>
      <app-form-field label="Tên chủ tài khoản" [control]="form.controls.bankAccountName">
        <input nz-input nzSize="large" formControlName="bankAccountName" />
      </app-form-field>
      <app-dialog-actions [saving]="saving()" (cancelled)="modal.close()" />
    </form>
  `,
})
export class PropertyFormDialog {
  private readonly api = inject(PropertyApi);
  private readonly message = inject(NzMessageService);
  private readonly data = inject<PropertyFormData>(NZ_MODAL_DATA);
  protected readonly modal = inject<NzModalRef<unknown, Property>>(NzModalRef);

  protected readonly saving = signal(false);

  protected readonly form = inject(NonNullableFormBuilder).group({
    name: [this.data.property?.name ?? '', [Validators.required, Validators.maxLength(100)]],
    address: [this.data.property?.address ?? '', [Validators.maxLength(255)]],
    bankName: [this.data.property?.bankName ?? '', [Validators.maxLength(100)]],
    bankAccount: [this.data.property?.bankAccount ?? '', [Validators.maxLength(30)]],
    bankAccountName: [this.data.property?.bankAccountName ?? '', [Validators.maxLength(100)]],
  });

  protected save(): void {
    if (!validateForm(this.form) || this.saving()) return;
    const value = this.form.getRawValue();
    const request: PropertyRequest = {
      name: value.name.trim(),
      address: blankToNull(value.address),
      bankName: blankToNull(value.bankName),
      bankAccount: blankToNull(value.bankAccount),
      bankAccountName: blankToNull(value.bankAccountName),
    };
    const existing = this.data.property;
    const call = existing ? this.api.update(existing.id, request) : this.api.create(request);

    this.saving.set(true);
    call.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: (saved) => this.modal.close(saved),
      error: (error: unknown) => applyServerErrors(this.form, error, this.message),
    });
  }
}

function blankToNull(text: string): string | null {
  const trimmed = text.trim();
  return trimmed === '' ? null : trimmed;
}
