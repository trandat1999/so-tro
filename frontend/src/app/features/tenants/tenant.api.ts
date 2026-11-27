import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { API_BASE, SKIP_ERROR_TOAST } from '../../core/api/api-config';
import { fileNameFromContentDisposition } from '../../shared/download/download';
import { PageResponse } from '../../shared/models/page';
import { Tenant, TenantRequest } from './tenant.models';

@Injectable({ providedIn: 'root' })
export class TenantApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_BASE}/tenants`;

  /** Tìm theo họ tên hoặc số điện thoại; trang đánh số từ 0 như backend. */
  list(query: string, page: number, size: number): Observable<PageResponse<Tenant>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (query.trim() !== '') params = params.set('q', query.trim());
    return this.http.get<PageResponse<Tenant>>(this.url, { params });
  }

  create(request: TenantRequest): Observable<Tenant> {
    return this.http.post<Tenant>(this.url, request);
  }

  update(id: number, request: TenantRequest): Observable<Tenant> {
    return this.http.put<Tenant>(`${this.url}/${id}`, request);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }

  /**
   * Tải danh sách khách thuê của một cơ sở dạng CSV (UTF-8 có BOM) để chủ trọ tự khai báo tạm trú.
   * Cần Bearer token nên tải bằng HttpClient (blob) rồi mới lưu thành file. Trang tự hiện lỗi
   * (body lỗi là blob nên errorInterceptor không đọc được) nên bỏ toast chung.
   */
  exportCsv(
    propertyId: number,
    delimiter = EXPORT_DELIMITER,
  ): Observable<{ blob: Blob; fileName: string }> {
    const params = new HttpParams().set('propertyId', propertyId).set('delimiter', delimiter);
    return this.http
      .get(`${this.url}/export`, {
        params,
        observe: 'response',
        responseType: 'blob',
        context: new HttpContext().set(SKIP_ERROR_TOAST, true),
      })
      .pipe(
        map((response) => ({
          blob: response.body ?? new Blob([], { type: 'text/csv' }),
          fileName: fileNameFromContentDisposition(
            response.headers.get('Content-Disposition'),
            EXPORT_FALLBACK_FILE_NAME,
          ),
        })),
      );
  }
}

/** Dấu phân cách mặc định: Excel tiếng Việt dùng dấu chấm phẩy. */
export const EXPORT_DELIMITER = ';';
export const EXPORT_FALLBACK_FILE_NAME = 'khach-thue-tam-tru.csv';
