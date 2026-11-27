import {
  daysBetween,
  formatDisplayDate,
  formatDisplayDateTime,
  parseIsoDate,
  todayIso,
  toIsoDate,
} from './dates';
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

  it('shows an instant in Vietnam time', () => {
    // 11:30 UTC = 18:30 giờ Việt Nam; 17:30 UTC ngày 31/12 đã sang ngày 1/1 năm sau.
    expect(formatDisplayDateTime('2026-11-27T11:30:00Z')).toBe('27/11/2026 18:30');
    expect(formatDisplayDateTime('2026-12-31T17:30:00Z')).toBe('01/01/2027 00:30');
    expect(formatDisplayDateTime('')).toBe('');
    expect(formatDisplayDateTime('not a date')).toBe('');
  });
});

describe('todayIso / daysBetween', () => {
  it('uses the Vietnam date even when UTC is still the previous day', () => {
    expect(todayIso(new Date('2026-11-27T18:30:00Z'))).toBe('2026-11-28');
    expect(todayIso(new Date('2026-11-27T10:00:00Z'))).toBe('2026-11-27');
  });

  it('counts days between ISO dates across months, leap years and in both directions', () => {
    expect(daysBetween('2026-11-27', '2026-11-27')).toBe(0);
    expect(daysBetween('2026-11-27', '2026-12-10')).toBe(13);
    expect(daysBetween('2028-02-28', '2028-03-01')).toBe(2);
    expect(daysBetween('2026-11-27', '2026-11-20')).toBe(-7);
  });
});
