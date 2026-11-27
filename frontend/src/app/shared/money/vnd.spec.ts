import { formatVnd, groupThousands, vndInputFormatter, vndInputParser } from './vnd';
import { VndPipe } from './vnd.pipe';

describe('formatVnd', () => {
  it('formats with dot separators and the đ suffix', () => {
    expect(formatVnd(1500000)).toBe('1.500.000đ');
    expect(formatVnd(3500)).toBe('3.500đ');
    expect(formatVnd(0)).toBe('0đ');
    expect(formatVnd(999)).toBe('999đ');
    expect(formatVnd(1000)).toBe('1.000đ');
  });

  it('accepts numeric strings as sent by some APIs', () => {
    expect(formatVnd('2000000')).toBe('2.000.000đ');
  });

  it('rounds to whole dong since VND has no decimals', () => {
    expect(formatVnd(1500.4)).toBe('1.500đ');
    expect(formatVnd(1500.6)).toBe('1.501đ');
  });

  it('formats negative amounts (for debt adjustments)', () => {
    expect(formatVnd(-1500000)).toBe('-1.500.000đ');
  });

  it('returns an empty string for missing or invalid values', () => {
    expect(formatVnd(null)).toBe('');
    expect(formatVnd(undefined)).toBe('');
    expect(formatVnd('')).toBe('');
    expect(formatVnd('abc')).toBe('');
  });

  it('works as a pipe', () => {
    expect(new VndPipe().transform(20000)).toBe('20.000đ');
  });
});

describe('money input helpers', () => {
  it('groups thousands while typing', () => {
    expect(groupThousands(1234567)).toBe('1.234.567');
    expect(vndInputFormatter(3500)).toBe('3.500');
  });

  it('parses the formatted text back to a number', () => {
    expect(vndInputParser('1.500.000')).toBe(1500000);
    expect(vndInputParser('3.500 đ')).toBe(3500);
  });

  it('parses empty text to NaN so the field counts as empty', () => {
    expect(vndInputParser('')).toBeNaN();
    expect(vndInputParser('abc')).toBeNaN();
  });
});
