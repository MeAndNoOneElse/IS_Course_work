import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '@core/config/api-base-url.token';
import { BookingApi } from './booking.api';

const API = 'http://api.test/api';

// Covers all 5 BookingApi methods, Module M1.
describe('BookingApi', () => {
  let api: BookingApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        BookingApi,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: API },
      ],
    });
    api = TestBed.inject(BookingApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('create POSTs /bookings', () => {
    api.create({ inventoryId: 1, start: 's', end: 'e' }).subscribe();
    const req = http.expectOne(`${API}/bookings`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ inventoryId: 1, start: 's', end: 'e' });
    req.flush({});
  });

  it('listMine GETs /bookings/my with page/size/status', () => {
    api.listMine({ page: 1, size: 20, status: 'FINISHED' }).subscribe();
    const req = http.expectOne((r) => r.url === `${API}/bookings/my`);
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('page')).toBe('1');
    expect(req.request.params.get('size')).toBe('20');
    expect(req.request.params.get('status')).toBe('FINISHED');
    req.flush({});
  });

  it('list GETs /bookings with all filters', () => {
    api
      .list({
        page: 0,
        size: 10,
        spotId: 1,
        dateFrom: '2026-12-10',
        dateTo: '2026-12-17',
        status: 'UPCOMING',
      })
      .subscribe();
    const req = http.expectOne((r) => r.url === `${API}/bookings`);
    expect(req.request.params.get('spotId')).toBe('1');
    expect(req.request.params.get('dateFrom')).toBe('2026-12-10');
    expect(req.request.params.get('dateTo')).toBe('2026-12-17');
    expect(req.request.params.get('status')).toBe('UPCOMING');
    req.flush({});
  });

  it('get GETs /bookings/{id}', () => {
    api.get(42).subscribe();
    const req = http.expectOne(`${API}/bookings/42`);
    expect(req.request.method).toBe('GET');
    req.flush({});
  });

  it('cancel POSTs /bookings/{id}/cancel', () => {
    api.cancel(42).subscribe();
    const req = http.expectOne(`${API}/bookings/42/cancel`);
    expect(req.request.method).toBe('POST');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });
});
