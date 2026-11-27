import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzIconModule } from 'ng-zorro-antd/icon';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NzSpinModule } from 'ng-zorro-antd/spin';
import { NzTagModule } from 'ng-zorro-antd/tag';
import { firstValueFrom } from 'rxjs';
import { VndPipe } from '../../../shared/money/vnd.pipe';
import { ConfirmService } from '../../../shared/ui/confirm.service';
import { DialogService } from '../../../shared/ui/dialog.service';
import { CurrentPropertyStore } from '../../properties/current-property.store';
import { ServiceApi } from './service.api';
import { SERVICE_TYPE_LABELS, ServiceItem } from './service.models';
import { ServiceFormData, ServiceFormDialog } from './service-form.dialog';

/** Dịch vụ và đơn giá (điện, nước, wifi, rác...) của cơ sở đang chọn. */
@Component({
  selector: 'app-service-list',
  imports: [NzAlertModule, NzButtonModule, NzIconModule, NzSpinModule, NzTagModule, VndPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './service-list.component.html',
})
export class ServiceListComponent {
  private readonly api = inject(ServiceApi);
  private readonly dialogs = inject(DialogService);
  private readonly confirm = inject(ConfirmService);
  private readonly message = inject(NzMessageService);
  protected readonly store = inject(CurrentPropertyStore);

  protected readonly services = signal<ServiceItem[]>([]);
  protected readonly loading = signal(false);
  protected readonly loadFailed = signal(false);
  protected readonly typeLabels = SERVICE_TYPE_LABELS;

  /** Bỏ qua kết quả của lần tải cũ khi người dùng đổi cơ sở giữa chừng. */
  private loadSeq = 0;

  constructor() {
    effect(() => {
      const propertyId = this.store.currentId();
      untracked(() => void this.load(propertyId));
    });
  }

  protected reload(): void {
    void this.load(this.store.currentId());
  }

  protected add(): void {
    void this.openForm({}, 'Thêm dịch vụ');
  }

  protected edit(service: ServiceItem): void {
    void this.openForm({ service }, `Sửa ${service.name}`);
  }

  protected remove(service: ServiceItem): void {
    this.confirm.confirmDelete({
      title: `Xóa dịch vụ "${service.name}"?`,
      content: 'Các hóa đơn sau này sẽ không tính khoản này nữa.',
      action: async () => {
        await firstValueFrom(this.api.delete(service.id));
        this.message.success('Đã xóa dịch vụ');
        await this.load(this.store.currentId());
      },
    });
  }

  private async openForm(extra: Partial<ServiceFormData>, title: string): Promise<void> {
    const propertyId = this.store.currentId();
    if (propertyId === null) return;
    const saved = await this.dialogs.open<ServiceFormData, ServiceItem>(ServiceFormDialog, {
      title,
      data: { propertyId, ...extra },
    });
    if (!saved) return;
    this.message.success('Đã lưu dịch vụ');
    await this.load(propertyId);
  }

  private async load(propertyId: number | null): Promise<void> {
    const seq = ++this.loadSeq;
    this.loadFailed.set(false);
    if (propertyId === null) {
      this.services.set([]);
      this.loading.set(false);
      return;
    }
    this.loading.set(true);
    try {
      const list = await firstValueFrom(this.api.list(propertyId));
      if (seq === this.loadSeq) this.services.set(list);
    } catch {
      if (seq === this.loadSeq) this.loadFailed.set(true);
    } finally {
      if (seq === this.loadSeq) this.loading.set(false);
    }
  }
}
