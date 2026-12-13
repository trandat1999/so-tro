import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzCheckboxModule } from 'ng-zorro-antd/checkbox';
import { NzFormModule } from 'ng-zorro-antd/form';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzMessageService } from 'ng-zorro-antd/message';
import { finalize } from 'rxjs';
import { APP_PATHS } from '../../core/app-paths';
import { AuthService } from '../../core/auth/auth.service';
import { applyServerErrors, validateForm } from '../../shared/form/form-errors';
import { FormFieldComponent } from '../../shared/form/form-field.component';
import { PHONE_ERROR_MESSAGE, PHONE_PATTERN } from '../../shared/form/validators';
import { AuthCardComponent } from './auth-card.component';

@Component({
  selector: 'app-register-page',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    NzButtonModule,
    NzCheckboxModule,
    NzFormModule,
    NzInputModule,
    AuthCardComponent,
    FormFieldComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    .consent {
      display: flex;
      align-items: flex-start;
      margin: 4px 0 16px;
      font-size: 16px;
      line-height: 1.5;
      white-space: normal;
    }
    .consent a {
      color: var(--st-primary, #0e6b4f);
    }
    .consent-error {
      margin: -8px 0 16px;
      font-size: 15px;
      color: #cf1322;
    }
  `,
  template: `
    <app-auth-card title="Đăng ký tài khoản chủ trọ">
      <form nz-form nzLayout="vertical" [formGroup]="form" (ngSubmit)="submit()">
        <app-form-field label="Họ và tên" [control]="form.controls.name" [required]="true">
          <input nz-input nzSize="large" formControlName="name" autocomplete="name" />
        </app-form-field>
        <app-form-field
          label="Số điện thoại"
          [control]="form.controls.phone"
          [required]="true"
          [patternMessage]="phoneError"
          hint="Dùng số này để đăng nhập"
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
        <app-form-field
          label="Mật khẩu"
          [control]="form.controls.password"
          [required]="true"
          hint="Từ 8 ký tự trở lên"
        >
          <nz-input-password>
            <input nz-input nzSize="large" formControlName="password" autocomplete="new-password" />
          </nz-input-password>
        </app-form-field>
        <label nz-checkbox formControlName="acceptPrivacy" class="consent">
          <span>
            Tôi đã đọc
            <a [href]="termsPath" target="_blank" rel="noopener" (click)="$event.stopPropagation()">Điều khoản sử dụng</a>
            và đồng ý để Sổ Trọ xử lý họ tên, số điện thoại của tôi để tạo tài khoản và vận hành phần mềm, theo
            <a [href]="privacyPath" target="_blank" rel="noopener" (click)="$event.stopPropagation()">Chính sách quyền riêng tư</a>.
          </span>
        </label>
        @if (form.controls.acceptPrivacy.invalid && form.controls.acceptPrivacy.touched) {
          <p class="consent-error">Vui lòng đồng ý trước khi đăng ký.</p>
        }
        <button
          nz-button
          nzType="primary"
          nzSize="large"
          nzBlock
          type="submit"
          [nzLoading]="submitting()"
        >
          Đăng ký
        </button>
      </form>
      <span authSwitch>Đã có tài khoản? <a [routerLink]="loginPath">Đăng nhập</a></span>
    </app-auth-card>
  `,
})
export class RegisterPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly message = inject(NzMessageService);

  protected readonly loginPath = APP_PATHS.login;
  protected readonly termsPath = APP_PATHS.terms;
  protected readonly privacyPath = APP_PATHS.privacy;
  protected readonly phoneError = PHONE_ERROR_MESSAGE;
  protected readonly submitting = signal(false);

  protected readonly form = inject(NonNullableFormBuilder).group({
    name: ['', [Validators.required, Validators.maxLength(100)]],
    phone: ['', [Validators.required, Validators.pattern(PHONE_PATTERN)]],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
    acceptPrivacy: [false, [Validators.requiredTrue]],
  });

  protected submit(): void {
    if (!validateForm(this.form) || this.submitting()) return;
    this.submitting.set(true);
    this.auth
      .register(this.form.getRawValue())
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: () => this.router.navigateByUrl(APP_PATHS.home),
        error: (error: unknown) => applyServerErrors(this.form, error, this.message),
      });
  }
}
