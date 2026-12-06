import { sanitizeReturnUrl } from './return-url';

// Covers FR-UI-AUTH-06 (open-redirect protection), PLAYBOOK §4.6, Module M1.
describe('sanitizeReturnUrl', () => {
  const fallback = '/search';

  it.each([
    ['/app/inventory', '/app/inventory'],
    ['/search?spotId=1&size=160', '/search?spotId=1&size=160'],
    ['/my/bookings/42', '/my/bookings/42'],
    ['/forbidden', '/forbidden'],
    ['/app', '/app'],
  ])('keeps internal path %s', (raw, expected) => {
    expect(sanitizeReturnUrl(raw, fallback)).toBe(expected);
  });

  it.each([
    [''],
    ['   '],
    [null],
    [undefined],
    ['//evil.example'],
    ['///evil.example'],
    ['\\evil.example'],
    ['/\\evil.example'],
    ['/login'],
    ['/login?returnUrl=/app'],
    ['/register'],
    ['/register?x=1'],
    ['https://evil.example/app'],
    ['http://evil.example'],
    ['app/inventory'],
    ['javascript:alert(1)'],
  ])('falls back for unsafe value %s', (raw) => {
    expect(sanitizeReturnUrl(raw, fallback)).toBe(fallback);
  });

  it('uses the provided fallback verbatim', () => {
    const customFallback = '/app';
    expect(sanitizeReturnUrl('//evil.example', customFallback)).toBe(customFallback);
    expect(sanitizeReturnUrl(null, customFallback)).toBe(customFallback);
  });
});
