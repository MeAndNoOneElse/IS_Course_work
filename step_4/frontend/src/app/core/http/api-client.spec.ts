import { HttpResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '@core/config/api-base-url.token';
import { ApiClient } from './api-client';
import { bookingFixture, pageFixture } from '../../../testing/fixtures';

// Covers PLAYBOOK §4.3.1 (ApiClient), Module M1.
describe('ApiClient', () => {
  const baseUrl = 'http://api.test/api';
  let client: ApiClient;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        ApiClient,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: baseUrl },
      ],
    });
    client = TestBed.inject(ApiClient);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
  });

  it('get() prefixes the base URL and keeps meaningful query params only', () => {
    client
      .get('/inventory', {
        page: 0,
        size: 20,
        flag: true,
        off: false,
        skipNull: null,
        skipUndefined: undefined,
        skipEmpty: '',
        name: 'лыжи',
      })
      .subscribe();

    const req = http.expectOne((request) => request.url === `${baseUrl}/inventory`);
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('page')).toBe('0');
    expect(req.request.params.get('size')).toBe('20');
    expect(req.request.params.get('flag')).toBe('true');
    expect(req.request.params.get('off')).toBe('false');
    expect(req.request.params.get('name')).toBe('лыжи');
    expect(req.request.params.has('skipNull')).toBe(false);
    expect(req.request.params.has('skipUndefined')).toBe(false);
    expect(req.request.params.has('skipEmpty')).toBe(false);
    req.flush(pageFixture([]));
  });

  it('post() sends the body to the base URL + path', () => {
    const body = { inventoryId: 10, start: '2026-12-10T10:00:00', end: '2026-12-12T18:00:00' };
    client.post('/bookings', body).subscribe();

    const req = http.expectOne(`${baseUrl}/bookings`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(body);
    req.flush(bookingFixture());
  });

  it('put() sends the body to the base URL + path', () => {
    client.put('/inventory/10/pricing', { spotId: 1, price: 1500 }).subscribe();

    const req = http.expectOne(`${baseUrl}/inventory/10/pricing`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ spotId: 1, price: 1500 });
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('patch() sends the body to the base URL + path', () => {
    client.patch('/repair-requests/61', { status: 'IN_PROGRESS' }).subscribe();

    const req = http.expectOne(`${baseUrl}/repair-requests/61`);
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ status: 'IN_PROGRESS' });
    req.flush({});
  });

  it('delete() sends DELETE without a body', () => {
    client.delete('/bookings/42').subscribe();

    const req = http.expectOne(`${baseUrl}/bookings/42`);
    expect(req.request.method).toBe('DELETE');
    expect(req.request.body).toBeNull();
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('getBlob() uses observe: response and responseType: blob', () => {
    const blob = new Blob(['a,b\n1,2'], { type: 'text/csv' });
    let response: HttpResponse<Blob> | undefined;

    client.getBlob('/analytics/reports/export', { format: 'CSV' }).subscribe((value: HttpResponse<Blob>) => {
      response = value;
    });

    const req = http.expectOne(
      (request) => request.url === `${baseUrl}/analytics/reports/export`,
    );
    expect(req.request.method).toBe('GET');
    expect(req.request.responseType).toBe('blob');
    expect(req.request.params.get('format')).toBe('CSV');

    req.flush(blob, {
      status: 200,
      statusText: 'OK',
      headers: { 'Content-Disposition': "attachment; filename*=UTF-8''report.csv" },
    });

    expect(response?.body).toBe(blob);
    expect(response?.headers.get('Content-Disposition')).toContain('report.csv');
  });
});
