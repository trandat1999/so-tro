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
      background:
        radial-gradient(900px 420px at 50% -8%, #d7efe4 0%, transparent 55%),
        var(--st-paper, #f3efe6);
    }
    .auth-card {
      width: 100%;
      max-width: 420px;
      padding: 28px 20px 22px;
      background: var(--st-card, #fffcf7);
      border: 1px solid var(--st-line, #e7e1d6);
      border-radius: 20px;
      box-shadow: 0 18px 40px rgba(28, 25, 23, 0.08);
    }
    .auth-brand {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 8px;
      margin: 0;
      font-size: 28px;
      font-weight: 800;
      color: var(--st-header, #0c4a38);
      text-align: center;
    }
    .auth-brand::before {
      content: 'Sổ';
      display: grid;
      place-items: center;
      width: 56px;
      height: 56px;
      border-radius: 18px;
      font-size: 18px;
      color: #fff;
      background: linear-gradient(160deg, #1a9b6c, #0c4a38);
      box-shadow: 0 8px 16px rgba(12, 74, 56, 0.28);
    }
    .auth-title {
      margin: 12px 0 20px;
      font-size: 20px;
      font-weight: 700;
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
