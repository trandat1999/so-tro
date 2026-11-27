import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE } from '../../core/api/api-config';
import { DashboardSummary } from './dashboard.models';

@Injectable({ providedIn: 'root' })
export class DashboardApi {
  private readonly http = inject(HttpClient);

  summary(propertyId: number, period: string): Observable<DashboardSummary> {
    const params = new HttpParams().set('propertyId', propertyId).set('period', period);
    return this.http.get<DashboardSummary>(`${API_BASE}/dashboard/summary`, { params });
  }
}
