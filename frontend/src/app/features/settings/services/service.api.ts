import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE } from '../../../core/api/api-config';
import { ServiceCreateRequest, ServiceItem, ServiceUpdateRequest } from './service.models';

@Injectable({ providedIn: 'root' })
export class ServiceApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_BASE}/services`;

  list(propertyId: number): Observable<ServiceItem[]> {
    return this.http.get<ServiceItem[]>(this.url, {
      params: new HttpParams().set('propertyId', propertyId),
    });
  }

  create(request: ServiceCreateRequest): Observable<ServiceItem> {
    return this.http.post<ServiceItem>(this.url, request);
  }

  update(id: number, request: ServiceUpdateRequest): Observable<ServiceItem> {
    return this.http.put<ServiceItem>(`${this.url}/${id}`, request);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
