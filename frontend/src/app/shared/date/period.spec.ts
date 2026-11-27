import {
  currentPeriod,
  formatPeriod,
  isFuturePeriod,
  isValidPeriod,
  periodOrCurrent,
  shiftPeriod,
} from './period';

describe('period helpers', () => {
  it('uses the Vietnam time zone for the current month', () => {
    // 17:30 UTC ngày 31/10 đã là 00:30 ngày 1/11 ở Việt Nam (UTC+7).
    expect(currentPeriod(new Date('2026-10-31T17:30:00Z'))).toBe('2026-11');
    expect(currentPeriod(new Date('2026-10-31T16:59:00Z'))).toBe('2026-10');
  });

  it('shifts across year boundaries', () => {
    expect(shiftPeriod('2026-01', -1)).toBe('2025-12');
    expect(shiftPeriod('2025-12', 1)).toBe('2026-01');
    expect(shiftPeriod('2026-11', -12)).toBe('2025-11');
  });

  it('formats a period for display', () => {
    expect(formatPeriod('2026-11')).toBe('Tháng 11/2026');
    expect(formatPeriod('')).toBe('');
    expect(formatPeriod('abc')).toBe('');
  });

  it('validates the YYYY-MM shape', () => {
    expect(isValidPeriod('2026-11')).toBe(true);
    expect(isValidPeriod('2026-13')).toBe(false);
    expect(isValidPeriod('2026-1')).toBe(false);
    expect(isValidPeriod(null)).toBe(false);
  });

  it('detects future periods', () => {
    const now = new Date('2026-11-27T05:00:00Z');
    expect(isFuturePeriod('2026-12', now)).toBe(true);
    expect(isFuturePeriod('2026-11', now)).toBe(false);
  });

  it('falls back to the current month for bad or future query values', () => {
    const now = new Date('2026-11-27T05:00:00Z');
    expect(periodOrCurrent('2026-09', now)).toBe('2026-09');
    expect(periodOrCurrent('2027-01', now)).toBe('2026-11');
    expect(periodOrCurrent('xyz', now)).toBe('2026-11');
    expect(periodOrCurrent(null, now)).toBe('2026-11');
  });
});
