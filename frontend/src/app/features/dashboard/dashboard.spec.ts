import { buildDashboardView, daysLeftLabel } from './dashboard';
import { DashboardSummary } from './dashboard.models';

const SUMMARY: DashboardSummary = {
  period: '2026-11',
  rooms: { empty: 3, occupied: 8, maintenance: 1 },
  billedTotal: 15000000,
  paidTotal: 9500000,
  outstandingTotal: 5500000,
  debtRooms: [
    { roomId: 2, roomCode: '102', debt: 3000000, unpaidInvoices: 2 },
    { roomId: 1, roomCode: '101', debt: 2500000, unpaidInvoices: 1 },
  ],
  expiringContracts: [
    {
      contractId: 10,
      roomId: 5,
      roomCode: '201',
      representativeName: 'Nguyễn Văn An',
      plannedEndDate: '2026-12-10',
      rentPrice: 1500000,
    },
    {
      contractId: 11,
      roomId: 6,
      roomCode: '202',
      representativeName: null,
      plannedEndDate: '2026-11-27',
      rentPrice: 1200000,
    },
  ],
};

describe('buildDashboardView', () => {
  it('maps room counts into four cards including the number of rooms in debt', () => {
    const view = buildDashboardView(SUMMARY, '2026-11-27');
    expect(view.counts.map((c) => [c.key, c.label, c.value])).toEqual([
      ['empty', 'Phòng trống', 3],
      ['occupied', 'Đang ở', 8],
      ['maintenance', 'Bảo trì', 1],
      ['debt', 'Phòng đang nợ', 2],
    ]);
  });

  it('maps the monthly totals', () => {
    const view = buildDashboardView(SUMMARY, '2026-11-27');
    expect(view.money.map((m) => [m.key, m.label, m.value])).toEqual([
      ['billed', 'Phải thu', 15000000],
      ['paid', 'Đã thu', 9500000],
      ['outstanding', 'Còn nợ', 5500000],
    ]);
  });

  it('keeps the debt rooms in the order the backend returned them', () => {
    const view = buildDashboardView(SUMMARY, '2026-11-27');
    expect(view.debtRooms.map((r) => r.roomCode)).toEqual(['102', '101']);
  });

  it('adds the remaining days and a fallback tenant name to expiring contracts', () => {
    const view = buildDashboardView(SUMMARY, '2026-11-27');
    expect(view.expiring).toEqual([
      expect.objectContaining({
        roomCode: '201',
        tenantName: 'Nguyễn Văn An',
        daysLeft: 13,
        daysLabel: 'còn 13 ngày',
      }),
      expect.objectContaining({
        roomCode: '202',
        tenantName: 'Chưa có người đại diện',
        daysLeft: 0,
        daysLabel: 'hôm nay',
      }),
    ]);
  });

  it('copes with a response that is missing parts', () => {
    const view = buildDashboardView({ period: '2026-11' } as DashboardSummary, '2026-11-27');
    expect(view.counts.map((c) => c.value)).toEqual([0, 0, 0, 0]);
    expect(view.money.map((m) => m.value)).toEqual([0, 0, 0]);
    expect(view.debtRooms).toEqual([]);
    expect(view.expiring).toEqual([]);
  });
});

describe('daysLeftLabel', () => {
  it('words today, tomorrow, later and overdue in Vietnamese', () => {
    expect(daysLeftLabel(0)).toBe('hôm nay');
    expect(daysLeftLabel(1)).toBe('ngày mai');
    expect(daysLeftLabel(30)).toBe('còn 30 ngày');
    expect(daysLeftLabel(-3)).toBe('quá hạn 3 ngày');
  });
});
