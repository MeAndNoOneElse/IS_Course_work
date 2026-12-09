/**
 * Validates a `returnUrl` query parameter before navigating after login.
 * Only internal absolute paths are accepted (open-redirect protection).
 */
export function sanitizeReturnUrl(
  raw: string | null | undefined,
  fallback: string,
): string {
  if (raw === null || raw === undefined) {
    return fallback;
  }
  const value = raw.trim();
  if (!value.startsWith('/')) {
    return fallback;
  }
  if (value.startsWith('//') || value.includes('\\')) {
    return fallback;
  }
  const path = value.split(/[?#]/, 1)[0];
  if (path === '/login' || path === '/register') {
    return fallback;
  }
  return value;
}
