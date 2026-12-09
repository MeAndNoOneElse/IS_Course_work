import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '@core/config/api-base-url.token';
import { InventoryApi } from './inventory.api';

const API = 'http://api.test/api';

// Covers all 9 InventoryApi methods, Module M1.
describe('InventoryApi', () => {
  let api: InventoryApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        InventoryApi,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: API },
      ],
    });
    api = TestBed.inject(InventoryApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('list GETs /inventory with all filters', () => {
    api
      .list({
        page: 0,
        size: 20,
        sort: 'wearPercent,desc',
        spotId: 1,
        typeId: 2,
        itemSize: 160,
        state: 'NEEDS_REPAIR',
        condition: 'WORN',
        search: 'лыжи',
      })
      .subscribe();
    const req = http.expectOne((r) => r.url === `${API}/inventory`);
    expect(req.request.params.get('sort')).toBe('wearPercent,desc');
    expect(req.request.params.get('itemSize')).toBe('160');
    expect(req.request.params.get('state')).toBe('NEEDS_REPAIR');
    expect(req.request.params.get('condition')).toBe('WORN');
    expect(req.request.params.get('search')).toBe('лыжи');
    req.flush({});
  });

  it('get GETs /inventory/{id}', () => {
    api.get(10).subscribe();
    http.expectOne(`${API}/inventory/10`).flush({});
  });

  it('history GETs /inventory/{id}/history', () => {
    api.history(10).subscribe();
    http.expectOne(`${API}/inventory/10/history`).flush([]);
  });

  it('purchase POSTs /inventory/purchases', () => {
    api.purchase({ items: [] }).subscribe();
    const req = http.expectOne(`${API}/inventory/purchases`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ items: [] });
    req.flush({});
  });

  it('writeOff POSTs /inventory/{id}/write-off', () => {
    api.writeOff(10, { reason: 'LOST' }).subscribe();
    const req = http.expectOne(`${API}/inventory/10/write-off`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ reason: 'LOST' });
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('setPricing PUTs /inventory/{id}/pricing', () => {
    api.setPricing(10, { spotId: 1, price: 1500 }).subscribe();
    const req = http.expectOne(`${API}/inventory/10/pricing`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ spotId: 1, price: 1500 });
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('reportDamage POSTs /inventory/{id}/damage', () => {
    api.reportDamage(10, { description: 'Скол' }).subscribe();
    const req = http.expectOne(`${API}/inventory/10/damage`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ description: 'Скол' });
    req.flush({});
  });

  it('repairRecommendation GETs /inventory/{id}/repair-recommendation', () => {
    api.repairRecommendation(10).subscribe();
    http.expectOne(`${API}/inventory/10/repair-recommendation`).flush({});
  });

  it('attention GETs /inventory/attention with optional spotId', () => {
    api.attention(1).subscribe();
    const req = http.expectOne((r) => r.url === `${API}/inventory/attention`);
    expect(req.request.params.get('spotId')).toBe('1');
    req.flush([]);
  });
});
