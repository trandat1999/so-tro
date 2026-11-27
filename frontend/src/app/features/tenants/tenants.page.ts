import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzIconModule } from 'ng-zorro-antd/icon';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NzPaginationModule } from 'ng-zorro-antd/pagination';
import { NzSelectModule } from 'ng-zorro-antd/select';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { Subject, debounceTime, distinctUntilChanged, firstValueFrom } from 'rxjs';
import { apiErrorFromBlobError, saveBlob } from '../../shared/download/download';
import { ConfirmService } from '../../shared/ui/confirm.service';
import { CurrentPropertyStore } from '../properties/current-property.store';
import { TenantApi } from './tenant.api';
import { Tenant } from './tenant.models';
import { TenantDialogs } from './tenant-dialogs.service';

const PAGE_SIZE = 20;
const SEARCH_DEBOUNCE_MS = 300;

/** Danh sách khách thuê: tìm kiếm, phân trang, thêm/sửa/xóa. */
@Component({
  selector: 'app-tenants-page',
  imports: [
    FormsModule,
    NzAlertModule,
    NzButtonModule,
    NzIconModule,
    NzInputModule,
    NzPaginationModule,
    NzSelectModule,
    NzSpinModule,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './tenants.page.html',
  styleUrl: './tenants.page.scss',
})
export class TenantsPage {
  private readonly api = inject(TenantApi);
  private readonly dialogs = inject(TenantDialogs);
  private readonly confirm = inject(ConfirmService);
  private readonly message = inject(NzMessageService);
  protected readonly store = inject(CurrentPropertyStore);

  protected readonly pageSize = PAGE_SIZE;
  protected readonly tenants = signal<Tenant[]>([]);
  protected readonly total = signal(0);
  /** Số trang trên giao diện bắt đầu từ 1 (backend bắt đầu từ 0). */
  protected readonly pageIndex = signal(1);
  protected readonly query = signal('');
  protected readonly loading = signal(false);
  protected readonly loadFailed = signal(false);

  /** Cơ sở để xuất danh sách tạm trú; mặc định là cơ sở đang chọn ở thanh trên cùng. */
  private readonly exportChoice = signal<number | null>(null);
  protected readonly exportPropertyId = computed(
    () => this.exportChoice() ?? this.store.currentId(),
  );
  protected readonly exporting = signal(false);

  private readonly search$ = new Subject<string>();
  /** Bỏ qua kết quả của lần tải cũ khi người dùng gõ tiếp hoặc chuyển trang. */
  private loadSeq = 0;

  constructor() {
    this.search$
      .pipe(
        debounceTime(SEARCH_DEBOUNCE_MS),
        distinctUntilChanged(),
        takeUntilDestroyed(inject(DestroyRef)),
      )
      .subscribe((text) => {
        this.query.set(text);
        this.pageIndex.set(1);
        void this.load();
      });
    void this.load();
  }

  protected chooseExportProperty(id: number): void {
    this.exportChoice.set(id);
  }

  /** Tải file CSV khách thuê của cơ sở đã chọn để chủ trọ tự khai báo tạm trú. */
  protected async exportResidence(): Promise<void> {
    const propertyId = this.exportPropertyId();
    if (propertyId === null || this.exporting()) return;
    this.exporting.set(true);
    try {
      const { blob, fileName } = await firstValueFrom(this.api.exportCsv(propertyId));
      saveBlob(blob, fileName);
      this.message.success(`Đã tải file ${fileName}`);
    } catch (error) {
      this.message.error((await apiErrorFromBlobError(error)).message);
    } finally {
      this.exporting.set(false);
    }
  }

  protected onSearch(text: string): void {
    this.search$.next(text);
  }

  protected changePage(index: number): void {
    this.pageIndex.set(index);
    void this.load();
  }

  protected reload(): void {
    void this.load();
  }

  protected async add(): Promise<void> {
    if (await this.dialogs.openForm()) {
      this.message.success('Đã thêm khách thuê');
      await this.load();
    }
  }

  protected async edit(tenant: Tenant): Promise<void> {
    if (await this.dialogs.openForm(tenant)) {
      this.message.success('Đã lưu thông tin khách');
      await this.load();
    }
  }

  protected remove(tenant: Tenant): void {
    this.confirm.confirmDelete({
      title: `Xóa khách "${tenant.fullName}"?`,
      content: 'Khách từng thuê phòng thì không xóa được.',
      action: async () => {
        await firstValueFrom(this.api.delete(tenant.id));
        this.message.success('Đã xóa khách');
        await this.load();
      },
    });
  }

  private async load(): Promise<void> {
    const seq = ++this.loadSeq;
    this.loading.set(true);
    this.loadFailed.set(false);
    try {
      const page = await firstValueFrom(
        this.api.list(this.query(), this.pageIndex() - 1, PAGE_SIZE),
      );
      if (seq !== this.loadSeq) return;
      // Xóa khách cuối của trang cuối thì lùi về trang trước thay vì hiện trang trống.
      if (page.content.length === 0 && this.pageIndex() > 1) {
        this.pageIndex.update((index) => index - 1);
        return this.load();
      }
      this.tenants.set(page.content);
      this.total.set(page.totalElements);
    } catch {
      // errorInterceptor đã báo lỗi; hiện nút "Thử lại" để người dùng không bị kẹt.
      if (seq === this.loadSeq) this.loadFailed.set(true);
    } finally {
      if (seq === this.loadSeq) this.loading.set(false);
    }
  }
}
