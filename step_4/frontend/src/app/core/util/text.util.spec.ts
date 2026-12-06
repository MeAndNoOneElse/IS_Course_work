import { DASH, isBlank, orDash, truncate } from './text.util';

// Covers text.util helpers, Module M1.
describe('text.util', () => {
  it('isBlank treats null/undefined/whitespace as blank', () => {
    expect(isBlank(null)).toBe(true);
    expect(isBlank(undefined)).toBe(true);
    expect(isBlank('')).toBe(true);
    expect(isBlank('   ')).toBe(true);
    expect(isBlank('a')).toBe(false);
  });

  it('truncate handles non-positive maxLength and the ellipsis boundary', () => {
    expect(truncate('abcdef', 0)).toBe('');
    expect(truncate('abcdef', -1)).toBe('');
    expect(truncate('abc', 3)).toBe('abc');
    expect(truncate('abcdef', 4)).toBe('abc…');
  });

  it('orDash returns the value or the em dash', () => {
    expect(orDash(null)).toBe(DASH);
    expect(orDash('   ')).toBe(DASH);
    expect(orDash('value')).toBe('value');
  });
});
