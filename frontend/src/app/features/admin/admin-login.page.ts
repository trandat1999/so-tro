import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { Meta, Title } from '@angular/platform-browser';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzFormModule } from 'ng-zorro-antd/form';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzMessageService } from 'ng-zorro-antd/message';
import { finalize } from 'rxjs';
import { APP_PATHS } from '../../core/app-paths';
import { applyServerErrors, validateForm } from '../../shared/form/form-errors';
import { FormFieldComponent } from '../../shared/form/form-field.component';
import { PHONE_ERROR_MESSAGE, PHONE_PATTERN } from '../../shared/form/validators';
import { AuthCardComponent } from '../auth/auth-card.component';
import { AdminAuthService } from './admin-auth.service';

@Component({
  selector: 'app-admin-login-page',
  imports: [
    ReactiveFormsModule,
    NzButtonModule,
    NzFormModule,
    NzInputModule,
    AuthCardComponent,
    FormFieldComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-auth-card title="Quản trị">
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
          Vào trang quản trị
        </button>
      </form>
    </app-auth-card>
  `,
})
export class AdminLoginPage implements OnInit {
  private readonly formBuilder = inject(NonNullableFormBuilder);
  private readonly admin = inject(AdminAuthService);
  private readonly router = inject(Router);
  private readonly title = inject(Title);
  private readonly meta = inject(Meta);
  private readonly message = inject(NzMessageService);

  protected readonly phoneError = PHONE_ERROR_MESSAGE;
  protected readonly submitting = signal(false);
  protected readonly form = this.formBuilder.group({
    phone: ['', [Validators.required, Validators.pattern(PHONE_PATTERN)]],
    password: ['', [Validators.required]],
  });

  ngOnInit(): void {
    this.title.setTitle('Quản trị Sổ Trọ');
    this.meta.updateTag({ name: 'robots', content: 'noindex, nofollow' });
    if (this.admin.isAuthenticated()) {
      void this.router.navigateByUrl(APP_PATHS.adminHome);
    }
  }

  protected submit(): void {
    if (!validateForm(this.form) || this.submitting()) return;
    this.submitting.set(true);
    const { phone, password } = this.form.getRawValue();
    this.admin
      .login(phone, password)
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: () => void this.router.navigateByUrl(APP_PATHS.adminHome),
        error: (error: unknown) => applyServerErrors(this.form, error, this.message),
      });
  }
}
