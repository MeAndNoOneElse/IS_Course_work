import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { catchError, firstValueFrom, of, Observable } from 'rxjs';

import type { ApiProblem } from '@models/api.model';
import { errorInterceptor } from './error.interceptor';
import { problemBody } from '../../../testing/http-testing';

async function asProblem(request: Observable<unknown>): Promise<ApiProblem> {
  const value = await firstValueFrom(
    request.pipe(catchError((error: unknown) => of(error as ApiProblem))),
  );
  return value as ApiProblem;
}

// Covers NFR-UI-10, PLAYBOOK §4.5.2, Module M1.
describe('errorInterceptor', () => {
  let http: HttpClient;
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    controller.verify();
  });

  it('normalizes application/problem+json into ApiProblem including errors[]', async () => {
    const promise = asProblem(http.get('/api/bookings'));
    const req = controller.expectOne('/api/bookings');

    req.flush(
      problemBody({
        status: 409,
        code: 'BOOKING_CONFLICT',
        detail: 'Интервал занят',
        errors: [{ field: 'start', message: 'Пересечение' }],
      }),
      {
        status: 409,
        statusText: 'Conflict',
        headers: { 'Content-Type': 'application/problem+json' },
      },
    );

    const problem = await promise;
    expect(problem.status).toBe(409);
    expect(problem.code).toBe('BOOKING_CONFLICT');
    expect(problem.detail).toBe('Интервал занят');
    expect(problem.errors).toEqual([{ field: 'start', message: 'Пересечение' }]);
    expect(problem.network).toBe(false);
  });

  it('reads a Blob error body and produces ApiProblem', async () => {
    const promise = asProblem(http.get('/api/analytics/reports/export', { responseType: 'blob' }));
    const req = controller.expectOne('/api/analytics/reports/export');

    req.flush(
      new Blob(
        [JSON.stringify({ status: 409, code: 'TRANSFER_INVALID_STATE', detail: 'Нельзя', errors: [] })],
        { type: 'application/problem+json' },
      ),
      {
        status: 409,
        statusText: 'Conflict',
        headers: { 'Content-Type': 'application/problem+json' },
      },
    );

    const problem = await promise;
    expect(problem.code).toBe('TRANSFER_INVALID_STATE');
    expect(problem.detail).toBe('Нельзя');
  });

  it('maps non-JSON/HTML responses to UNKNOWN without crashing the UI', async () => {
    const promise = asProblem(http.get('/api/inventory'));
    const req = controller.expectOne('/api/inventory');

    req.flush('<html>Bad gateway</html>', {
      status: 500,
      statusText: 'Server Error',
      headers: { 'Content-Type': 'text/html' },
    });

    const problem = await promise;
    expect(problem.code).toBe('UNKNOWN');
    expect(problem.status).toBe(500);
    expect(Array.isArray(problem.errors)).toBe(true);
  });

  it('maps status 0 to NETWORK', async () => {
    const promise = asProblem(http.get('/api/inventory'));
    const req = controller.expectOne('/api/inventory');

    req.error(new ProgressEvent('error'));

    const problem = await promise;
    expect(problem.code).toBe('NETWORK');
    expect(problem.network).toBe(true);
    expect(problem.detail).toBe('Нет связи с сервером');
  });
});
