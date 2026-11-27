import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { API_BASE, SKIP_ERROR_TOAST } from '../../core/api/api-config';
import { MAX_PAGE_SIZE, PageResponse } from '../../shared/models/page';
import { pickLatestOpenInvoice } from './debts';
import {
  GenerateInvoicesRequest,
  GenerateInvoicesResult,
  InvoiceDetail,
  InvoiceStatusFilter,
  InvoiceSummary,
  RoomDebt,
} from './invoice.models';

@Injectable({ providedIn: 'root' })
export class InvoiceApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_BASE}/invoices`;

  /** Sinh (hoặc tính lại) hóa đơn của cả cơ sở cho một kỳ. Chạy lại không tạo trùng. */
  generate(request: GenerateInvoicesRequest): Observable<GenerateInvoicesResult> {
    return this.http.post<GenerateInvoicesResult>(`${this.url}/generate`, request);
  }

  /**
   * Trang đánh số từ 0 như backend. period/status bỏ trống = không lọc. Bộ lọc "OPEN" (chưa thu đủ)
   * gửi openOnly=true để backend trả đúng UNPAID + PARTIAL và phân trang chuẩn.
   */
  list(
    propertyId: number,
    filter: { period?: string | null; status?: InvoiceStatusFilter; roomId?: number },
    page: number,
    size: number,
  ): Observable<PageResponse<InvoiceSummary>> {
    let params = new HttpParams().set('propertyId', propertyId).set('page', page).set('size', size);
    if (filter.period) params = params.set('period', filter.period);
    if (filter.status === 'OPEN') params = params.set('openOnly', true);
    else if (filter.status && filter.status !== 'ALL') params = params.set('status', filter.status);
    if (filter.roomId !== undefined) params = params.set('roomId', filter.roomId);
    return this.http.get<PageResponse<InvoiceSummary>>(this.url, { params });
  }

  /**
   * Hóa đơn chưa thu đủ mới nhất của một phòng (kỳ lớn nhất, bằng nhau thì id lớn nhất), hoặc null.
   * Công nợ kỳ trước đã gộp vào hóa đơn kỳ sau nên đây là hóa đơn chủ trọ nên thu tiền.
   */
  latestOpen(propertyId: number, roomId: number): Observable<InvoiceSummary | null> {
    return this.list(propertyId, { status: 'OPEN', roomId }, 0, MAX_PAGE_SIZE).pipe(
      map((page) => pickLatestOpenInvoice(page.content)),
    );
  }

  get(id: number): Observable<InvoiceDetail> {
    return this.http.get<InvoiceDetail>(`${this.url}/${id}`);
  }

  /**
   * Phòng đang nợ, nợ nhiều nhất trước. `quiet`: màn hình chỉ dùng công nợ làm thông tin thêm và tự
   * hiện cảnh báo nhẹ khi lỗi, nên không hiện thông báo lỗi chung (toast).
   */
  debts(propertyId: number, quiet = false): Observable<RoomDebt[]> {
    const params = new HttpParams().set('propertyId', propertyId);
    const context = new HttpContext().set(SKIP_ERROR_TOAST, quiet);
    return this.http.get<RoomDebt[]>(`${this.url}/debts`, { params, context });
  }
}
