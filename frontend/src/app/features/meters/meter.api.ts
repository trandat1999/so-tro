import { HttpClient, HttpContext, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE, SKIP_ERROR_TOAST } from '../../core/api/api-config';
import { MeterBulkRequest, MeterBulkResponse, MeterSheet, MeterWarning } from './meter.models';

@Injectable({ providedIn: 'root' })
export class MeterApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_BASE}/meter-readings`;

  sheet(propertyId: number, period: string): Observable<MeterSheet> {
    const params = new HttpParams().set('propertyId', propertyId).set('period', period);
    return this.http.get<MeterSheet>(this.url, { params });
  }

  /**
   * Lưu cả bảng. Có cảnh báo chưa xác nhận thì backend trả 409 (không lưu gì); trang tự đọc cảnh báo
   * từ lỗi nên không để errorInterceptor hiện thông báo lỗi chung.
   */
  saveBulk(request: MeterBulkRequest): Observable<MeterBulkResponse> {
    return this.http.put<MeterBulkResponse>(`${this.url}/bulk`, request, {
      context: new HttpContext().set(SKIP_ERROR_TOAST, true),
    });
  }
}

/**
 * Lỗi 409 kèm danh sách cảnh báo cần chủ trọ xác nhận. Trả null nếu đây là lỗi khác
 * (lỗi cứng 400 có fieldErrors, mất mạng...).
 */
export function extractMeterWarnings(error: unknown): MeterWarning[] | null {
  if (!(error instanceof HttpErrorResponse) || error.status !== 409) return null;
  const body: unknown = error.error;
  const warnings = (body as { warnings?: unknown } | null)?.warnings;
  return Array.isArray(warnings) && warnings.length > 0 ? (warnings as MeterWarning[]) : null;
}
