import { Injectable, inject } from '@angular/core';
import { DialogService } from '../../shared/ui/dialog.service';
import { Tenant } from './tenant.models';
import { TenantFormData, TenantFormDialog } from './tenant-form.dialog';

/** Mở form thêm/sửa khách; trả về khách đã lưu (hoặc undefined nếu người dùng hủy). */
@Injectable({ providedIn: 'root' })
export class TenantDialogs {
  private readonly dialogs = inject(DialogService);

  openForm(tenant?: Tenant): Promise<Tenant | undefined> {
    return this.dialogs.open<TenantFormData, Tenant>(TenantFormDialog, {
      title: tenant ? 'Sửa thông tin khách' : 'Thêm khách thuê',
      data: { tenant },
    });
  }
}
