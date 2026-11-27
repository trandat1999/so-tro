import { debtsByRoom, latestOutstandingInvoiceByRoom, sortDebts, totalDebt } from './debts';
import { InvoiceSummary, RoomDebt } from './invoice.models';

function debt(roomId: number, roomCode: string, amount: number): RoomDebt {
  return { roomId, roomCode, debt: amount, unpaidInvoices: 1 };
}

function invoice(id: number, roomId: number, period: string, outstanding: number): InvoiceSummary {
  return {
    id,
    contractId: 1,
    roomId,
    roomCode: String(roomId),
    period,
    totalAmount: 1000000,
    paidAmount: 1000000 - outstanding,
    outstanding,
    status: outstanding === 0 ? 'PAID' : 'UNPAID',
    dueDate: null,
  } as InvoiceSummary;
}

describe('sortDebts', () => {
  it('puts the biggest debt first and breaks ties by natural room code without mutating input', () => {
    const input = [debt(1, '10', 100), debt(2, '9', 100), debt(3, '101', 900)];
    expect(sortDebts(input).map((d) => d.roomCode)).toEqual(['101', '9', '10']);
    expect(input.map((d) => d.roomCode)).toEqual(['10', '9', '101']);
  });
});

describe('debtsByRoom / totalDebt', () => {
  it('indexes by room id and ignores zero debts', () => {
    const map = debtsByRoom([debt(1, '101', 500), debt(2, '102', 0)]);
    expect(map.get(1)?.debt).toBe(500);
    expect(map.has(2)).toBe(false);
  });

  it('sums the debt', () => {
    expect(totalDebt([debt(1, '101', 500000), debt(2, '102', 1250000)])).toBe(1750000);
    expect(totalDebt([])).toBe(0);
  });
});

describe('latestOutstandingInvoiceByRoom', () => {
  it('picks the newest period per room and ignores settled invoices', () => {
    const map = latestOutstandingInvoiceByRoom([
      invoice(1, 7, '2026-09', 300),
      invoice(2, 7, '2026-11', 800),
      invoice(3, 7, '2026-10', 500),
      invoice(4, 8, '2026-11', 0),
      invoice(5, 9, '2026-10', 100),
    ]);
    expect(map.get(7)?.id).toBe(2);
    expect(map.has(8)).toBe(false);
    expect(map.get(9)?.id).toBe(5);
  });

  it('breaks a period tie with the larger id', () => {
    const map = latestOutstandingInvoiceByRoom([
      invoice(10, 7, '2026-11', 300),
      invoice(12, 7, '2026-11', 300),
    ]);
    expect(map.get(7)?.id).toBe(12);
  });
});
