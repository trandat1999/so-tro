import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzFormModule } from 'ng-zorro-antd/form';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzInputNumberModule } from 'ng-zorro-antd/input-number';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NZ_MODAL_DATA, NzModalRef } from 'ng-zorro-antd/modal';
import { NzSelectModule } from 'ng-zorro-antd/select';
import { finalize, firstValueFrom } from 'rxjs';
import { applyServerErrors, validateForm } from '../../shared/form/form-errors';
import { FormFieldComponent } from '../../shared/form/form-field.component';
import { vndInputFormatter, vndInputParser } from '../../shared/money/vnd';
import { ConfirmService } from '../../shared/ui/confirm.service';
import { DialogActionsComponent } from '../../shared/ui/dialog-actions.component';
import { RoomApi } from './room.api';
import {
  ROOM_STATUS_LABELS,
  Room,
  RoomRequest,
  RoomStatus,
  SELECTABLE_ROOM_STATUSES,
} from './room.models';

export interface RoomFormData {
  propertyId: number;
  /** Bỏ trống khi thêm mới. */
  room?: Room;
  /** Tầng điền sẵn khi thêm phòng mới (thường là tầng của phòng vừa thêm). */
  defaultFloor?: number;
}

/** Kết quả đóng dialog: đã lưu hoặc đã xóa (màn hình gọi sẽ tải lại sơ đồ). */
export type RoomFormResult = 'saved' | 'deleted';

@Component({
  selector: 'app-room-form-dialog',
  imports: [
    ReactiveFormsModule,
    NzButtonModule,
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
      <app-form-field label="Mã phòng" [control]="form.controls.code" [required]="true">
        <input nz-input nzSize="large" formControlName="code" placeholder="Ví dụ: 101" />
      </app-form-field>
      <app-form-field label="Tầng" [control]="form.controls.floor" [required]="true">
        <nz-input-number
          nzSize="large"
          formControlName="floor"
          [nzMin]="1"
          [nzMax]="100"
          [nzPrecision]="0"
        />
      </app-form-field>
      <app-form-field label="Giá thuê mỗi tháng" [control]="form.controls.basePrice">
        <nz-input-number
          nzSize="large"
          formControlName="basePrice"
          nzAddonAfter="đ"
          [nzMin]="0"
          [nzControls]="false"
          [nzFormatter]="formatter"
          [nzParser]="parser"
        />
      </app-form-field>
      <app-form-field label="Diện tích (m²)" [control]="form.controls.area">
        <nz-input-number nzSize="large" formControlName="area" [nzMin]="0" [nzPrecision]="2" />
      </app-form-field>
      <app-form-field label="Trạng thái" [control]="form.controls.status" [hint]="statusHint">
        <nz-select nzSize="large" formControlName="status">
          @for (status of statuses; track status) {
            <nz-option [nzValue]="status" [nzLabel]="labels[status]" />
          }
        </nz-select>
      </app-form-field>
      <app-form-field label="Ghi chú" [control]="form.controls.note">
        <textarea nz-input nzSize="large" formControlName="note" rows="2"></textarea>
      </app-form-field>

      <app-dialog-actions [saving]="saving()" (cancelled)="modal.close()">
        @if (data.room; as room) {
          <button
            nz-button
            nzDanger
            nzSize="large"
            type="button"
            [disabled]="occupied"
            (click)="remove(room)"
          >
            Xóa phòng
          </button>
        }
      </app-dialog-actions>
    </form>
  `,
})
export class RoomFormDialog {
  private readonly api = inject(RoomApi);
  private readonly confirm = inject(ConfirmService);
  private readonly message = inject(NzMessageService);
  protected readonly data = inject<RoomFormData>(NZ_MODAL_DATA);
  protected readonly modal = inject<NzModalRef<unknown, RoomFormResult>>(NzModalRef);

  protected readonly labels = ROOM_STATUS_LABELS;
  protected readonly formatter = vndInputFormatter;
  protected readonly parser = vndInputParser;
  protected readonly saving = signal(false);

  /** Phòng đang có người ở: không đổi trạng thái hay xóa được cho đến khi kết thúc hợp đồng. */
  protected readonly occupied = this.data.room?.status === 'OCCUPIED';
  protected readonly statuses: RoomStatus[] = this.occupied
    ? ['OCCUPIED']
    : SELECTABLE_ROOM_STATUSES;
  protected readonly statusHint = this.occupied
    ? 'Phòng đang có người ở nên không đổi trạng thái hoặc xóa được.'
    : undefined;

  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly form = this.fb.group({
    code: [this.data.room?.code ?? '', [Validators.required, Validators.maxLength(20)]],
    floor: [
      this.data.room?.floor ?? this.data.defaultFloor ?? 1,
      [Validators.required, Validators.min(1), Validators.max(100)],
    ],
    basePrice: this.fb.control<number | null>(this.data.room?.basePrice ?? null, [
      Validators.min(0),
    ]),
    area: this.fb.control<number | null>(this.data.room?.area ?? null, [Validators.min(0.01)]),
    status: [{ value: this.data.room?.status ?? 'EMPTY', disabled: this.occupied }],
    note: [this.data.room?.note ?? '', [Validators.maxLength(500)]],
  });

  protected save(): void {
    if (!validateForm(this.form) || this.saving()) return;
    const value = this.form.getRawValue();
    const request: RoomRequest = {
      code: value.code.trim(),
      floor: value.floor,
      area: value.area,
      basePrice: value.basePrice,
      status: this.occupied ? null : value.status,
      note: value.note.trim() === '' ? null : value.note.trim(),
    };
    const { propertyId, room } = this.data;
    const call = room
      ? this.api.update(propertyId, room.id, request)
      : this.api.create(propertyId, request);

    this.saving.set(true);
    call.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: () => this.modal.close('saved'),
      error: (error: unknown) => applyServerErrors(this.form, error, this.message),
    });
  }

  protected remove(room: Room): void {
    this.confirm.confirmDelete({
      title: `Xóa phòng ${room.code}?`,
      content: 'Phòng bị xóa sẽ không hiện trên sơ đồ nữa.',
      action: async () => {
        await firstValueFrom(this.api.delete(this.data.propertyId, room.id));
        this.modal.close('deleted');
      },
    });
  }
}
