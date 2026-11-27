import { SETTLEMENT_NOTE, describeRefund } from './settlement';

describe('describeRefund', () => {
  it('shows a positive refund as money returned to the customer', () => {
    expect(describeRefund({ refundAmount: 1250000 })).toEqual({
      label: 'Hoàn lại cho khách',
      amount: 1250000,
      customerOwes: false,
    });
  });

  it('shows zero as nothing owed either way (not "customer owes")', () => {
    expect(describeRefund({ refundAmount: 0 })).toEqual({
      label: 'Hoàn lại cho khách',
      amount: 0,
      customerOwes: false,
    });
  });

  it('shows a negative refund as an extra amount the customer must pay, as a positive number', () => {
    expect(describeRefund({ refundAmount: -300000 })).toEqual({
      label: 'Khách còn phải trả thêm',
      amount: 300000,
      customerOwes: true,
    });
  });

  it('warns that electricity, water and previous debt are not included yet', () => {
    expect(SETTLEMENT_NOTE).toBe('Chưa bao gồm tiền điện nước và công nợ kỳ trước.');
  });
});
