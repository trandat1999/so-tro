import { Injectable, inject } from '@angular/core';
import { NzMessageService } from 'ng-zorro-antd/message';
import { firstValueFrom } from 'rxjs';
import { ConfirmService } from '../../shared/ui/confirm.service';
import { DialogService } from '../../shared/ui/dialog.service';
import { CurrentPropertyStore } from './current-property.store';
import { PropertyApi } from './property.api';
import { PropertyFormData, PropertyFormDialog } from './property-form.dialog';
import { Property } from './property.models';

/** Thêm/sửa/xóa cơ sở và cập nhật lại danh sách + cơ sở đang chọn, dùng chung cho nhiều màn hình. */
@Injectable({ providedIn: 'root' })
export class PropertyActions {
  private readonly dialogs = inject(DialogService);
  private readonly confirm = inject(ConfirmService);
  private readonly api = inject(PropertyApi);
  private readonly store = inject(CurrentPropertyStore);
  private readonly message = inject(NzMessageService);

  /** Mở form thêm (hoặc sửa nếu có property). Cơ sở vừa thêm sẽ được chọn luôn. */
  async openForm(property?: Property): Promise<void> {
    const saved = await this.dialogs.open<PropertyFormData, Property>(PropertyFormDialog, {
      title: property ? 'Sửa cơ sở' : 'Thêm cơ sở',
      data: { property },
    });
    if (!saved) return;
    await this.store.load();
    if (!property) this.store.select(saved.id);
    this.message.success(property ? 'Đã lưu thay đổi' : 'Đã thêm cơ sở');
  }

  remove(property: Property): void {
    this.confirm.confirmDelete({
      title: `Xóa cơ sở "${property.name}"?`,
      content: 'Các dịch vụ của cơ sở này cũng sẽ bị xóa. Cơ sở còn phòng thì không xóa được.',
      action: async () => {
        await firstValueFrom(this.api.delete(property.id));
        await this.store.load();
        this.message.success('Đã xóa cơ sở');
      },
    });
  }
}
