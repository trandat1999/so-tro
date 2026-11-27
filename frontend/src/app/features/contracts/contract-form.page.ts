import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzDatePickerModule } from 'ng-zorro-antd/date-picker';
import { NzFormModule } from 'ng-zorro-antd/form';
import { NzIconModule } from 'ng-zorro-antd/icon';
import { NzInputNumberModule } from 'ng-zorro-antd/input-number';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { Observable, finalize, firstValueFrom } from 'rxjs';
import { APP_PATHS, roomDetailPath } from '../../core/app-paths';
import { DISPLAY_DATE_FORMAT, parseIsoDate, toIsoDate } from '../../shared/date/dates';
import { DisplayDatePipe } from '../../shared/date/display-date.pipe';
import { applyServerErrors, validateForm } from '../../shared/form/form-errors';
import { FormFieldComponent } from '../../shared/form/form-field.component';
import { vndInputFormatter, vndInputParser } from '../../shared/money/vnd';
import { CurrentPropertyStore } from '../properties/current-property.store';
import { RoomApi } from '../rooms/room.api';
import { ROOM_STATUS_LABELS, Room } from '../rooms/room.models';
import { TenantSummary } from '../tenants/tenant.models';
import { ContractApi } from './contract.api';
import { Contract, MAX_BILLING_DAY, MIN_BILLING_DAY } from './contract.models';
import {
  ContractFormValue,
  buildCreateContractRequest,
  buildUpdateContractRequest,
  contractToTenantSummaries,
  plannedEndDateValidator,
  validateContractTenants,
} from './contract-request';
import { TenantPickerComponent } from './tenant-picker.component';

/** Form tạo hợp đồng (/hop-dong/moi?roomId=&propertyId=) hoặc sửa hợp đồng đang hiệu lực (/hop-dong/:id/sua). */
@Component({
  selector: 'app-contract-form-page',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    NzAlertModule,
    NzButtonModule,
    NzDatePickerModule,
    NzFormModule,
    NzIconModule,
    NzInputNumberModule,
    NzSpinModule,
    DisplayDatePipe,
    FormFieldComponent,
    TenantPickerComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './contract-form.page.html',
  styleUrl: './contract-form.page.scss',
})
export class ContractFormPage implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly message = inject(NzMessageService);
  private readonly rooms = inject(RoomApi);
  private readonly contracts = inject(ContractApi);
  private readonly store = inject(CurrentPropertyStore);

  protected readonly dateFormat = DISPLAY_DATE_FORMAT;
  protected readonly formatter = vndInputFormatter;
  protected readonly parser = vndInputParser;
  protected readonly minBillingDay = MIN_BILLING_DAY;
  protected readonly maxBillingDay = MAX_BILLING_DAY;
  protected readonly statusLabels = ROOM_STATUS_LABELS;

  private readonly contractId = Number(this.route.snapshot.paramMap.get('id')) || null;
  protected readonly isEdit = this.contractId !== null;

  protected readonly loading = signal(true);
  protected readonly loadFailed = signal(false);
  protected readonly saving = signal(false);
  /** Chỉ hiện lỗi chưa chọn khách sau khi người dùng bấm lưu. */
  private readonly submitted = signal(false);

  protected readonly room = signal<Room | null>(null);
  protected readonly contract = signal<Contract | null>(null);
  protected readonly tenants = signal<TenantSummary[]>([]);
  protected readonly representativeId = signal<number | null>(null);

  protected readonly tenantsError = computed(() =>
    this.submitted() ? validateContractTenants(this.tenants(), this.representativeId()) : null,
  );

  private readonly propertyId = signal<number | null>(
    Number(this.route.snapshot.queryParamMap.get('propertyId')) || null,
  );
  private readonly roomId = Number(this.route.snapshot.queryParamMap.get('roomId')) || null;

  /** Có thể lưu hợp đồng không: tạo thì phòng phải trống, sửa thì hợp đồng phải đang hiệu lực. */
  protected readonly blockedReason = computed<string | null>(() => {
    const room = this.room();
    const contract = this.contract();
    if (this.isEdit) {
      return contract && contract.status !== 'ACTIVE'
        ? 'Hợp đồng này đã kết thúc nên không sửa được.'
        : null;
    }
    if (room && room.status !== 'EMPTY') {
      return room.status === 'OCCUPIED'
        ? 'Phòng này đang có người ở. Hãy kết thúc hợp đồng hiện tại trước khi tạo hợp đồng mới.'
        : 'Phòng đang bảo trì. Hãy đổi trạng thái phòng sang "Trống" trước khi cho thuê.';
    }
    return null;
  });

  protected readonly backPath = computed(() => {
    const propertyId = this.propertyId() ?? this.store.currentId();
    const roomId = this.room()?.id ?? this.contract()?.roomId ?? this.roomId;
    return propertyId !== null && roomId !== null
      ? roomDetailPath(propertyId, roomId)
      : APP_PATHS.rooms;
  });

  protected readonly form = inject(NonNullableFormBuilder).group({
    startDate: [new Date() as Date | null, [Validators.required]],
    rentPrice: [null as number | null, [Validators.required, Validators.min(0)]],
    deposit: [0 as number | null, [Validators.min(0)]],
    billingDay: [
      1 as number | null,
      [Validators.required, Validators.min(MIN_BILLING_DAY), Validators.max(MAX_BILLING_DAY)],
    ],
    plannedEndDate: [
      null as Date | null,
      [
        plannedEndDateValidator((control) =>
          this.startDateFor(control.parent?.get('startDate')?.value),
        ),
      ],
    ],
  });

  /** Không cho chọn ngày dự kiến hết hạn trước ngày bắt đầu (so theo ngày). */
  protected readonly disabledPlannedEnd = (date: Date): boolean => {
    const start = this.startDateFor(this.form.controls.startDate.value);
    return start !== null && toIsoDate(date) < toIsoDate(start);
  };

  constructor() {
    // Đổi ngày bắt đầu thì kiểm tra lại ngày dự kiến hết hạn.
    this.form.controls.startDate.valueChanges
      .pipe(takeUntilDestroyed())
      .subscribe(() => this.form.controls.plannedEndDate.updateValueAndValidity());
  }

  ngOnInit(): void {
    void this.load();
  }

  protected reload(): void {
    void this.load();
  }

  protected async load(): Promise<void> {
    this.loading.set(true);
    this.loadFailed.set(false);
    try {
      if (this.contractId !== null) {
        await this.loadContract(this.contractId);
      } else {
        await this.loadRoom();
      }
    } catch {
      // errorInterceptor đã báo lỗi; hiện nút "Thử lại" để người dùng không bị kẹt.
      this.loadFailed.set(true);
    } finally {
      this.loading.set(false);
    }
  }

  protected save(): void {
    this.submitted.set(true);
    const formValid = validateForm(this.form);
    if (!formValid || this.tenantsError() !== null || this.saving()) return;

    const value: ContractFormValue = {
      ...this.form.getRawValue(),
      tenants: this.tenants(),
      representativeId: this.representativeId(),
    };
    const contractId = this.contractId;
    const call: Observable<Contract> =
      contractId !== null
        ? this.contracts.update(contractId, buildUpdateContractRequest(value))
        : this.contracts.create(buildCreateContractRequest(this.room()?.id ?? 0, value));

    this.saving.set(true);
    call.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: () => {
        this.message.success(this.isEdit ? 'Đã lưu hợp đồng' : 'Đã tạo hợp đồng');
        void this.router.navigateByUrl(this.backPath());
      },
      error: (error: unknown) => applyServerErrors(this.form, error, this.message),
    });
  }

  /** Khi sửa hợp đồng, ngày bắt đầu lấy từ hợp đồng (không đổi được); khi tạo thì lấy từ ô chọn ngày. */
  private startDateFor(formValue: Date | null | undefined): Date | null {
    if (this.isEdit) {
      const iso = this.contract()?.startDate;
      return iso ? parseIsoDate(iso) : null;
    }
    return formValue ?? null;
  }

  private async loadRoom(): Promise<void> {
    const propertyId = this.propertyId() ?? this.store.currentId();
    if (propertyId === null || this.roomId === null) {
      throw new Error('Thiếu thông tin phòng');
    }
    const room = await firstValueFrom(this.rooms.get(propertyId, this.roomId));
    this.propertyId.set(propertyId);
    this.room.set(room);
    // Giá thuê mặc định lấy từ giá niêm yết của phòng.
    this.form.controls.rentPrice.setValue(room.basePrice);
  }

  private async loadContract(id: number): Promise<void> {
    const contract = await firstValueFrom(this.contracts.get(id));
    this.contract.set(contract);
    const { tenants, representativeId } = contractToTenantSummaries(contract);
    this.tenants.set(tenants);
    this.representativeId.set(representativeId);
    this.form.patchValue({
      rentPrice: contract.rentPrice,
      deposit: contract.deposit,
      billingDay: contract.billingDay,
      plannedEndDate: contract.plannedEndDate ? parseIsoDate(contract.plannedEndDate) : null,
    });
  }
}
