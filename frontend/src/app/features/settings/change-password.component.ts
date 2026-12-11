import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzFormModule } from 'ng-zorro-antd/form';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzMessageService } from 'ng-zorro-antd/message';
import { finalize } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { applyServerErrors, validateForm } from '../../shared/form/form-errors';
import { FormFieldComponent } from '../../shared/form/form-field.component';
import { matchesSibling } from '../../shared/form/validators';

/** Đổi mật khẩu ngay trong Cài đặt. Cần nhớ mật khẩu hiện tại. */
@Component({
  selector: 'app-change-password',
  imports: [ReactiveFormsModule, NzButtonModule, NzFormModule, NzInputModule, FormFieldComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="panel">
      <h2 class="panel-title">Đổi mật khẩu</h2>
      <form nz-form nzLayout="vertical" [formGroup]="form" (ngSubmit)="submit()">
        <app-form-field label="Mật khẩu hiện tại" [control]="form.controls.currentPassword" [required]="true">
          <nz-input-password>
            <input
              nz-input
              nzSize="large"
              formControlName="currentPassword"
              autocomplete="current-password"
            />
          </nz-input-password>
        </app-form-field>
        <app-form-field
          label="Mật khẩu mới"
          [control]="form.controls.newPassword"
          [required]="true"
          hint="Từ 8 ký tự trở lên"
        >
          <nz-input-password>
            <input nz-input nzSize="large" formControlName="newPassword" autocomplete="new-password" />
          </nz-input-password>
        </app-form-field>
        <app-form-field label="Mật khẩu mới lần nữa" [control]="form.controls.confirmPassword" [required]="true">
          <nz-input-password>
            <input
              nz-input
              nzSize="large"
              formControlName="confirmPassword"
              autocomplete="new-password"
            />
          </nz-input-password>
        </app-form-field>
        <button nz-button nzType="primary" nzSize="large" nzBlock type="submit" [nzLoading]="submitting()">
          Lưu mật khẩu mới
        </button>
      </form>
    </section>
  `,
  styles: `
    .panel-title {
      margin-bottom: 12px;
    }
  `,
})
export class ChangePasswordComponent {
  private readonly auth = inject(AuthService);
  private readonly message = inject(NzMessageService);

  protected readonly submitting = signal(false);
  protected readonly form = inject(NonNullableFormBuilder).group({
    currentPassword: ['', Validators.required],
    newPassword: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
    confirmPassword: ['', [Validators.required, matchesSibling('newPassword')]],
  });

  constructor() {
    this.form.controls.newPassword.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
      this.form.controls.confirmPassword.updateValueAndValidity();
    });
  }

  protected submit(): void {
    if (!validateForm(this.form) || this.submitting()) return;
    const { currentPassword, newPassword } = this.form.getRawValue();
    this.submitting.set(true);
    this.auth
      .changePassword({ currentPassword, newPassword })
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: () => {
          this.form.reset({ currentPassword: '', newPassword: '', confirmPassword: '' });
          this.message.success('Đã đổi mật khẩu. Điện thoại khác phải đăng nhập lại.');
        },
        error: (error: unknown) => applyServerErrors(this.form, error, this.message),
      });
  }
}
