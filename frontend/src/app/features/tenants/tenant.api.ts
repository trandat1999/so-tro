import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE } from '../../core/api/api-config';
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
}
