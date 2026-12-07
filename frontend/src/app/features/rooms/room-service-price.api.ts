import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE } from '../../core/api/api-config';
import { RoomServicePrice, RoomServicePriceUpdate } from './room-service-price.models';

@Injectable({ providedIn: 'root' })
export class RoomServicePriceApi {
  private readonly http = inject(HttpClient);

  private url(propertyId: number, roomId: number): string {
    return `${API_BASE}/properties/${propertyId}/rooms/${roomId}/service-prices`;
  }

  list(propertyId: number, roomId: number): Observable<RoomServicePrice[]> {
    return this.http.get<RoomServicePrice[]>(this.url(propertyId, roomId));
  }

  /** Thay toàn bộ giá riêng. Dịch vụ không gửi sẽ về giá của nhà. */
  replace(
    propertyId: number,
    roomId: number,
    request: RoomServicePriceUpdate,
  ): Observable<RoomServicePrice[]> {
    return this.http.put<RoomServicePrice[]>(this.url(propertyId, roomId), request);
  }
}
