import { InvoiceLine } from './invoice.models';
import { lineMath, lineTypeLabel } from './invoice-lines';

function line(overrides: Partial<InvoiceLine>): InvoiceLine {
  return {
    type: 'ELECTRIC',
    description: 'Tiền điện',
    unit: 'kWh',
    quantity: 125,
    unitPrice: 3500,
    amount: 437500,
    ...overrides,
  };
}

describe('invoice lines', () => {
  it('labels every line type in Vietnamese', () => {
    expect(lineTypeLabel(line({ type: 'RENT' }))).toBe('Tiền phòng');
    expect(lineTypeLabel(line({ type: 'ELECTRIC' }))).toBe('Điện');
    expect(lineTypeLabel(line({ type: 'WATER' }))).toBe('Nước');
    expect(lineTypeLabel(line({ type: 'FIXED' }))).toBe('Phí cố định');
    expect(lineTypeLabel(line({ type: 'PER_PERSON' }))).toBe('Theo người');
    expect(lineTypeLabel(line({ type: 'DEBT' }))).toBe('Công nợ kỳ trước');
  });

  it('shows quantity times unit price for metered and service lines', () => {
    expect(lineMath(line({}))).toBe('125 kWh × 3.500đ');
    expect(lineMath(line({ type: 'WATER', unit: 'm³', quantity: 4.5, unitPrice: 20000 }))).toBe(
      '4,5 m³ × 20.000đ',
    );
    expect(
      lineMath(line({ type: 'PER_PERSON', unit: 'người', quantity: 2, unitPrice: 100000 })),
    ).toBe('2 người × 100.000đ');
  });

  it('shows nothing for rent and carried-over debt', () => {
    expect(lineMath(line({ type: 'RENT', unit: null }))).toBe('');
    expect(lineMath(line({ type: 'DEBT', unit: null }))).toBe('');
  });
});
