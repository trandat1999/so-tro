import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE, SKIP_ERROR_TOAST } from '../../core/api/api-config';
import { PublicInvoice } from './public-invoice.models';

@Injectable({ providedIn: 'root' })
export class PublicInvoiceApi {
  private readonly http = inject(HttpClient);

  /**
   * Không cần đăng nhập. Trang tự hiện thông báo thân thiện cho 404/429 nên bỏ toast chung.
   */
  get(token: string): Observable<PublicInvoice> {
    return this.http.get<PublicInvoice>(
      `${API_BASE}/public/invoices/${encodeURIComponent(token)}`,
      {
        context: new HttpContext().set(SKIP_ERROR_TOAST, true),
      },
    );
  }
}
