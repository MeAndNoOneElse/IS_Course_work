import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '@core/config/api-base-url.token';
import { RentApi } from './rent.api';

const API = 'http://api.test/api';

// Covers all 5 RentApi methods, Module M1.
describe('RentApi', () => {
  let api: RentApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        RentApi,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: API },
      ],
    });
    api = TestBed.inject(RentApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('issue POSTs /rents', () => {
    api.issue({ clientId: 1, inventoryId: 10, spotId: 1, durationHours: 4 }).subscribe();
    const req = http.expectOne(`${API}/rents`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      clientId: 1,
      inventoryId: 10,
      spotId: 1,
      durationHours: 4,
    });
    req.flush({});
  });

  it('list GETs /rents with page/size/spotId/state', () => {
    api.list({ page: 0, size: 20, spotId: 1, state: 'OVERDUE' }).subscribe();
    const req = http.expectOne((r) => r.url === `${API}/rents`);
    expect(req.request.params.get('spotId')).toBe('1');
    expect(req.request.params.get('state')).toBe('OVERDUE');
    req.flush({});
  });

  it('listMine GETs /rents/my with page/size/state', () => {
    api.listMine({ page: 1, size: 10, state: 'ACTIVE' }).subscribe();
    const req = http.expectOne((r) => r.url === `${API}/rents/my`);
    expect(req.request.params.get('page')).toBe('1');
    expect(req.request.params.get('state')).toBe('ACTIVE');
    req.flush({});
  });

  it('get GETs /rents/{id}', () => {
    api.get(51).subscribe();
    http.expectOne(`${API}/rents/51`).flush({});
  });

  it('returnRent POSTs /rents/{id}/return', () => {
    api.returnRent(51, { damaged: true, description: 'Скол' }).subscribe();
    const req = http.expectOne(`${API}/rents/51/return`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ damaged: true, description: 'Скол' });
    req.flush({});
  });
});
