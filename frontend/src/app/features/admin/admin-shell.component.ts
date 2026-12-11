import { ChangeDetectionStrategy, Component, OnInit, inject } from '@angular/core';
import { Meta, Title } from '@angular/platform-browser';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { APP_PATHS } from '../../core/app-paths';
import { AdminAuthService } from './admin-auth.service';

@Component({
  selector: 'app-admin-shell',
  imports: [RouterLink, RouterLinkActive, RouterOutlet, NzButtonModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    .bar {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: 8px;
      margin-bottom: 16px;
      padding: 12px 16px;
      background: #fff;
      border-radius: 12px;
    }
    .brand {
      margin: 0;
      font-size: 20px;
    }
    nav {
      display: flex;
      flex-wrap: wrap;
      gap: 8px;
    }
    a.nav {
      display: inline-flex;
      align-items: center;
      min-height: 44px;
      padding: 0 14px;
      font-size: 16px;
      font-weight: 600;
      color: #1677ff;
      border-radius: 8px;
    }
    a.nav.active {
      color: #fff;
      background: #1677ff;
    }
    .page {
      max-width: 960px;
      margin: 0 auto;
      padding: 12px;
    }
  `,
  template: `
    <div class="page">
      <header class="bar">
        <h1 class="brand">Quản trị Sổ Trọ</h1>
        <nav>
          <a class="nav" [routerLink]="home" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }">
            Tổng quan
          </a>
          <a class="nav" [routerLink]="owners" routerLinkActive="active">Chủ trọ</a>
          <button nz-button nzSize="large" type="button" (click)="logout()">Đăng xuất</button>
        </nav>
      </header>
      <router-outlet />
    </div>
  `,
})
export class AdminShellComponent implements OnInit {
  private readonly admin = inject(AdminAuthService);
  private readonly router = inject(Router);
  private readonly title = inject(Title);
  private readonly meta = inject(Meta);

  protected readonly home = APP_PATHS.adminHome;
  protected readonly owners = APP_PATHS.adminOwners;

  ngOnInit(): void {
    this.title.setTitle('Quản trị Sổ Trọ');
    this.meta.updateTag({ name: 'robots', content: 'noindex, nofollow' });
  }

  protected logout(): void {
    this.admin.logout();
    void this.router.navigateByUrl(APP_PATHS.adminLogin);
  }
}
