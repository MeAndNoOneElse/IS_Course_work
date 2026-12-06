import { HttpErrorResponse } from '@angular/common/http';

import { parseProblemBody } from '@core/http/problem-parser';
import type { ApiProblem } from '@models/api.model';

function isApiProblem(value: unknown): value is ApiProblem {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  const candidate = value as Partial<ApiProblem>;
  return (
    typeof candidate.status === 'number' &&
    typeof candidate.code === 'string' &&
    Array.isArray(candidate.errors)
  );
}

/**
 * Normalizes an HTTP/unknown error into `ApiProblem` for public feature stores.
 *
 * Production requests pass through `errorInterceptor`, but public feature
 * specs (and defensive code paths) may receive `HttpErrorResponse` directly.
 */
export function toApiProblem(error: unknown): ApiProblem {
  if (isApiProblem(error)) {
    return error;
  }
  if (error instanceof HttpErrorResponse) {
    return parseProblemBody(error.error, error.status);
  }
  return {
    status: 0,
    code: 'UNKNOWN',
    detail: 'Не удалось выполнить операцию. Попробуйте позже.',
    errors: [],
    network: false,
  };
}
