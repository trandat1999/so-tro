import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzFormModule } from 'ng-zorro-antd/form';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NzTagModule } from 'ng-zorro-antd/tag';
import { firstValueFrom } from 'rxjs';
import { APP_PATHS } from '../../core/app-paths';
import { formatDisplayDateTime } from '../../shared/date/dates';
import { applyServerErrors, validateForm } from '../../shared/form/form-errors';
import { FormFieldComponent } from '../../shared/form/form-field.component';
import { matchesSibling } from '../../shared/form/validators';
import { VndPipe } from '../../shared/money/vnd.pipe';
import { ConfirmService } from '../../shared/ui/confirm.service';
import { AdminApi } from './admin.api';
import { AdminOwnerDetail } from './admin.models';

@Component({
  selector: 'app-admin-owner-page',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    NzAlertModule,
    NzButtonModule,
    NzFormModule,
    NzInputModule,
    NzTagModule,
    FormFieldComponent,
    VndPipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    .back {
      display: inline-block;
      margin-bottom: 8px;
      font-size: 16px;
    }
    .line {
      margin: 0 0 6px;
      font-size: 16px;
    }
    .property {
      padding: 10px 0;
      border-top: 1px solid #f0f0f0;
    }
    .property h3 {
      margin: 0 0 4px;
      font-size: 17px;
    }
  `,
  template: `
    <a class="back" [routerLink]="ownersPath">← Danh sách chủ trọ</a>

    @if (missing()) {
      <nz-alert nzType="warning" nzShowIcon nzMessage="Không tìm thấy chủ trọ này" />
    } @else if (loadFailed()) {
      <nz-alert nzType="error" nzShowIcon nzMessage="Không tải được thông tin" />
      <button nz-button nzType="primary" nzSize="large" type="button" (click)="load()">Thử lại</button>
    } @else if (detail(); as data) {
      <section class="panel">
        <h2 class="panel-title">
          {{ data.owner.name }}
          @if (data.owner.disabledAt) {
            <nz-tag nzColor="red">Đang khóa</nz-tag>
          }
        </h2>
        <p class="line">Số điện thoại: {{ data.owner.phone }}</p>
        <p class="line">Đăng ký: {{ formatDateTime(data.owner.createdAt) }}</p>
        <p class="line">
          Vào lần cuối:
          {{ data.owner.lastSessionAt ? formatDateTime(data.owner.lastSessionAt) : 'chưa có' }}
        </p>
        <p class="line">
          Đồng ý chính sách:
          {{
            data.owner.privacyAcceptedAt
              ? formatDateTime(data.owner.privacyAcceptedAt) +
                (data.owner.privacyPolicyVersion ? ' (bản ' + data.owner.privacyPolicyVersion + ')' : '')
              : 'chưa ghi nhận'
          }}
        </p>
        <p class="line">
          {{ data.owner.propertyCount }} nhà · {{ data.owner.roomCount }} phòng ·
          {{ data.owner.activeContractCount }} hợp đồng đang ở · {{ data.owner.tenantCount }} khách
        </p>
        <p class="line">
          Tháng này: phải thu {{ data.owner.billedTotal | vnd }}, đã thu {{ data.owner.paidTotal | vnd }},
          còn nợ {{ data.owner.outstandingTotal | vnd }}
        </p>
        @if (data.owner.disabledAt) {
          <button nz-button nzType="primary" nzSize="large" type="button" (click)="enable(data.owner.id)">
            Mở khóa đăng nhập
          </button>
        } @else {
          <button nz-button nzDanger nzSize="large" type="button" (click)="disable(data)">Khóa đăng nhập</button>
        }
      </section>

      <section class="panel">
        <h3 class="panel-title">Nhà trọ</h3>
        @for (property of data.properties; track property.id) {
          <article class="property">
            <h3>{{ property.name }}</h3>
            <p class="line">{{ property.address || 'Chưa có địa chỉ' }}</p>
            <p class="line">
              {{ property.occupiedRoomCount }}/{{ property.roomCount }} phòng đang ở
            </p>
            <p class="line">
              Ngân hàng nhận tiền:
              {{ property.bankName || 'chưa khai' }}
              {{ property.bankAccountMasked || '' }}
            </p>
          </article>
        } @empty {
          <p class="panel-empty">Chủ trọ chưa tạo nhà.</p>
        }
      </section>

      <section class="panel">
        <h3 class="panel-title">Đặt lại mật khẩu</h3>
        <p class="line">Chủ trọ sẽ bị đăng xuất khỏi mọi điện thoại và đăng nhập bằng mật khẩu mới.</p>
        <form nz-form nzLayout="vertical" [formGroup]="form" (ngSubmit)="resetPassword(data.owner.id)">
          <app-form-field label="Mật khẩu mới" [control]="form.controls.newPassword" [required]="true">
            <nz-input-password>
              <input nz-input nzSize="large" formControlName="newPassword" autocomplete="new-password" />
            </nz-input-password>
          </app-form-field>
          <app-form-field label="Nhập lại mật khẩu" [control]="form.controls.confirm" [required]="true">
            <nz-input-password>
              <input nz-input nzSize="large" formControlName="confirm" autocomplete="new-password" />
            </nz-input-password>
          </app-form-field>
          <button nz-button nzType="primary" nzSize="large" type="submit" [nzLoading]="saving()">
            Lưu mật khẩu mới
          </button>
        </form>
      </section>
    }
  `,
})
export class AdminOwnerPage {
  private readonly api = inject(AdminApi);
  private readonly route = inject(ActivatedRoute);
  private readonly formBuilder = inject(NonNullableFormBuilder);
  private readonly confirm = inject(ConfirmService);
  private readonly messages = inject(NzMessageService);

  protected readonly formatDateTime = formatDisplayDateTime;
  protected readonly ownersPath = APP_PATHS.adminOwners;
  protected readonly detail = signal<AdminOwnerDetail | null>(null);
  protected readonly loadFailed = signal(false);
  protected readonly missing = signal(false);
  protected readonly saving = signal(false);
  protected readonly form = this.formBuilder.group({
    newPassword: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
    confirm: ['', [Validators.required, matchesSibling('newPassword')]],
  });

  constructor() {
    void this.load();
  }

  protected async load(): Promise<void> {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    if (!Number.isFinite(id)) {
      this.missing.set(true);
      return;
    }
    this.loadFailed.set(false);
    this.missing.set(false);
    try {
      this.detail.set(await firstValueFrom(this.api.owner(id)));
    } catch (error: unknown) {
      const status = (error as { status?: number }).status;
      if (status === 404) this.missing.set(true);
      else this.loadFailed.set(true);
    }
  }

  protected disable(data: AdminOwnerDetail): void {
    this.confirm.confirmDelete({
      title: `Khóa đăng nhập của ${data.owner.name}?`,
      content: 'Chủ trọ không đăng nhập được cho đến khi mở khóa. Dữ liệu nhà trọ vẫn giữ nguyên.',
      okText: 'Khóa',
      cancelText: 'Không khóa',
      action: async () => {
        this.detail.set(await firstValueFrom(this.api.disable(data.owner.id)));
        this.messages.success('Đã khóa đăng nhập');
      },
    });
  }

  protected async enable(id: number): Promise<void> {
    this.detail.set(await firstValueFrom(this.api.enable(id)));
    this.messages.success('Đã mở khóa');
  }

  protected resetPassword(id: number): void {
    if (!validateForm(this.form) || this.saving()) return;
    this.saving.set(true);
    const password = this.form.controls.newPassword.getRawValue();
    this.api.resetPassword(id, password).subscribe({
      next: () => {
        this.saving.set(false);
        this.form.reset();
        this.messages.success('Đã đặt mật khẩu mới. Chủ trọ cần đăng nhập lại.');
      },
      error: (error: unknown) => {
        this.saving.set(false);
        applyServerErrors(this.form, error, this.messages);
      },
    });
  }
}
