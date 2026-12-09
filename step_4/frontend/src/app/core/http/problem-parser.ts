import { HttpErrorResponse } from '@angular/common/http';
import { Observable, of } from 'rxjs';
import { catchError, map } from 'rxjs/operators';

import type { ApiProblem, FieldError } from '@models/api.model';

const NETWORK_DETAIL = 'Нет связи с сервером';

const STATUS_DETAILS: Record<number, string> = {
  400: 'Некорректный запрос',
  401: 'Требуется вход',
  403: 'Недостаточно прав',
  404: 'Объект не найден',
  405: 'Операция не поддерживается',
  409: 'Конфликт данных',
  422: 'Некорректные данные',
  429: 'Слишком много запросов',
  500: 'Внутренняя ошибка сервера',
  502: 'Сервер недоступен',
  503: 'Сервис временно недоступен',
  504: 'Сервер не ответил вовремя',
};

function detailForStatus(status: number): string {
  return STATUS_DETAILS[status] ?? 'Не удалось выполнить операцию';
}

function isBlobLike(value: unknown): value is Blob {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  return Object.prototype.toString.call(value) === '[object Blob]';
}

function blobToText(blob: Blob): Promise<string> {
  const candidate = blob as Blob & { text?: () => Promise<string> };
  if (typeof candidate.text === 'function') {
    return candidate.text();
  }
  if (typeof FileReader !== 'undefined') {
    return new Promise<string>((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => resolve(typeof reader.result === 'string' ? reader.result : '');
      reader.onerror = () => reject(reader.error ?? new Error('Blob read failed'));
      reader.readAsText(blob);
    });
  }
  if (typeof Response !== 'undefined') {
    return new Response(blob).text();
  }
  return Promise.reject(new Error('Blob reading is not supported'));
}

function normalizeBody(body: unknown): Record<string, unknown> | null {
  if (body === null || body === undefined) {
    return null;
  }
  if (typeof body === 'string') {
    const trimmed = body.trim();
    if (!trimmed.startsWith('{') && !trimmed.startsWith('[')) {
      return null;
    }
    try {
      const parsed: unknown = JSON.parse(trimmed);
      return parsed && typeof parsed === 'object' && !Array.isArray(parsed)
        ? (parsed as Record<string, unknown>)
        : null;
    } catch {
      return null;
    }
  }
  if (typeof body === 'object' && !Array.isArray(body) && !isBlobLike(body)) {
    return body as Record<string, unknown>;
  }
  return null;
}

function normalizeErrors(raw: unknown): FieldError[] {
  if (!Array.isArray(raw)) {
    return [];
  }
  const result: FieldError[] = [];
  for (const entry of raw) {
    if (!entry || typeof entry !== 'object') {
      continue;
    }
    const record = entry as Record<string, unknown>;
    const field = record['field'];
    const message = record['message'];
    if (typeof field === 'string' && typeof message === 'string') {
      result.push({ field, message });
    }
  }
  return result;
}

/**
 * Normalizes an RFC 7807 problem body (or any HTTP error payload) into `ApiProblem`.
 * Never throws: malformed / HTML / empty bodies become `UNKNOWN`.
 */
export function parseProblemBody(body: unknown, status: number): ApiProblem {
  if (status === 0) {
    return {
      status: 0,
      code: 'NETWORK',
      detail: NETWORK_DETAIL,
      errors: [],
      network: true,
    };
  }

  const record = normalizeBody(body);
  if (!record) {
    return {
      status,
      code: 'UNKNOWN',
      detail: detailForStatus(status),
      errors: [],
      network: false,
    };
  }

  const rawCode = record['code'];
  const rawDetail = record['detail'];
  const code = typeof rawCode === 'string' && rawCode.trim() ? rawCode : 'UNKNOWN';
  const detail =
    typeof rawDetail === 'string' && rawDetail.trim() ? rawDetail : detailForStatus(status);

  const problem: ApiProblem = {
    status: typeof record['status'] === 'number' ? record['status'] : status,
    code,
    detail,
    errors: normalizeErrors(record['errors']),
    network: false,
  };

  if (typeof record['title'] === 'string') {
    problem.title = record['title'];
  }
  if (typeof record['type'] === 'string') {
    problem.type = record['type'];
  }
  if (typeof record['instance'] === 'string') {
    problem.instance = record['instance'];
  }

  return problem;
}

/**
 * Converts any `HttpErrorResponse` (including Blob bodies for export requests)
 * into an `ApiProblem` observable.
 */
export function toApiProblem(error: HttpErrorResponse): Observable<ApiProblem> {
  if (error.status === 0) {
    return of(parseProblemBody(null, 0));
  }

  const raw: unknown = error.error;
  if (isBlobLike(raw)) {
    return new Observable<ApiProblem>((subscriber) => {
      blobToText(raw)
        .then((text) => {
          subscriber.next(parseProblemBody(text, error.status));
          subscriber.complete();
        })
        .catch(() => {
          subscriber.next(parseProblemBody(null, error.status));
          subscriber.complete();
        });
    }).pipe(catchError(() => of(parseProblemBody(null, error.status))));
  }

  return of(parseProblemBody(raw, error.status)).pipe(
    map((problem) => problem),
    catchError(() => of(parseProblemBody(null, error.status))),
  );
}
