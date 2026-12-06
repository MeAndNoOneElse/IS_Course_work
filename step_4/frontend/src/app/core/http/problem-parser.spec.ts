import { HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

import type { ApiProblem } from '@models/api.model';
import { parseProblemBody, toApiProblem } from './problem-parser';

// Covers NFR-UI-10, PLAYBOOK §4.5.3, Module M1.
describe('problem-parser', () => {
  describe('parseProblemBody', () => {
    it('parses a complete RFC7807 body', () => {
      const problem = parseProblemBody(
        {
          type: 'about:blank',
          title: 'Conflict',
          status: 409,
          code: 'BOOKING_CONFLICT',
          detail: 'Интервал занят',
          instance: '/bookings',
          errors: [{ field: 'start', message: 'Пересечение' }],
        },
        409,
      );

      expect(problem).toEqual({
        type: 'about:blank',
        title: 'Conflict',
        status: 409,
        code: 'BOOKING_CONFLICT',
        detail: 'Интервал занят',
        instance: '/bookings',
        errors: [{ field: 'start', message: 'Пересечение' }],
        network: false,
      });
    });

    it('normalizes a missing errors array to an empty array', () => {
      const problem = parseProblemBody({ status: 400, code: 'VALIDATION_ERROR' }, 400);

      expect(problem.errors).toEqual([]);
      expect(problem.code).toBe('VALIDATION_ERROR');
      expect(problem.network).toBe(false);
    });

    it('parses a JSON string body', () => {
      const problem = parseProblemBody(
        JSON.stringify({ status: 404, code: 'NOT_FOUND', detail: 'Нет объекта' }),
        404,
      );

      expect(problem.code).toBe('NOT_FOUND');
      expect(problem.detail).toBe('Нет объекта');
    });

    it('maps non-JSON/HTML bodies to UNKNOWN without throwing', () => {
      const problem = parseProblemBody('<html><body>Oops</body></html>', 500);

      expect(problem.code).toBe('UNKNOWN');
      expect(problem.status).toBe(500);
      expect(problem.detail.length).toBeGreaterThan(0);
      expect(problem.errors).toEqual([]);
    });

    it('maps null bodies to UNKNOWN', () => {
      const problem = parseProblemBody(null, 500);

      expect(problem.code).toBe('UNKNOWN');
      expect(problem.status).toBe(500);
    });

    it('maps status 0 to NETWORK', () => {
      const problem = parseProblemBody(null, 0);

      expect(problem.code).toBe('NETWORK');
      expect(problem.network).toBe(true);
      expect(problem.detail).toBe('Нет связи с сервером');
    });
  });

  describe('toApiProblem', () => {
    it('converts a JSON HttpErrorResponse into ApiProblem', async () => {
      const error = new HttpErrorResponse({
        status: 409,
        statusText: 'Conflict',
        error: {
          status: 409,
          code: 'INVENTORY_NOT_AVAILABLE',
          detail: 'Предмет недоступен',
          errors: [],
        },
        headers: new HttpHeaders({ 'Content-Type': 'application/problem+json' }),
      });

      const problem = (await firstValueFrom(toApiProblem(error))) as ApiProblem;

      expect(problem.status).toBe(409);
      expect(problem.code).toBe('INVENTORY_NOT_AVAILABLE');
      expect(problem.detail).toBe('Предмет недоступен');
      expect(problem.network).toBe(false);
    });

    it('reads a Blob error body as text and parses it', async () => {
      const blob = new Blob(
        [JSON.stringify({ status: 409, code: 'BOOKING_CONFLICT', detail: 'Занято', errors: [] })],
        { type: 'application/problem+json' },
      );
      const error = new HttpErrorResponse({
        status: 409,
        error: blob,
        headers: new HttpHeaders({ 'Content-Type': 'application/problem+json' }),
      });

      const problem = (await firstValueFrom(toApiProblem(error))) as ApiProblem;

      expect(problem.code).toBe('BOOKING_CONFLICT');
      expect(problem.detail).toBe('Занято');
    });

    it('maps status 0 to a NETWORK problem', async () => {
      const error = new HttpErrorResponse({
        status: 0,
        statusText: 'Unknown Error',
        error: new ProgressEvent('error'),
      });

      const problem = (await firstValueFrom(toApiProblem(error))) as ApiProblem;

      expect(problem.code).toBe('NETWORK');
      expect(problem.network).toBe(true);
      expect(problem.detail).toBe('Нет связи с сервером');
    });

    it('maps a non-JSON string body to UNKNOWN', async () => {
      const error = new HttpErrorResponse({
        status: 500,
        statusText: 'Server Error',
        error: '<html>fail</html>',
        headers: new HttpHeaders({ 'Content-Type': 'text/html' }),
      });

      const problem = (await firstValueFrom(toApiProblem(error))) as ApiProblem;

      expect(problem.code).toBe('UNKNOWN');
      expect(problem.status).toBe(500);
      expect(problem.errors).toEqual([]);
    });
  });
});
