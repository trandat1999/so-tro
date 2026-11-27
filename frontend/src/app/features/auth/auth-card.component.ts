import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** Khung chung cho trang đăng nhập/đăng ký: tên app, tiêu đề, nội dung và dòng chuyển trang. */
@Component({
  selector: 'app-auth-card',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="auth-page">
      <div class="auth-card">
        <h1 class="auth-brand">Sổ Trọ</h1>
        <h2 class="auth-title">{{ title() }}</h2>
        <ng-content />
        <p class="auth-switch"><ng-content select="[authSwitch]" /></p>
      </div>
    </div>
  `,
  styles: `
    .auth-page {
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 16px;
      background: #f5f7fa;
    }
    .auth-card {
      width: 100%;
      max-width: 420px;
      padding: 24px 20px;
      background: #fff;
      border-radius: 12px;
      box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);
    }
    .auth-brand {
      margin: 0;
      font-size: 28px;
      color: #1677ff;
      text-align: center;
    }
    .auth-title {
      margin: 8px 0 20px;
      font-size: 20px;
      text-align: center;
    }
    .auth-switch {
      margin: 20px 0 0;
      font-size: 16px;
      text-align: center;
    }
  `,
})
export class AuthCardComponent {
  readonly title = input.required<string>();
}
