import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, forkJoin, map } from 'rxjs';
import { API_BASE } from '../../core/api/api-config';
import { MAX_PAGE_SIZE, PageResponse } from '../../shared/models/page';
import {
  GenerateInvoicesRequest,
  GenerateInvoicesResult,
  InvoiceDetail,
  InvoiceStatus,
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

  /** Trang đánh số từ 0 như backend. period/status bỏ trống = không lọc. */
  list(
    propertyId: number,
    filter: { period?: string | null; status?: InvoiceStatusFilter },
    page: number,
    size: number,
  ): Observable<PageResponse<InvoiceSummary>> {
    let params = new HttpParams().set('propertyId', propertyId).set('page', page).set('size', size);
    if (filter.period) params = params.set('period', filter.period);
    if (filter.status && filter.status !== 'ALL') params = params.set('status', filter.status);
    return this.http.get<PageResponse<InvoiceSummary>>(this.url, { params });
  }

  get(id: number): Observable<InvoiceDetail> {
    return this.http.get<InvoiceDetail>(`${this.url}/${id}`);
  }

  /** Phòng đang nợ, nợ nhiều nhất trước. */
  debts(propertyId: number): Observable<RoomDebt[]> {
    const params = new HttpParams().set('propertyId', propertyId);
    return this.http.get<RoomDebt[]>(`${this.url}/debts`, { params });
  }

  /**
   * Mọi hóa đơn chưa thu đủ của cơ sở (mọi kỳ). Backend không có bộ lọc "chưa thu đủ" nên gộp
   * hai trạng thái UNPAID và PARTIAL.
   */
  listOutstanding(propertyId: number): Observable<InvoiceSummary[]> {
    const byStatus = (status: InvoiceStatus) =>
      this.list(propertyId, { status }, 0, MAX_PAGE_SIZE).pipe(map((page) => page.content));
    return forkJoin([byStatus('UNPAID'), byStatus('PARTIAL')]).pipe(
      map(([unpaid, partial]) => [...unpaid, ...partial]),
    );
  }
}
