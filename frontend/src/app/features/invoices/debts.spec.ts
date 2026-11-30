import { debtsByRoom, pickLatestOpenInvoice, sortDebts, totalDebt } from './debts';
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

describe('pickLatestOpenInvoice', () => {
  it('picks the newest period and ignores settled invoices', () => {
    const latest = pickLatestOpenInvoice([
      invoice(1, 7, '2026-09', 300),
      invoice(2, 7, '2026-11', 800),
      invoice(3, 7, '2026-10', 500),
      invoice(4, 7, '2026-12', 0),
    ]);
    expect(latest?.id).toBe(2);
  });

  it('skips invoices whose debt was already carried to a later invoice', () => {
    const carried = {
      ...invoice(5, 7, '2026-11', 300),
      carriedOver: true,
      carriedToPeriod: '2026-12',
    };
    expect(pickLatestOpenInvoice([carried, invoice(1, 7, '2026-10', 200)])?.id).toBe(1);
    expect(pickLatestOpenInvoice([carried])).toBeNull();
    // Bản API cũ không có carriedOver, hoặc carriedOver=false: vẫn chọn bình thường.
    expect(pickLatestOpenInvoice([{ ...carried, carriedOver: false }])?.id).toBe(5);
  });

  it('breaks a period tie with the larger id', () => {
    const latest = pickLatestOpenInvoice([
      invoice(12, 7, '2026-11', 300),
      invoice(10, 7, '2026-11', 300),
    ]);
    expect(latest?.id).toBe(12);
  });

  it('returns null when nothing is open', () => {
    expect(pickLatestOpenInvoice([])).toBeNull();
    expect(pickLatestOpenInvoice([invoice(1, 7, '2026-11', 0)])).toBeNull();
  });
});
