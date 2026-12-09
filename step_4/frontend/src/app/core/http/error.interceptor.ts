import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { catchError, switchMap, throwError } from 'rxjs';

import { toApiProblem } from './problem-parser';

export const errorInterceptor: HttpInterceptorFn = (request, next) =>
  next(request).pipe(
    catchError((error: unknown) => {
      const response =
        error instanceof HttpErrorResponse
          ? error
          : new HttpErrorResponse({ status: 0, error, url: request.url });
      return toApiProblem(response).pipe(switchMap((problem) => throwError(() => problem)));
    }),
  );
