import { Injectable, Type, inject } from '@angular/core';
import { NzModalService } from 'ng-zorro-antd/modal';
import { lastValueFrom } from 'rxjs';

export interface OpenDialogOptions<D> {
  title: string;
  /** Dữ liệu truyền vào dialog, đọc bằng inject(NZ_MODAL_DATA). */
  data?: D;
}

/**
 * Mở form trong hộp thoại với cấu hình thống nhất. Component dialog tự có nút Hủy/Lưu và gọi
 * NzModalRef.close(kếtQuả) khi lưu xong; đóng bằng nút X hoặc Hủy cho kết quả undefined.
 */
@Injectable({ providedIn: 'root' })
export class DialogService {
  private readonly modal = inject(NzModalService);

  open<D, R>(component: Type<unknown>, options: OpenDialogOptions<D>): Promise<R | undefined> {
    const ref = this.modal.create<unknown, D, R>({
      nzTitle: options.title,
      nzContent: component,
      nzData: options.data,
      nzFooter: null,
      nzCentered: true,
      nzMaskClosable: false,
      nzWidth: 'min(480px, 94vw)',
    });
    return lastValueFrom(ref.afterClose, { defaultValue: undefined });
  }
}
