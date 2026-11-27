import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE, SKIP_ERROR_TOAST } from '../../core/api/api-config';
import { Payment, RecordPaymentRequest } from './payment.models';

@Injectable({ providedIn: 'root' })
export class PaymentApi {
  private readonly http = inject(HttpClient);

  /** Các lần thu còn hiệu lực của một hóa đơn (không gồm lần đã xóa). */
  list(invoiceId: number): Observable<Payment[]> {
    return this.http.get<Payment[]>(`${API_BASE}/invoices/${invoiceId}/payments`);
  }

  /**
   * Ghi nhận một lần thu. Hộp thoại thu tiền tự hiện lỗi ngay trong hộp thoại (409 vượt số nợ,
   * hóa đơn đã chuyển nợ...) nên tắt thông báo lỗi chung của errorInterceptor.
   */
  record(invoiceId: number, request: RecordPaymentRequest): Observable<Payment> {
    return this.http.post<Payment>(`${API_BASE}/invoices/${invoiceId}/payments`, request, {
      context: new HttpContext().set(SKIP_ERROR_TOAST, true),
    });
  }

  /** Xóa mềm một lần thu. */
  delete(paymentId: number): Observable<void> {
    return this.http.delete<void>(`${API_BASE}/payments/${paymentId}`);
  }
}
