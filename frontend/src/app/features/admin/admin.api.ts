import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE } from '../../core/api/api-config';
import {
  AdminOwnerDetail,
  AdminOwnerSummary,
  AdminPage,
  AdminSummary,
} from './admin.models';

@Injectable({ providedIn: 'root' })
export class AdminApi {
  private readonly http = inject(HttpClient);

  summary(): Observable<AdminSummary> {
    return this.http.get<AdminSummary>(`${API_BASE}/admin/summary`);
  }

  me(): Observable<{ name: string; phone: string }> {
    return this.http.get<{ name: string; phone: string }>(`${API_BASE}/admin/me`);
  }

  owners(query: string, page: number): Observable<AdminPage<AdminOwnerSummary>> {
    let params = new HttpParams().set('page', page).set('size', 20);
    if (query.trim()) params = params.set('q', query.trim());
    return this.http.get<AdminPage<AdminOwnerSummary>>(`${API_BASE}/admin/owners`, { params });
  }

  owner(id: number): Observable<AdminOwnerDetail> {
    return this.http.get<AdminOwnerDetail>(`${API_BASE}/admin/owners/${id}`);
  }

  resetPassword(id: number, newPassword: string): Observable<void> {
    return this.http.post<void>(`${API_BASE}/admin/owners/${id}/password`, { newPassword });
  }

  disable(id: number): Observable<AdminOwnerDetail> {
    return this.http.post<AdminOwnerDetail>(`${API_BASE}/admin/owners/${id}/disable`, {});
  }

  enable(id: number): Observable<AdminOwnerDetail> {
    return this.http.post<AdminOwnerDetail>(`${API_BASE}/admin/owners/${id}/enable`, {});
  }
}
