import { Injectable, inject } from '@angular/core';
import { Router } from '@angular/router';
import { NzMessageService } from 'ng-zorro-antd/message';
import { firstValueFrom } from 'rxjs';
import { invoiceDetailPath } from '../../core/app-paths';
import { InvoiceApi } from './invoice.api';

/**
 * Nút "Thu tiền" của một phòng: tìm hóa đơn chưa thu đủ mới nhất của phòng rồi mở thẳng màn hình hóa đơn
 * để ghi nhận thanh toán. Dùng chung cho Tổng quan, Công nợ, chi tiết phòng và sơ đồ phòng.
 * Chỉ tìm khi bấm nút để các danh sách không phải gọi API cho từng phòng.
 */
@Injectable({ providedIn: 'root' })
export class CollectPayment {
  private readonly api = inject(InvoiceApi);
  private readonly router = inject(Router);
  private readonly message = inject(NzMessageService);

  /** Trả về true nếu đã chuyển sang hóa đơn cần thu. Lỗi mạng đã được errorInterceptor báo. */
  async open(propertyId: number, roomId: number): Promise<boolean> {
    try {
      const invoice = await firstValueFrom(this.api.latestOpen(propertyId, roomId));
      if (!invoice) {
        this.message.warning('Phòng này không còn hóa đơn nào chưa thu đủ.');
        return false;
      }
      await this.router.navigateByUrl(invoiceDetailPath(invoice.id));
      return true;
    } catch {
      return false;
    }
  }
}
