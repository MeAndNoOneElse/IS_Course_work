export const DASH = '—';

export function isBlank(value: string | null | undefined): boolean {
  return value === null || value === undefined || value.trim() === '';
}

export function truncate(value: string, maxLength: number): string {
  if (maxLength <= 0) {
    return '';
  }
  return value.length <= maxLength ? value : `${value.slice(0, maxLength - 1)}…`;
}

export function orDash(value: string | null | undefined): string {
  return isBlank(value) ? DASH : (value as string);
}
