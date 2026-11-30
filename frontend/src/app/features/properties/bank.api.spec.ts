import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { BankApi } from './bank.api';

describe('BankApi', () => {
  let backend: HttpTestingController;
  let api: BankApi;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    backend = TestBed.inject(HttpTestingController);
    api = TestBed.inject(BankApi);
  });

  afterEach(() => backend.verify());

  it('loads the list once and serves later calls from the cache', () => {
    const results: unknown[] = [];
    api.list().subscribe((banks) => results.push(banks));
    api.list().subscribe((banks) => results.push(banks));
    backend.expectOne('/api/v1/banks').flush([{ name: 'MB', fullName: 'Ngân hàng TMCP Quân đội' }]);

    api.list().subscribe((banks) => results.push(banks));
    backend.expectNone('/api/v1/banks');
    expect(results).toHaveLength(3);
  });

  it('tries again after a failed load', () => {
    api.list().subscribe({ error: () => undefined });
    backend.expectOne('/api/v1/banks').flush({}, { status: 500, statusText: 'Server Error' });

    let banks: unknown;
    api.list().subscribe((value) => (banks = value));
    backend.expectOne('/api/v1/banks').flush([]);
    expect(banks).toEqual([]);
  });
});
