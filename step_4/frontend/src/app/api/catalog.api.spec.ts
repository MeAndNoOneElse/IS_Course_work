import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_BASE_URL } from '@core/config/api-base-url.token';
import { CatalogApi } from './catalog.api';

const API = 'http://api.test/api';

// Covers all 16 CatalogApi methods, Module M1.
describe('CatalogApi', () => {
  let api: CatalogApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        CatalogApi,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: API },
      ],
    });
    api = TestBed.inject(CatalogApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('listSpots GETs /spots', () => {
    api.listSpots().subscribe();
    http.expectOne(`${API}/spots`).flush([]);
  });

  it('getSpot GETs /spots/{id}', () => {
    api.getSpot(1).subscribe();
    http.expectOne(`${API}/spots/1`).flush({});
  });

  it('createSpot POSTs /spots', () => {
    api.createSpot({ address: 'A' }).subscribe();
    const req = http.expectOne(`${API}/spots`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ address: 'A' });
    req.flush({});
  });

  it('updateSpot PATCHes /spots/{id}', () => {
    api.updateSpot(1, { address: 'B' }).subscribe();
    const req = http.expectOne(`${API}/spots/1`);
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ address: 'B' });
    req.flush({});
  });

  it('deleteSpot DELETEs /spots/{id}', () => {
    api.deleteSpot(1).subscribe();
    const req = http.expectOne(`${API}/spots/1`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('listInventoryTypes GETs /inventory-types', () => {
    api.listInventoryTypes().subscribe();
    http.expectOne(`${API}/inventory-types`).flush([]);
  });

  it('createInventoryType POSTs /inventory-types', () => {
    api.createInventoryType({ name: 'Лыжи' }).subscribe();
    const req = http.expectOne(`${API}/inventory-types`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ name: 'Лыжи' });
    req.flush({});
  });

  it('updateInventoryType PATCHes /inventory-types/{id}', () => {
    api.updateInventoryType(1, { name: 'Сноуборд' }).subscribe();
    const req = http.expectOne(`${API}/inventory-types/1`);
    expect(req.request.method).toBe('PATCH');
    req.flush({});
  });

  it('deleteInventoryType DELETEs /inventory-types/{id}', () => {
    api.deleteInventoryType(1).subscribe();
    const req = http.expectOne(`${API}/inventory-types/1`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('listRepairCenters GETs /repair-centers', () => {
    api.listRepairCenters().subscribe();
    http.expectOne(`${API}/repair-centers`).flush([]);
  });

  it('createRepairCenter POSTs /repair-centers', () => {
    api.createRepairCenter({ address: 'R' }).subscribe();
    const req = http.expectOne(`${API}/repair-centers`);
    expect(req.request.method).toBe('POST');
    req.flush({});
  });

  it('updateRepairCenter PATCHes /repair-centers/{id}', () => {
    api.updateRepairCenter(1, { address: 'R2' }).subscribe();
    const req = http.expectOne(`${API}/repair-centers/1`);
    expect(req.request.method).toBe('PATCH');
    req.flush({});
  });

  it('deleteRepairCenter DELETEs /repair-centers/{id}', () => {
    api.deleteRepairCenter(1).subscribe();
    const req = http.expectOne(`${API}/repair-centers/1`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('getStockSummary GETs /stock-summary with spotId', () => {
    api.getStockSummary(1).subscribe();
    const req = http.expectOne((r) => r.url === `${API}/stock-summary`);
    expect(req.request.params.get('spotId')).toBe('1');
    req.flush([]);
  });

  it('getAvailability GETs /spots/{spotId}/availability with query', () => {
    api
      .getAvailability(1, {
        typeId: 1,
        size: 160,
        start: '2026-12-12T10:00:00',
        end: '2026-12-12T14:00:00',
      })
      .subscribe();
    const req = http.expectOne((r) => r.url === `${API}/spots/1/availability`);
    expect(req.request.params.get('typeId')).toBe('1');
    expect(req.request.params.get('size')).toBe('160');
    req.flush([]);
  });

  it('getSizes GETs /spots/{spotId}/sizes with typeId', () => {
    api.getSizes(1, 1).subscribe();
    const req = http.expectOne((r) => r.url === `${API}/spots/1/sizes`);
    expect(req.request.params.get('typeId')).toBe('1');
    req.flush([160]);
  });
});
