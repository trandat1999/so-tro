import { formatDisplayDate, parseIsoDate, toIsoDate } from './dates';
import { DisplayDatePipe } from './display-date.pipe';

describe('dates', () => {
  it('formats ISO dates as dd/MM/yyyy', () => {
    expect(formatDisplayDate('2026-11-05')).toBe('05/11/2026');
    expect(new DisplayDatePipe().transform('2026-02-28')).toBe('28/02/2026');
  });

  it('returns an empty string for missing or malformed values', () => {
    expect(formatDisplayDate(null)).toBe('');
    expect(formatDisplayDate(undefined)).toBe('');
    expect(formatDisplayDate('')).toBe('');
    expect(formatDisplayDate('27/11/2026')).toBe('');
  });

  it('round-trips a local date without timezone shift', () => {
    const date = parseIsoDate('2026-03-01');
    expect([date.getFullYear(), date.getMonth(), date.getDate()]).toEqual([2026, 2, 1]);
    expect(toIsoDate(date)).toBe('2026-03-01');
  });

  it('handles leap day', () => {
    expect(toIsoDate(new Date(2028, 1, 29))).toBe('2028-02-29');
  });
});
