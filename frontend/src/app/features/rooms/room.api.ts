import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE } from '../../core/api/api-config';
import { MAX_PAGE_SIZE, PageResponse } from '../../shared/models/page';
import { Room, RoomRequest } from './room.models';

@Injectable({ providedIn: 'root' })
export class RoomApi {
  private readonly http = inject(HttpClient);

  private url(propertyId: number): string {
    return `${API_BASE}/properties/${propertyId}/rooms`;
  }

  list(propertyId: number): Observable<PageResponse<Room>> {
    const params = new HttpParams().set('page', 0).set('size', MAX_PAGE_SIZE);
    return this.http.get<PageResponse<Room>>(this.url(propertyId), { params });
  }

  get(propertyId: number, roomId: number): Observable<Room> {
    return this.http.get<Room>(`${this.url(propertyId)}/${roomId}`);
  }

  create(propertyId: number, request: RoomRequest): Observable<Room> {
    return this.http.post<Room>(this.url(propertyId), request);
  }

  update(propertyId: number, roomId: number, request: RoomRequest): Observable<Room> {
    return this.http.put<Room>(`${this.url(propertyId)}/${roomId}`, request);
  }

  delete(propertyId: number, roomId: number): Observable<void> {
    return this.http.delete<void>(`${this.url(propertyId)}/${roomId}`);
  }
}
