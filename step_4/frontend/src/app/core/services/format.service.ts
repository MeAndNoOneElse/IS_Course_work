import { Injectable } from '@angular/core';

import { environment } from '@env/environment';

import { ENUM_LABELS } from '@core/i18n/enum-labels';
import { DASH, isBlank } from '@core/util/text.util';
import type { EnumGroup } from '@models/enums';

const UNKNOWN_LABEL = 'Неизвестно';

function pad2(value: number): string {
  return value < 10 ? `0${value}` : String(value);
}

function decimal(value: number, digits: number): string {
  return value.toFixed(digits).replace('.', ',');
}

@Injectable({ providedIn: 'root' })
export class FormatService {
  /**
   * Деньги — целыми рублями (fixes #3): десятые/копейки не показываются,
   * округление по правилам арифметики, знак сохраняется.
   */
  money(value: number | null | undefined): string {
    if (value === null || value === undefined || !Number.isFinite(value)) {
      return DASH;
    }
    const sign = value < 0 ? '−' : '';
    const rounded = Math.round(Math.abs(value));
    const grouped = String(rounded).replace(/\B(?=(\d{3})+(?!\d))/g, '\u00A0');
    return `${sign}${grouped}\u00A0₽`;
  }

  date(value: string | null | undefined): string {
    const parts = this.parseDateParts(value);
    if (!parts) {
      return DASH;
    }
    return `${pad2(parts.day)}.${pad2(parts.month)}.${parts.year}`;
  }

  dateTime(value: string | null | undefined): string {
    const parts = this.parseDateParts(value);
    if (!parts) {
      return DASH;
    }
    return `${pad2(parts.day)}.${pad2(parts.month)}.${parts.year}, ${pad2(parts.hour)}:${pad2(
      parts.minute,
    )}`;
  }

  duration(hours: number | null | undefined): string {
    if (hours === null || hours === undefined || !Number.isFinite(hours)) {
      return DASH;
    }
    const total = Math.max(0, Math.trunc(hours));
    const days = Math.floor(total / 24);
    const rest = total % 24;
    if (days === 0) {
      return `${rest} ч`;
    }
    if (rest === 0) {
      return `${days} д`;
    }
    return `${days} д ${rest} ч`;
  }

  days(value: number | null | undefined): string {
    if (value === null || value === undefined || !Number.isFinite(value)) {
      return DASH;
    }
    return `${Math.trunc(value)} дн.`;
  }

  percent(value: number | null | undefined, digits = 1): string {
    if (value === null || value === undefined || !Number.isFinite(value)) {
      return DASH;
    }
    return `${decimal(value, digits)} %`;
  }

  size(value: number | null | undefined): string {
    if (value === null || value === undefined || !Number.isFinite(value)) {
      return DASH;
    }
    return Number.isInteger(value) ? String(value) : decimal(value, 1);
  }

  enumLabel(group: EnumGroup, value: string | null | undefined): string {
    if (isBlank(value)) {
      return DASH;
    }
    const label = ENUM_LABELS[group][value as string];
    if (typeof label === 'string') {
      return label;
    }
    if (!environment.production) {
      console.warn(`[gp] Unknown ${group} value: ${value}`);
    }
    return UNKNOWN_LABEL;
  }

  private parseDateParts(
    value: string | null | undefined,
  ): { year: number; month: number; day: number; hour: number; minute: number } | null {
    if (isBlank(value)) {
      return null;
    }
    const match = /^(\d{4})-(\d{2})-(\d{2})(?:[T ](\d{2}):(\d{2}))?/.exec(value as string);
    if (!match) {
      return null;
    }
    return {
      year: Number(match[1]),
      month: Number(match[2]),
      day: Number(match[3]),
      hour: match[4] ? Number(match[4]) : 0,
      minute: match[5] ? Number(match[5]) : 0,
    };
  }
}
