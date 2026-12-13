import { Location } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, inject, input } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { Router, RouterLink } from '@angular/router';
import { APP_PATHS } from '../../core/app-paths';
import { LEGAL_UPDATED_LABEL } from './legal-meta';

/** Khung trang văn bản: chữ to, một cột, đọc được trên điện thoại. */
@Component({
  selector: 'app-legal-page',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="page">
      <article>
        <p class="brand">Sổ Trọ</p>
        <h1>{{ heading() }}</h1>
        <p class="updated">Cập nhật ngày {{ updated }}</p>
        <ng-content />
        <p class="other">
          Xem thêm <a [routerLink]="otherPath()">{{ otherLabel() }}</a>
        </p>
        <button class="back" type="button" (click)="goBack()">Quay lại</button>
      </article>
    </main>
  `,
  styles: `
    :host {
      display: block;
      min-height: 100vh;
      background: #f3efe6;
    }
    .page {
      max-width: 40rem;
      margin: 0 auto;
      padding: 16px 16px 40px;
    }
    article {
      background: #fffcf7;
      border: 1px solid #e7e1d6;
      border-radius: 16px;
      padding: 20px 16px 28px;
      box-shadow: 0 10px 24px rgba(28, 25, 23, 0.04);
    }
    .brand {
      margin: 0;
      font-size: 18px;
      font-weight: 700;
      color: #0c4a38;
    }
    h1 {
      margin: 8px 0 4px;
      font-size: 26px;
      line-height: 1.3;
      color: #141414;
    }
    .updated,
    .other {
      margin: 0 0 8px;
      font-size: 16px;
      line-height: 1.5;
      color: #434343;
    }
    .other {
      margin-top: 28px;
    }
    a {
      color: #0c4a38;
    }
    .back {
      display: block;
      width: 100%;
      min-height: 48px;
      margin-top: 12px;
      font-size: 17px;
      background: #fff;
      border: 1px solid #d9d9d9;
      border-radius: 8px;
    }
  `,
})
export class LegalPageComponent implements OnInit {
  readonly heading = input.required<string>();
  readonly otherPath = input.required<string>();
  readonly otherLabel = input.required<string>();

  private readonly title = inject(Title);
  private readonly location = inject(Location);
  private readonly router = inject(Router);

  protected readonly updated = LEGAL_UPDATED_LABEL;

  ngOnInit(): void {
    this.title.setTitle(`${this.heading()} · Sổ Trọ`);
  }

  protected goBack(): void {
    if (window.history.length > 1) {
      this.location.back();
      return;
    }
    void this.router.navigateByUrl(APP_PATHS.login);
  }
}
