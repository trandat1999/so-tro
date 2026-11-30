import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, shareReplay, throwError } from 'rxjs';
import { API_BASE } from '../../core/api/api-config';
import { Bank } from './bank.models';

/** Danh sách ngân hàng hỗ trợ QR. Tải một lần rồi dùng lại; lỗi thì lần sau thử tải lại. */
@Injectable({ providedIn: 'root' })
export class BankApi {
  private readonly http = inject(HttpClient);
  private cache$: Observable<Bank[]> | null = null;

  list(): Observable<Bank[]> {
    this.cache$ ??= this.http.get<Bank[]>(`${API_BASE}/banks`).pipe(
      catchError((error: unknown) => {
        this.cache$ = null;
        return throwError(() => error);
      }),
      shareReplay({ bufferSize: 1, refCount: false }),
    );
    return this.cache$;
  }
}
