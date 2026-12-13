import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { APP_PATHS } from '../../core/app-paths';

/** Hai đường dẫn công khai, chữ đủ lớn để bấm trên điện thoại. */
@Component({
  selector: 'app-legal-links',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <nav class="legal-links" aria-label="Điều khoản và quyền riêng tư">
      <a [routerLink]="termsPath">Điều khoản sử dụng</a>
      <a [routerLink]="privacyPath">Chính sách quyền riêng tư</a>
    </nav>
  `,
  styles: `
    .legal-links {
      display: flex;
      flex-wrap: wrap;
      justify-content: center;
      gap: 8px 16px;
      margin: 16px 0 0;
      font-size: 16px;
    }
    a {
      color: var(--st-primary, #0e6b4f);
      text-decoration: underline;
      text-underline-offset: 3px;
    }
  `,
})
export class LegalLinksComponent {
  protected readonly termsPath = APP_PATHS.terms;
  protected readonly privacyPath = APP_PATHS.privacy;
}
