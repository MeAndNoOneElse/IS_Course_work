import { DateUtil } from './date.util';

// Covers DateUtil, Module M1.
describe('DateUtil', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date(2026, 11, 10, 10, 0, 0));
  });

  afterEach(() => vi.useRealTimers());

  it('todayIso/monthStartIso use local date parts', () => {
    expect(DateUtil.todayIso()).toBe('2026-12-10');
    expect(DateUtil.monthStartIso()).toBe('2026-12-01');
  });

  it('toApiDate handles Date, date strings, datetime strings, null, and invalid values', () => {
    expect(DateUtil.toApiDate(new Date(2026, 11, 10))).toBe('2026-12-10');
    expect(DateUtil.toApiDate('2026-12-10')).toBe('2026-12-10');
    expect(DateUtil.toApiDate('2026-12-10T10:00:00')).toBe('2026-12-10');
    expect(DateUtil.toApiDate(null)).toBeNull();
    expect(DateUtil.toApiDate(undefined)).toBeNull();
    expect(DateUtil.toApiDate('not-a-date')).toBeNull();
    expect(DateUtil.toApiDate(new Date(Number.NaN))).toBeNull();
  });

  it('toApiDateTime preserves local wall-clock time and adds missing seconds', () => {
    expect(DateUtil.toApiDateTime(new Date(2026, 11, 10, 10, 5, 7))).toBe(
      '2026-12-10T10:05:07',
    );
    expect(DateUtil.toApiDateTime('2026-12-10T10:00')).toBe('2026-12-10T10:00:00');
    expect(DateUtil.toApiDateTime('2026-12-10T10:00:30')).toBe('2026-12-10T10:00:30');
    expect(DateUtil.toApiDateTime('2026-12-10')).toBe('2026-12-10T00:00:00');
    expect(DateUtil.toApiDateTime(null)).toBeNull();
    expect(DateUtil.toApiDateTime('bad')).toBeNull();
  });

  it('parseApiDateTime returns a local Date and rejects invalid input', () => {
    const parsed = DateUtil.parseApiDateTime('2026-12-10T10:05:07');
    expect(parsed?.getFullYear()).toBe(2026);
    expect(parsed?.getMonth()).toBe(11);
    expect(parsed?.getDate()).toBe(10);
    expect(parsed?.getHours()).toBe(10);
    expect(parsed?.getMinutes()).toBe(5);
    expect(parsed?.getSeconds()).toBe(7);
    expect(DateUtil.parseApiDateTime(null)).toBeNull();
    expect(DateUtil.parseApiDateTime('bad')).toBeNull();
  });

  it('addDays preserves the time and crosses month boundaries', () => {
    const result = DateUtil.addDays(new Date(2026, 11, 30, 10, 0, 0), 3);
    expect(result.getFullYear()).toBe(2027);
    expect(result.getMonth()).toBe(0);
    expect(result.getDate()).toBe(2);
    expect(result.getHours()).toBe(10);
  });

  it('ceilHours rounds up and never returns less than 1', () => {
    expect(DateUtil.ceilHours('2026-12-10T10:00:00', '2026-12-10T14:00:00')).toBe(4);
    expect(DateUtil.ceilHours('2026-12-10T10:00:00', '2026-12-10T10:30:00')).toBe(1);
    expect(DateUtil.ceilHours('bad', '2026-12-10T10:30:00')).toBe(1);
  });
});
