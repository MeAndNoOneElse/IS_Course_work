import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '@core/config/api-base-url.token';
import { RepairApi } from './repair.api';

const API = 'http://api.test/api';

// Covers all 4 RepairApi methods, Module M1.
describe('RepairApi', () => {
  let api: RepairApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        RepairApi,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: API },
      ],
    });
    api = TestBed.inject(RepairApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('list GETs /repair-requests with filters', () => {
    api.list({ page: 0, size: 20, status: 'PENDING', spotId: 1 }).subscribe();
    const req = http.expectOne((r) => r.url === `${API}/repair-requests`);
    expect(req.request.params.get('status')).toBe('PENDING');
    expect(req.request.params.get('spotId')).toBe('1');
    req.flush({});
  });

  it('get GETs /repair-requests/{id}', () => {
    api.get(61).subscribe();
    http.expectOne(`${API}/repair-requests/61`).flush({});
  });

  it('update PATCHes /repair-requests/{id}', () => {
    api.update(61, { status: 'IN_PROGRESS' }).subscribe();
    const req = http.expectOne(`${API}/repair-requests/61`);
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ status: 'IN_PROGRESS' });
    req.flush({});
  });

  it('complete POSTs /repair-requests/{id}/complete', () => {
    api.complete(61).subscribe();
    const req = http.expectOne(`${API}/repair-requests/61/complete`);
    expect(req.request.method).toBe('POST');
    req.flush({});
  });
});
