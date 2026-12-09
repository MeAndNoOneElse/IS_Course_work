export type QueryValue = string | number | boolean | null | undefined;

export function compactParams(source: Record<string, QueryValue>): Record<string, string> {
  const result: Record<string, string> = {};
  for (const [key, value] of Object.entries(source)) {
    if (value === null || value === undefined || value === '') {
      continue;
    }
    result[key] = String(value);
  }
  return result;
}

export function parsePage(value: string | null, fallback = 0): number {
  if (value === null) {
    return fallback;
  }
  const parsed = Number.parseInt(value, 10);
  if (Number.isNaN(parsed) || parsed < 0) {
    return fallback;
  }
  return parsed;
}

export function parsePageSize(value: string | null): 10 | 20 | 50 {
  if (value === '10') {
    return 10;
  }
  if (value === '50') {
    return 50;
  }
  return 20;
}

export function parseOptionalInt(value: string | null): number | undefined {
  if (value === null || value === '') {
    return undefined;
  }
  const parsed = Number.parseInt(value, 10);
  return Number.isNaN(parsed) ? undefined : parsed;
}

export function parseOptionalBool(value: string | null): boolean | undefined {
  if (value === 'true') {
    return true;
  }
  if (value === 'false') {
    return false;
  }
  return undefined;
}
