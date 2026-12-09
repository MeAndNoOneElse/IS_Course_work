import { HttpResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';

import { API_BASE_URL } from '@core/config/api-base-url.token';
import { AnalyticsApi } from './analytics.api';

const API = 'http://api.test/api';

// Covers all 8 AnalyticsApi methods, Module M1.
describe('AnalyticsApi', () => {
  let api: AnalyticsApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        AnalyticsApi,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: API },
      ],
    });
    api = TestBed.inject(AnalyticsApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('dashboard GETs /analytics/dashboard', () => {
    api.dashboard({ from: '2026-12-01', to: '2026-12-10', spotId: 1 }).subscribe();
    const req = http.expectOne((r) => r.url === `${API}/analytics/dashboard`);
    expect(req.request.params.get('from')).toBe('2026-12-01');
    expect(req.request.params.get('spotId')).toBe('1');
    req.flush({});
  });

  it('financial GETs /analytics/financial', () => {
    api.financial({ from: '2026-12-01', to: '2026-12-10' }).subscribe();
    http.expectOne((r) => r.url === `${API}/analytics/financial`).flush({});
  });

  it('inventory GETs /analytics/inventory with typeId', () => {
    api.inventory({ from: '2026-12-01', to: '2026-12-10', typeId: 1 }).subscribe();
    const req = http.expectOne((r) => r.url === `${API}/analytics/inventory`);
    expect(req.request.params.get('typeId')).toBe('1');
    req.flush({});
  });

  it('reports GETs /analytics/reports with type', () => {
    api
      .reports({ type: 'FINANCIAL', from: '2026-12-01', to: '2026-12-10', typeId: 1 })
      .subscribe();
    const req = http.expectOne((r) => r.url === `${API}/analytics/reports`);
    expect(req.request.params.get('type')).toBe('FINANCIAL');
    expect(req.request.params.get('typeId')).toBe('1');
    req.flush({});
  });

  it('exportReport GETs a blob response', async () => {
    const blob = new Blob(['a,b'], { type: 'text/csv' });
    const promise = firstValueFrom(
      api.exportReport({
        type: 'FINANCIAL',
        format: 'CSV',
        from: '2026-12-01',
        to: '2026-12-10',
      }),
    );

    const req = http.expectOne((r) => r.url === `${API}/analytics/reports/export`);
    expect(req.request.method).toBe('GET');
    expect(req.request.responseType).toBe('blob');
    expect(req.request.params.get('format')).toBe('CSV');
    req.flush(blob, {
      status: 200,
      statusText: 'OK',
      headers: { 'Content-Disposition': "attachment; filename*=UTF-8''report.csv" },
    });

    const response = (await promise) as HttpResponse<Blob>;
    expect(response.body).toBe(blob);
    expect(response.headers.get('Content-Disposition')).toContain('report.csv');
  });

  it('forecast GETs /analytics/forecast', () => {
    api.forecast({ from: '2026-12-01', to: '2026-12-10' }).subscribe();
    http.expectOne((r) => r.url === `${API}/analytics/forecast`).flush([]);
  });

  it('refreshForecast POSTs /analytics/forecast/refresh', () => {
    api.refreshForecast().subscribe();
    const req = http.expectOne(`${API}/analytics/forecast/refresh`);
    expect(req.request.method).toBe('POST');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('transferAdvice GETs /analytics/transfer-advice with horizonDays', () => {
    api.transferAdvice(7).subscribe();
    const req = http.expectOne((r) => r.url === `${API}/analytics/transfer-advice`);
    expect(req.request.params.get('horizonDays')).toBe('7');
    req.flush([]);
  });
});
