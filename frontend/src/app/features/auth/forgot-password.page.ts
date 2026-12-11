import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzFormModule } from 'ng-zorro-antd/form';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzMessageService } from 'ng-zorro-antd/message';
import { finalize } from 'rxjs';
import { APP_PATHS } from '../../core/app-paths';
import { AuthService } from '../../core/auth/auth.service';
import { applyServerErrors, validateForm } from '../../shared/form/form-errors';
import { FormFieldComponent } from '../../shared/form/form-field.component';
import { PHONE_ERROR_MESSAGE, PHONE_PATTERN, matchesSibling } from '../../shared/form/validators';
import { LegalLinksComponent } from '../legal/legal-links.component';
import { AuthCardComponent } from './auth-card.component';

/** Quên mật khẩu: nhập số điện thoại, rồi mã 6 số và mật khẩu mới. */
@Component({
  selector: 'app-forgot-password-page',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    NzAlertModule,
    NzButtonModule,
    NzFormModule,
    NzInputModule,
    AuthCardComponent,
    FormFieldComponent,
    LegalLinksComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-auth-card title="Quên mật khẩu">
      @if (step() === 'phone') {
        <p class="auth-note">Nhập số điện thoại đã dùng để đăng ký. Bạn sẽ nhận mã 6 số để đặt mật khẩu mới.</p>
        <form nz-form nzLayout="vertical" [formGroup]="phoneForm" (ngSubmit)="requestCode()">
          <app-form-field
            label="Số điện thoại"
            [control]="phoneForm.controls.phone"
            [required]="true"
            [patternMessage]="phoneError"
          >
            <input
              nz-input
              nzSize="large"
              formControlName="phone"
              type="tel"
              inputmode="tel"
              autocomplete="username"
              placeholder="0912345678"
            />
          </app-form-field>
          <button nz-button nzType="primary" nzSize="large" nzBlock type="submit" [nzLoading]="sending()">
            Nhận mã
          </button>
        </form>
      } @else {
        @if (devCode(); as code) {
          <nz-alert
            class="dev-code"
            nzType="info"
            nzShowIcon
            nzMessage="Mã xác nhận khi chạy thử"
            [nzDescription]="'Mã của bạn là ' + code + '. Trên server thật mã này không hiện ở đây.'"
          />
        } @else {
          <p class="auth-note">Nếu số này đã đăng ký, hãy nhập mã 6 số vừa nhận.</p>
        }
        <form nz-form nzLayout="vertical" [formGroup]="resetForm" (ngSubmit)="resetPassword()">
          <app-form-field
            label="Mã xác nhận"
            [control]="resetForm.controls.code"
            [required]="true"
            patternMessage="Mã xác nhận gồm 6 chữ số"
          >
            <input
              nz-input
              nzSize="large"
              formControlName="code"
              inputmode="numeric"
              autocomplete="one-time-code"
              maxlength="6"
              placeholder="123456"
            />
          </app-form-field>
          <app-form-field
            label="Mật khẩu mới"
            [control]="resetForm.controls.newPassword"
            [required]="true"
            hint="Từ 8 ký tự trở lên"
          >
            <nz-input-password>
              <input nz-input nzSize="large" formControlName="newPassword" autocomplete="new-password" />
            </nz-input-password>
          </app-form-field>
          <app-form-field label="Mật khẩu mới lần nữa" [control]="resetForm.controls.confirmPassword" [required]="true">
            <nz-input-password>
              <input nz-input nzSize="large" formControlName="confirmPassword" autocomplete="new-password" />
            </nz-input-password>
          </app-form-field>
          <button nz-button nzType="primary" nzSize="large" nzBlock type="submit" [nzLoading]="saving()">
            Đặt mật khẩu mới
          </button>
        </form>
        <button class="back-link" nz-button nzType="link" type="button" (click)="back()">Đổi số điện thoại</button>
      }
      <app-legal-links />
      <span authSwitch><a [routerLink]="loginPath">Quay lại đăng nhập</a></span>
    </app-auth-card>
  `,
  styles: `
    .auth-note {
      margin: 0 0 16px;
      font-size: 16px;
      text-align: center;
    }
    .dev-code {
      margin-bottom: 16px;
    }
    .back-link {
      display: block;
      margin: 8px auto 0;
      font-size: 16px;
    }
  `,
})
export class ForgotPasswordPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly message = inject(NzMessageService);
  private readonly formBuilder = inject(NonNullableFormBuilder);

  protected readonly loginPath = APP_PATHS.login;
  protected readonly phoneError = PHONE_ERROR_MESSAGE;
  protected readonly step = signal<'phone' | 'code'>('phone');
  protected readonly devCode = signal<string | null>(null);
  protected readonly sending = signal(false);
  protected readonly saving = signal(false);

  protected readonly phoneForm = this.formBuilder.group({
    phone: ['', [Validators.required, Validators.pattern(PHONE_PATTERN)]],
  });
  protected readonly resetForm = this.formBuilder.group({
    code: ['', [Validators.required, Validators.pattern(/^\d{6}$/)]],
    newPassword: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
    confirmPassword: ['', [Validators.required, matchesSibling('newPassword')]],
  });

  constructor() {
    this.resetForm.controls.newPassword.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
      this.resetForm.controls.confirmPassword.updateValueAndValidity();
    });
  }

  protected requestCode(): void {
    if (!validateForm(this.phoneForm) || this.sending()) return;
    this.sending.set(true);
    this.auth
      .forgotPassword(this.phoneForm.controls.phone.value)
      .pipe(finalize(() => this.sending.set(false)))
      .subscribe({
        next: (response) => {
          this.devCode.set(response.devCode ?? null);
          this.step.set('code');
        },
        error: (error: unknown) => applyServerErrors(this.phoneForm, error, this.message),
      });
  }

  protected resetPassword(): void {
    if (!validateForm(this.resetForm) || this.saving()) return;
    const { code, newPassword } = this.resetForm.getRawValue();
    this.saving.set(true);
    this.auth
      .resetPassword({ phone: this.phoneForm.controls.phone.value, code, newPassword })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: () => {
          this.message.success('Đã đặt mật khẩu mới');
          void this.router.navigateByUrl(APP_PATHS.home);
        },
        error: (error: unknown) => applyServerErrors(this.resetForm, error, this.message),
      });
  }

  protected back(): void {
    this.devCode.set(null);
    this.resetForm.reset({ code: '', newPassword: '', confirmPassword: '' });
    this.step.set('phone');
  }
}
