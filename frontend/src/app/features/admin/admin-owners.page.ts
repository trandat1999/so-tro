import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzTagModule } from 'ng-zorro-antd/tag';
import { firstValueFrom } from 'rxjs';
import { adminOwnerPath } from '../../core/app-paths';
import { formatDisplayDateTime } from '../../shared/date/dates';
import { VndPipe } from '../../shared/money/vnd.pipe';
import { AdminApi } from './admin.api';
import { AdminOwnerSummary } from './admin.models';

@Component({
  selector: 'app-admin-owners-page',
  imports: [FormsModule, RouterLink, NzAlertModule, NzButtonModule, NzInputModule, NzTagModule, VndPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    .search {
      display: flex;
      gap: 8px;
      margin-bottom: 12px;
    }
    .search input {
      flex: 1;
    }
    .card {
      display: block;
      margin-bottom: 10px;
      padding: 14px;
      color: inherit;
      background: #fff;
      border-radius: 12px;
    }
    .name {
      margin: 0 0 4px;
      font-size: 18px;
    }
    .line {
      margin: 0;
      font-size: 15px;
      color: #595959;
    }
    .money {
      margin-top: 6px;
      font-size: 16px;
    }
    .pager {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 8px;
      margin-top: 8px;
    }
  `,
  template: `
    <h2 class="panel-title">Chủ trọ</h2>
    <form class="search" (ngSubmit)="search()">
      <input
        nz-input
        nzSize="large"
        name="q"
        [(ngModel)]="query"
        placeholder="Tên hoặc số điện thoại"
        autocomplete="off"
      />
      <button nz-button nzType="primary" nzSize="large" type="submit">Tìm</button>
    </form>

    @if (loadFailed()) {
      <nz-alert nzType="error" nzShowIcon nzMessage="Không tải được danh sách" />
      <button nz-button nzType="primary" nzSize="large" type="button" (click)="load(page())">Thử lại</button>
    } @else if (owners(); as rows) {
      @for (owner of rows; track owner.id) {
        <a class="card" [routerLink]="ownerPath(owner.id)">
          <h3 class="name">
            {{ owner.name }}
            @if (owner.disabledAt) {
              <nz-tag nzColor="red">Đang khóa</nz-tag>
            }
          </h3>
          <p class="line">{{ owner.phone }} · {{ owner.propertyCount }} nhà · {{ owner.occupiedRoomCount }}/{{ owner.roomCount }} phòng đang ở</p>
          <p class="line">
            Vào lần cuối:
            {{ owner.lastSessionAt ? formatDateTime(owner.lastSessionAt) : 'chưa có' }}
          </p>
          <p class="money">Tháng này còn nợ {{ owner.outstandingTotal | vnd }}</p>
        </a>
      } @empty {
        <p class="panel-empty">Không có chủ trọ nào khớp.</p>
      }

      @if (totalPages() > 1) {
        <div class="pager">
          <button nz-button nzSize="large" type="button" [disabled]="page() === 0" (click)="load(page() - 1)">
            Trước
          </button>
          <span>Trang {{ page() + 1 }}/{{ totalPages() }}</span>
          <button
            nz-button
            nzSize="large"
            type="button"
            [disabled]="page() + 1 >= totalPages()"
            (click)="load(page() + 1)"
          >
            Sau
          </button>
        </div>
      }
    }
  `,
})
export class AdminOwnersPage {
  private readonly api = inject(AdminApi);

  protected readonly formatDateTime = formatDisplayDateTime;
  protected readonly ownerPath = adminOwnerPath;
  protected query = '';
  protected readonly owners = signal<AdminOwnerSummary[] | null>(null);
  protected readonly page = signal(0);
  protected readonly totalPages = signal(0);
  protected readonly loadFailed = signal(false);

  constructor() {
    void this.load(0);
  }

  protected search(): void {
    void this.load(0);
  }

  protected async load(page: number): Promise<void> {
    this.loadFailed.set(false);
    try {
      const result = await firstValueFrom(this.api.owners(this.query, page));
      this.owners.set(result.content);
      this.page.set(result.page);
      this.totalPages.set(result.totalPages);
    } catch {
      this.loadFailed.set(true);
    }
  }
}
