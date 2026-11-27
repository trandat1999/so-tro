import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { vi as dateFnsVi } from 'date-fns/locale/vi';
import { provideNzDateFnsAdapter } from 'ng-zorro-antd/core/time';
import { provideNzI18n, vi_VN } from 'ng-zorro-antd/i18n';
import { NZ_MODAL_DATA, NzModalRef } from 'ng-zorro-antd/modal';
import { TokenStorage } from '../../core/auth/token-storage';
import { provideAppUi } from '../../core/ui/ui.providers';
import { RecordPaymentData, RecordPaymentDialog } from './record-payment.dialog';

const DATA: RecordPaymentData = {
  invoiceId: 5,
  roomCode: '101',
  periodLabel: 'Tháng 11/2026',
  outstanding: 1500000,
};

describe('RecordPaymentDialog', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<RecordPaymentDialog>;
  let el: HTMLElement;
  const close = vi.fn();

  beforeEach(() => {
    close.mockReset();
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideNzI18n(vi_VN),
        provideNzDateFnsAdapter({ locale: dateFnsVi }),
        provideAppUi(),
        { provide: NZ_MODAL_DATA, useValue: DATA },
        { provide: NzModalRef, useValue: { close } },
      ],
    });
    TestBed.inject(TokenStorage).write({ accessToken: 'a', refreshToken: 'r' });
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(RecordPaymentDialog);
    el = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  afterEach(() => localStorage.clear());

  function amountInput(): HTMLInputElement {
    return el.querySelector<HTMLInputElement>('nz-input-number input')!;
  }

  function type(input: HTMLInputElement, value: string): void {
    input.value = value;
    input.dispatchEvent(new Event('input'));
    input.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  function submit(): void {
    el.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    fixture.detectChanges();
  }

  it('prefills the amount with the outstanding debt in 1.500.000 format and offers only cash and transfer', () => {
    expect(el.textContent).toContain('Phòng 101 · Tháng 11/2026');
    expect(amountInput().value).toBe('1.500.000');
    const methods = [...el.querySelectorAll('label[nz-radio-button]')].map((l) =>
      l.textContent?.trim(),
    );
    expect(methods).toEqual(['Tiền mặt', 'Chuyển khoản']);
    expect(el.textContent).not.toContain('Trừ cọc');
  });

  it('records the full outstanding amount by cash without sending paidAt or note', async () => {
    submit();
    const req = backend.expectOne('/api/v1/invoices/5/payments');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ amount: 1500000, method: 'CASH' });
    req.flush({
      id: 9,
      invoiceId: 5,
      amount: 1500000,
      method: 'CASH',
      paidAt: '2026-11-27T11:30:00Z',
      note: null,
    });
    await fixture.whenStable();
    expect(close).toHaveBeenCalledWith(expect.objectContaining({ id: 9 }));
  });

  it('refuses an amount above the outstanding debt without calling the server', () => {
    type(amountInput(), '2000000');
    submit();
    expect(el.textContent).toContain('Số tiền thu không được vượt quá số còn nợ (1.500.000đ)');
    backend.expectNone('/api/v1/invoices/5/payments');
  });

  it('refuses a zero amount', () => {
    type(amountInput(), '0');
    submit();
    expect(el.textContent).toContain('Số tiền thu phải lớn hơn 0');
    backend.expectNone('/api/v1/invoices/5/payments');
  });

  it('shows the backend message inside the dialog when the invoice was carried over', async () => {
    type(amountInput(), '500000');
    submit();
    backend.expectOne('/api/v1/invoices/5/payments').flush(
      {
        code: 'INVOICE_CARRIED_OVER',
        message:
          'Công nợ hóa đơn này đã chuyển sang hóa đơn kỳ sau, hãy thu tiền ở hóa đơn mới nhất',
        fieldErrors: [],
      },
      { status: 409, statusText: 'Conflict' },
    );
    await fixture.whenStable();
    fixture.detectChanges();

    expect(el.querySelector('nz-alert')?.textContent).toContain('đã chuyển sang hóa đơn kỳ sau');
    expect(close).not.toHaveBeenCalled();
  });

  it('shows PAYMENT_EXCEEDS_DEBT from the backend inside the dialog', async () => {
    submit();
    backend.expectOne('/api/v1/invoices/5/payments').flush(
      {
        code: 'PAYMENT_EXCEEDS_DEBT',
        message: 'Số tiền thu vượt quá số còn nợ',
        fieldErrors: [],
      },
      { status: 409, statusText: 'Conflict' },
    );
    await fixture.whenStable();
    fixture.detectChanges();
    expect(el.querySelector('nz-alert')?.textContent).toContain('Số tiền thu vượt quá số còn nợ');
  });
});
