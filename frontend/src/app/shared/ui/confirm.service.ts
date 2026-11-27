import { Injectable, inject } from '@angular/core';
import { NzModalService } from 'ng-zorro-antd/modal';

export interface ConfirmDeleteOptions {
  title: string;
  content?: string;
  /** Chữ trên nút xác nhận, mặc định "Xóa". */
  okText?: string;
  /** Chữ trên nút từ chối, mặc định "Không xóa". */
  cancelText?: string;
  /** Việc cần làm khi người dùng xác nhận (gọi API xóa). Hộp thoại hiện trạng thái chờ đến khi xong. */
  action: () => Promise<unknown>;
}

/** Hộp thoại xác nhận xóa dùng chung: chữ rõ, nút lớn, nút xóa màu đỏ. */
@Injectable({ providedIn: 'root' })
export class ConfirmService {
  private readonly modal = inject(NzModalService);

  confirmDelete(options: ConfirmDeleteOptions): void {
    this.modal.confirm({
      nzTitle: options.title,
      nzContent: options.content,
      nzOkText: options.okText ?? 'Xóa',
      nzOkDanger: true,
      nzCancelText: options.cancelText ?? 'Không xóa',
      // Lỗi đã được errorInterceptor báo cho người dùng; luôn đóng hộp thoại để tránh kẹt.
      nzOnOk: () => options.action().catch(() => undefined),
    });
  }
}
