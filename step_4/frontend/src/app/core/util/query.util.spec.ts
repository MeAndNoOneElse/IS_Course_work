import {
  compactParams,
  parsePage,
  parsePageSize,
  parseOptionalBool,
  parseOptionalInt,
} from './query.util';

// Covers query.util helpers, Module M1.
describe('query.util', () => {
  it('compactParams drops null/undefined/empty and stringifies values', () => {
    expect(
      compactParams({
        a: 'x',
        b: 0,
        c: true,
        d: false,
        e: null,
        f: undefined,
        g: '',
      }),
    ).toEqual({ a: 'x', b: '0', c: 'true', d: 'false' });
  });

  it('parsePage falls back for null/invalid/negative values', () => {
    expect(parsePage(null)).toBe(0);
    expect(parsePage(null, 3)).toBe(3);
    expect(parsePage('2')).toBe(2);
    expect(parsePage('-1')).toBe(0);
    expect(parsePage('abc')).toBe(0);
  });

  it('parsePageSize only accepts 10/20/50', () => {
    expect(parsePageSize('10')).toBe(10);
    expect(parsePageSize('20')).toBe(20);
    expect(parsePageSize('50')).toBe(50);
    expect(parsePageSize('30')).toBe(20);
    expect(parsePageSize(null)).toBe(20);
  });

  it('parseOptionalInt returns undefined for null/empty/invalid', () => {
    expect(parseOptionalInt(null)).toBeUndefined();
    expect(parseOptionalInt('')).toBeUndefined();
    expect(parseOptionalInt('abc')).toBeUndefined();
    expect(parseOptionalInt('42')).toBe(42);
    expect(parseOptionalInt('-2')).toBe(-2);
  });

  it('parseOptionalBool only accepts true/false', () => {
    expect(parseOptionalBool('true')).toBe(true);
    expect(parseOptionalBool('false')).toBe(false);
    expect(parseOptionalBool('yes')).toBeUndefined();
    expect(parseOptionalBool(null)).toBeUndefined();
  });
});
