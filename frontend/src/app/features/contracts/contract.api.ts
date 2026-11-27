import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE } from '../../core/api/api-config';
import { MAX_PAGE_SIZE, PageResponse } from '../../shared/models/page';
import {
  Contract,
  CreateContractRequest,
  EndContractRequest,
  Settlement,
  UpdateContractRequest,
} from './contract.models';

@Injectable({ providedIn: 'root' })
export class ContractApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_BASE}/contracts`;

  /** Mọi hợp đồng của một phòng (mới nhất trước), cả đã kết thúc. */
  listByRoom(roomId: number): Observable<PageResponse<Contract>> {
    const params = new HttpParams().set('roomId', roomId).set('page', 0).set('size', MAX_PAGE_SIZE);
    return this.http.get<PageResponse<Contract>>(this.url, { params });
  }

  get(id: number): Observable<Contract> {
    return this.http.get<Contract>(`${this.url}/${id}`);
  }

  create(request: CreateContractRequest): Observable<Contract> {
    return this.http.post<Contract>(this.url, request);
  }

  update(id: number, request: UpdateContractRequest): Observable<Contract> {
    return this.http.put<Contract>(`${this.url}/${id}`, request);
  }

  /** Xem trước quyết toán, không lưu gì. */
  settlement(id: number, endDate: string, otherCharges: number): Observable<Settlement> {
    const params = new HttpParams().set('endDate', endDate).set('otherCharges', otherCharges);
    return this.http.get<Settlement>(`${this.url}/${id}/settlement`, { params });
  }

  end(id: number, request: EndContractRequest): Observable<Contract> {
    return this.http.post<Contract>(`${this.url}/${id}/end`, request);
  }

  /** Hủy hợp đồng (xóa mềm). Hợp đồng đang hiệu lực thì phòng về trống. */
  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
