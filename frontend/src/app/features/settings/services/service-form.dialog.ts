import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { NzFormModule } from 'ng-zorro-antd/form';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzInputNumberModule } from 'ng-zorro-antd/input-number';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NZ_MODAL_DATA, NzModalRef } from 'ng-zorro-antd/modal';
import { NzSelectModule } from 'ng-zorro-antd/select';
import { finalize } from 'rxjs';
import { applyServerErrors, validateForm } from '../../../shared/form/form-errors';
import { FormFieldComponent } from '../../../shared/form/form-field.component';
import { vndInputFormatter, vndInputParser } from '../../../shared/money/vnd';
import { DialogActionsComponent } from '../../../shared/ui/dialog-actions.component';
import { ServiceApi } from './service.api';
import {
  ADDABLE_SERVICE_TYPES,
  DEFAULT_UNIT_BY_TYPE,
  SERVICE_TYPE_LABELS,
  ServiceItem,
  ServiceType,
} from './service.models';

export interface ServiceFormData {
  propertyId: number;
  /** Bỏ trống khi thêm mới; có giá trị khi sửa (loại dịch vụ không đổi được). */
  service?: ServiceItem;
}

@Component({
  selector: 'app-service-form-dialog',
  imports: [
    ReactiveFormsModule,
    NzFormModule,
    NzInputModule,
    NzInputNumberModule,
    NzSelectModule,
    FormFieldComponent,
    DialogActionsComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form nz-form nzLayout="vertical" [formGroup]="form" (ngSubmit)="save()">
      @if (!data.service) {
        <app-form-field label="Loại dịch vụ" [control]="form.controls.type" [required]="true">
          <nz-select nzSize="large" formControlName="type">
            @for (type of addableTypes; track type) {
              <nz-option [nzValue]="type" [nzLabel]="typeLabels[type]" />
            }
          </nz-select>
        </app-form-field>
      }
      <app-form-field label="Tên dịch vụ" [control]="form.controls.name" [required]="true">
        <input
          nz-input
          nzSize="large"
          formControlName="name"
          placeholder="Ví dụ: Wifi, Rác, Gửi xe"
        />
      </app-form-field>
      <app-form-field label="Đơn vị tính" [control]="form.controls.unit" [required]="true">
        <input
          nz-input
          nzSize="large"
          formControlName="unit"
          placeholder="Ví dụ: phòng, người, xe"
        />
      </app-form-field>
      <app-form-field label="Đơn giá" [control]="form.controls.unitPrice" [required]="true">
        <nz-input-number
          nzSize="large"
          formControlName="unitPrice"
          nzAddonAfter="đ"
          [nzMin]="0"
          [nzControls]="false"
          [nzFormatter]="formatter"
          [nzParser]="parser"
        />
      </app-form-field>
      <app-dialog-actions [saving]="saving()" (cancelled)="modal.close()" />
    </form>
  `,
})
export class ServiceFormDialog {
  private readonly api = inject(ServiceApi);
  private readonly message = inject(NzMessageService);
  protected readonly data = inject<ServiceFormData>(NZ_MODAL_DATA);
  protected readonly modal = inject<NzModalRef<unknown, ServiceItem>>(NzModalRef);

  protected readonly addableTypes = ADDABLE_SERVICE_TYPES;
  protected readonly typeLabels = SERVICE_TYPE_LABELS;
  protected readonly formatter = vndInputFormatter;
  protected readonly parser = vndInputParser;
  protected readonly saving = signal(false);

  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly form = this.fb.group({
    type: this.fb.control<ServiceType>(this.data.service?.type ?? 'FIXED', [Validators.required]),
    name: [this.data.service?.name ?? '', [Validators.required, Validators.maxLength(100)]],
    unit: [
      this.data.service?.unit ?? DEFAULT_UNIT_BY_TYPE['FIXED'],
      [Validators.required, Validators.maxLength(30)],
    ],
    unitPrice: this.fb.control<number | null>(this.data.service?.unitPrice ?? null, [
      Validators.required,
      Validators.min(0),
    ]),
  });

  constructor() {
    // Đổi loại thì gợi ý lại đơn vị (phòng/người), trừ khi người dùng đã tự sửa đơn vị.
    this.form.controls.type.valueChanges.pipe(takeUntilDestroyed()).subscribe((type) => {
      const unit = this.form.controls.unit;
      if (unit.pristine) unit.setValue(DEFAULT_UNIT_BY_TYPE[type]);
    });
  }

  protected save(): void {
    if (!validateForm(this.form) || this.saving()) return;
    const value = this.form.getRawValue();
    const name = value.name.trim();
    const unit = value.unit.trim();
    const unitPrice = value.unitPrice ?? 0;
    const { propertyId, service } = this.data;
    const call = service
      ? this.api.update(service.id, { name, unit, unitPrice })
      : this.api.create({ propertyId, type: value.type, name, unit, unitPrice });

    this.saving.set(true);
    call.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: (saved) => this.modal.close(saved),
      error: (error: unknown) => applyServerErrors(this.form, error, this.message),
    });
  }
}
