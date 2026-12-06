const HOUR_MS = 60 * 60 * 1000;

function pad2(value: number): string {
  return value < 10 ? `0${value}` : String(value);
}

function formatDate(date: Date): string {
  return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())}`;
}

function formatDateTime(date: Date): string {
  return `${formatDate(date)}T${pad2(date.getHours())}:${pad2(date.getMinutes())}:${pad2(
    date.getSeconds(),
  )}`;
}

const DATE_TIME_RE = /^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2})(?::(\d{2}))?/;
const DATE_RE = /^(\d{4})-(\d{2})-(\d{2})/;

export class DateUtil {
  static todayIso(): string {
    return formatDate(new Date());
  }

  static monthStartIso(): string {
    const now = new Date();
    return `${now.getFullYear()}-${pad2(now.getMonth() + 1)}-01`;
  }

  static toApiDate(value: Date | string | null | undefined): string | null {
    if (value === null || value === undefined) {
      return null;
    }
    if (value instanceof Date) {
      return Number.isNaN(value.getTime()) ? null : formatDate(value);
    }
    const match = DATE_RE.exec(value);
    if (match) {
      return `${match[1]}-${match[2]}-${match[3]}`;
    }
    const parsed = new Date(value);
    return Number.isNaN(parsed.getTime()) ? null : formatDate(parsed);
  }

  static toApiDateTime(value: Date | string | null | undefined): string | null {
    if (value === null || value === undefined) {
      return null;
    }
    if (value instanceof Date) {
      return Number.isNaN(value.getTime()) ? null : formatDateTime(value);
    }
    const match = DATE_TIME_RE.exec(value);
    if (match) {
      return `${match[1]}-${match[2]}-${match[3]}T${match[4]}:${match[5]}:${match[6] ?? '00'}`;
    }
    const dateOnly = DATE_RE.exec(value);
    if (dateOnly) {
      return `${dateOnly[1]}-${dateOnly[2]}-${dateOnly[3]}T00:00:00`;
    }
    const parsed = new Date(value);
    return Number.isNaN(parsed.getTime()) ? null : formatDateTime(parsed);
  }

  static parseApiDateTime(value: string | null | undefined): Date | null {
    if (!value) {
      return null;
    }
    const match = DATE_TIME_RE.exec(value);
    if (!match) {
      return null;
    }
    const date = new Date(
      Number(match[1]),
      Number(match[2]) - 1,
      Number(match[3]),
      Number(match[4]),
      Number(match[5]),
      match[6] ? Number(match[6]) : 0,
    );
    return Number.isNaN(date.getTime()) ? null : date;
  }

  static addDays(value: Date, days: number): Date {
    const result = new Date(value.getTime());
    result.setDate(result.getDate() + days);
    return result;
  }

  static ceilHours(startIso: string, endIso: string): number {
    const start = DateUtil.parseApiDateTime(startIso);
    const end = DateUtil.parseApiDateTime(endIso);
    if (!start || !end) {
      return 1;
    }
    return Math.max(1, Math.ceil((end.getTime() - start.getTime()) / HOUR_MS));
  }
}
