import { FormControl } from '@angular/forms';
import {
  buildPaymentRequest,
  paymentAmountValidator,
  validatePaymentAmount,
} from './payment-request';

describe('validatePaymentAmount', () => {
  it('accepts any whole amount from 1 up to the outstanding debt', () => {
    expect(validatePaymentAmount(1, 1500000)).toBeNull();
    expect(validatePaymentAmount(500000, 1500000)).toBeNull();
    expect(validatePaymentAmount(1500000, 1500000)).toBeNull();
  });

  it('requires an amount', () => {
    expect(validatePaymentAmount(null, 1000)).toBe('Vui lòng nhập số tiền thu');
    expect(validatePaymentAmount(Number.NaN, 1000)).toBe('Vui lòng nhập số tiền thu');
  });

  it('rejects zero, negative and fractional amounts', () => {
    expect(validatePaymentAmount(0, 1000)).toBe('Số tiền thu phải lớn hơn 0');
    expect(validatePaymentAmount(-5, 1000)).toBe('Số tiền thu phải lớn hơn 0');
    expect(validatePaymentAmount(10.5, 1000)).toContain('số nguyên');
  });

  it('rejects paying more than is owed and names the outstanding amount', () => {
    expect(validatePaymentAmount(1500001, 1500000)).toBe(
      'Số tiền thu không được vượt quá số còn nợ (1.500.000đ)',
    );
  });
});

describe('paymentAmountValidator', () => {
  it('puts the Vietnamese message under the "message" key', () => {
    const validator = paymentAmountValidator(1000);
    expect(validator(new FormControl<number | null>(2000))).toEqual({
      message: 'Số tiền thu không được vượt quá số còn nợ (1.000đ)',
    });
    expect(validator(new FormControl<number | null>(1000))).toBeNull();
  });
});

describe('buildPaymentRequest', () => {
  it('omits paidAt and note when they are not provided', () => {
    expect(
      buildPaymentRequest({ amount: 500000, method: 'CASH', paidAt: null, note: '   ' }),
    ).toEqual({ amount: 500000, method: 'CASH' });
  });

  it('sends the chosen time as a UTC instant and a trimmed note', () => {
    const request = buildPaymentRequest({
      amount: 1200000,
      method: 'TRANSFER',
      paidAt: new Date('2026-11-27T11:30:00Z'),
      note: '  chuyển khoản MB  ',
    });
    expect(request).toEqual({
      amount: 1200000,
      method: 'TRANSFER',
      paidAt: '2026-11-27T11:30:00.000Z',
      note: 'chuyển khoản MB',
    });
  });

  it('cuts the note at 255 characters like the backend limit', () => {
    const request = buildPaymentRequest({
      amount: 1,
      method: 'CASH',
      paidAt: null,
      note: 'a'.repeat(300),
    });
    expect(request.note).toHaveLength(255);
  });
});
