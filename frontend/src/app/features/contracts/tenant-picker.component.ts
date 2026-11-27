import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  input,
  model,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzIconModule } from 'ng-zorro-antd/icon';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { Subject, debounceTime, distinctUntilChanged, firstValueFrom } from 'rxjs';
import { TenantApi } from '../tenants/tenant.api';
import { Tenant, TenantSummary } from '../tenants/tenant.models';
import { TenantDialogs } from '../tenants/tenant-dialogs.service';
import { MAX_TENANTS_PER_CONTRACT } from './contract.models';

const RESULT_SIZE = 20;
const SEARCH_DEBOUNCE_MS = 300;

/**
 * Chọn khách cho hợp đồng: danh sách đã chọn (đặt người đại diện, bỏ chọn),
 * ô tìm khách có sẵn và nút thêm khách mới ngay tại chỗ.
 */
@Component({
  selector: 'app-tenant-picker',
  imports: [NzButtonModule, NzIconModule, NzInputModule, NzSpinModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './tenant-picker.component.html',
  styleUrl: './tenant-picker.component.scss',
})
export class TenantPickerComponent {
  private readonly api = inject(TenantApi);
  private readonly dialogs = inject(TenantDialogs);

  readonly tenants = model<TenantSummary[]>([]);
  readonly representativeId = model<number | null>(null);
  /** Thông báo lỗi kiểm tra (ví dụ chưa chọn khách) do form cha truyền vào. */
  readonly error = input<string | null>(null);

  protected readonly maxTenants = MAX_TENANTS_PER_CONTRACT;
  protected readonly results = signal<Tenant[]>([]);
  protected readonly loading = signal(false);
  protected readonly loadFailed = signal(false);
  protected readonly query = signal('');

  protected readonly full = computed(() => this.tenants().length >= MAX_TENANTS_PER_CONTRACT);
  /** Kết quả tìm kiếm, bỏ những khách đã chọn. */
  protected readonly available = computed(() => {
    const chosen = new Set(this.tenants().map((tenant) => tenant.id));
    return this.results().filter((tenant) => !chosen.has(tenant.id));
  });

  private readonly search$ = new Subject<string>();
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
        void this.load();
      });
    void this.load();
  }

  protected onSearch(text: string): void {
    this.search$.next(text);
  }

  protected reload(): void {
    void this.load();
  }

  protected pick(tenant: Tenant): void {
    if (this.full()) return;
    const summary: TenantSummary = {
      id: tenant.id,
      fullName: tenant.fullName,
      phone: tenant.phone,
    };
    const wasEmpty = this.tenants().length === 0;
    this.tenants.update((list) => [...list, summary]);
    // Khách đầu tiên được chọn tự làm người đại diện cho đỡ thêm một bước.
    if (wasEmpty || this.representativeId() === null) this.representativeId.set(summary.id);
  }

  protected remove(tenantId: number): void {
    this.tenants.update((list) => list.filter((tenant) => tenant.id !== tenantId));
    if (this.representativeId() === tenantId) {
      this.representativeId.set(this.tenants()[0]?.id ?? null);
    }
  }

  protected setRepresentative(tenantId: number): void {
    this.representativeId.set(tenantId);
  }

  protected async addNew(): Promise<void> {
    const saved = await this.dialogs.openForm();
    if (!saved) return;
    this.pick(saved);
    await this.load();
  }

  private async load(): Promise<void> {
    const seq = ++this.loadSeq;
    this.loading.set(true);
    this.loadFailed.set(false);
    try {
      const page = await firstValueFrom(this.api.list(this.query(), 0, RESULT_SIZE));
      if (seq === this.loadSeq) this.results.set(page.content);
    } catch {
      // errorInterceptor đã báo lỗi; cho phép thử lại.
      if (seq === this.loadSeq) this.loadFailed.set(true);
    } finally {
      if (seq === this.loadSeq) this.loading.set(false);
    }
  }
}
