import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE } from '../../core/api/api-config';
import { MAX_PAGE_SIZE, PageResponse } from '../../shared/models/page';
import { Property, PropertyRequest } from './property.models';

@Injectable({ providedIn: 'root' })
export class PropertyApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_BASE}/properties`;

  list(): Observable<PageResponse<Property>> {
    const params = new HttpParams().set('page', 0).set('size', MAX_PAGE_SIZE);
    return this.http.get<PageResponse<Property>>(this.url, { params });
  }

  create(request: PropertyRequest): Observable<Property> {
    return this.http.post<Property>(this.url, request);
  }

  update(id: number, request: PropertyRequest): Observable<Property> {
    return this.http.put<Property>(`${this.url}/${id}`, request);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
