import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzFormModule } from 'ng-zorro-antd/form';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzMessageService } from 'ng-zorro-antd/message';
import { finalize } from 'rxjs';
import { APP_PATHS } from '../../core/app-paths';
import { AuthService } from '../../core/auth/auth.service';
import { applyServerErrors, validateForm } from '../../shared/form/form-errors';
import { FormFieldComponent } from '../../shared/form/form-field.component';
import { PHONE_ERROR_MESSAGE, PHONE_PATTERN } from '../../shared/form/validators';
import { LegalLinksComponent } from '../legal/legal-links.component';
import { AuthCardComponent } from './auth-card.component';
import { safeReturnUrl } from './return-url';

@Component({
  selector: 'app-login-page',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    NzButtonModule,
    NzFormModule,
    NzInputModule,
    AuthCardComponent,
    FormFieldComponent,
    LegalLinksComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    .forgot-link {
      display: block;
      margin-top: 12px;
      font-size: 16px;
      text-align: center;
    }
  `,
  template: `
    <app-auth-card title="Đăng nhập">
      <form nz-form nzLayout="vertical" [formGroup]="form" (ngSubmit)="submit()">
        <app-form-field
          label="Số điện thoại"
          [control]="form.controls.phone"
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
        <app-form-field label="Mật khẩu" [control]="form.controls.password" [required]="true">
          <nz-input-password>
            <input
              nz-input
              nzSize="large"
              formControlName="password"
              autocomplete="current-password"
            />
          </nz-input-password>
        </app-form-field>
        <button
          nz-button
          nzType="primary"
          nzSize="large"
          nzBlock
          type="submit"
          [nzLoading]="submitting()"
        >
          Đăng nhập
        </button>
        <a class="forgot-link" [routerLink]="forgotPath">Quên mật khẩu?</a>
      </form>
      <app-legal-links />
      <span authSwitch>Chưa có tài khoản? <a [routerLink]="registerPath">Đăng ký</a></span>
    </app-auth-card>
  `,
})
export class LoginPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly message = inject(NzMessageService);

  protected readonly registerPath = APP_PATHS.register;
  protected readonly forgotPath = APP_PATHS.forgotPassword;
  protected readonly phoneError = PHONE_ERROR_MESSAGE;
  protected readonly submitting = signal(false);

  protected readonly form = inject(NonNullableFormBuilder).group({
    phone: ['', [Validators.required, Validators.pattern(PHONE_PATTERN)]],
    password: ['', [Validators.required]],
  });

  protected submit(): void {
    if (!validateForm(this.form) || this.submitting()) return;
    this.submitting.set(true);
    this.auth
      .login(this.form.getRawValue())
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: () =>
          this.router.navigateByUrl(
            safeReturnUrl(this.route.snapshot.queryParamMap.get('returnUrl')),
          ),
        error: (error: unknown) => applyServerErrors(this.form, error, this.message),
      });
  }
}
