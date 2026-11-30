import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { NzFormModule } from 'ng-zorro-antd/form';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NZ_MODAL_DATA, NzModalRef } from 'ng-zorro-antd/modal';
import { NzSelectModule } from 'ng-zorro-antd/select';
import { finalize } from 'rxjs';
import { applyServerErrors, validateForm } from '../../shared/form/form-errors';
import { FormFieldComponent } from '../../shared/form/form-field.component';
import { DialogActionsComponent } from '../../shared/ui/dialog-actions.component';
import { BankApi } from './bank.api';
import { Bank } from './bank.models';
import { UNSUPPORTED_BANK_HINT, bankMatchesSearch, buildBankOptions } from './bank-options';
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
    NzSelectModule,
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
      <app-form-field label="Ngân hàng" [control]="form.controls.bankName" [hint]="bankHint()">
        <nz-select
          formControlName="bankName"
          nzSize="large"
          nzShowSearch
          nzDropdownClassName="bank-dropdown"
          nzAllowClear
          nzPlaceHolder="Chọn ngân hàng"
          [nzLoading]="loadingBanks()"
          [nzFilterOption]="filterBank"
        >
          @for (option of bankOptions().options; track option.value) {
            <nz-option [nzValue]="option.value" [nzLabel]="option.label" />
          }
        </nz-select>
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

  private readonly initialBankName = this.data.property?.bankName ?? null;
  private readonly banks = signal<Bank[]>([]);
  protected readonly loadingBanks = signal(true);
  private readonly bankListFailed = signal(false);

  protected readonly form = inject(NonNullableFormBuilder).group({
    name: [this.data.property?.name ?? '', [Validators.required, Validators.maxLength(100)]],
    address: [this.data.property?.address ?? '', [Validators.maxLength(255)]],
    bankName: [this.data.property?.bankName ?? '', [Validators.maxLength(100)]],
    bankAccount: [this.data.property?.bankAccount ?? '', [Validators.maxLength(30)]],
    bankAccountName: [this.data.property?.bankAccountName ?? '', [Validators.maxLength(100)]],
  });

  private readonly selectedBank = toSignal(this.form.controls.bankName.valueChanges, {
    initialValue: this.form.controls.bankName.value,
  });

  protected readonly bankOptions = computed(() =>
    buildBankOptions(this.banks(), this.initialBankName),
  );

  /** Gợi ý dưới ô ngân hàng: ngân hàng cũ chưa hỗ trợ QR, hoặc không tải được danh sách. */
  protected readonly bankHint = computed(() => {
    // Không tải được danh sách thì chưa biết ngân hàng có được hỗ trợ không, nên không cảnh báo "chưa hỗ trợ".
    if (this.bankListFailed()) {
      return 'Không tải được danh sách ngân hàng. Bạn có thể thử lại sau.';
    }
    const legacy = this.bankOptions().legacy;
    if (legacy !== null && this.selectedBank() === legacy && !this.loadingBanks()) {
      return UNSUPPORTED_BANK_HINT;
    }
    return undefined;
  });
  protected readonly filterBank = (input: string, option: { nzLabel?: unknown }): boolean =>
    bankMatchesSearch(input, String(option.nzLabel ?? ''));

  constructor() {
    inject(BankApi)
      .list()
      .pipe(takeUntilDestroyed())
      .subscribe({
        next: (banks) => {
          this.banks.set(banks);
          // Tên cũ khác hoa/thường với tên chuẩn thì chuẩn hóa, trừ khi người dùng đã chọn lại.
          const control = this.form.controls.bankName;
          const { current } = buildBankOptions(banks, this.initialBankName);
          if (control.value === (this.initialBankName ?? '') && current !== control.value) {
            control.setValue(current);
          }
          this.loadingBanks.set(false);
        },
        error: () => {
          this.bankListFailed.set(true);
          this.loadingBanks.set(false);
        },
      });
  }

  protected save(): void {
    if (!validateForm(this.form) || this.saving()) return;
    const value = this.form.getRawValue();
    const request: PropertyRequest = {
      name: value.name.trim(),
      address: blankToNull(value.address),
      bankName: blankToNull(value.bankName ?? ''),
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
