import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '@core/auth/session.service';
import { AnalyticsDashboardPage } from './analytics-dashboard-page';
import { AHEAD_API, AheadDummyPage, createPage, rootText } from '../../../../_shared10/ahead1011-harness';
import {
  dashboardFixture,
  financialReportFixture,
  inventoryReportFixture,
  managerTokenFixture,
  problem400Fixture,
} from '../../../../_shared10/ahead1011-fixtures';

const routes = [{ path: 'app/analytics', component: AheadDummyPage }];
const routeStub = {
  snapshot: { queryParamMap: convertToParamMap({}) },
  queryParamMap: of(convertToParamMap({})),
};

describe('AnalyticsDashboardPage', () => {
  let fixture: ComponentFixture<AnalyticsDashboardPage>;
  let http: HttpTestingController;

  function create(query: Record<string, string> = {}): void {
    routeStub.snapshot.queryParamMap = convertToParamMap(query);
    routeStub.queryParamMap = of(convertToParamMap(query));
    fixture = createPage(AnalyticsDashboardPage, [
      provideRouter(routes),
      { provide: ActivatedRoute, useValue: routeStub },
    ]);
    TestBed.inject(SessionService).applyTokenResponse(managerTokenFixture());
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
  }

  afterEach(() => http.verify());

  it('renders KPI cards and charts/tables', async () => {
    create();
    http.match((req) => req.url === `${AHEAD_API}/analytics/dashboard`).forEach((req) => req.flush(dashboardFixture()));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('600');
  });

  it('does not request for from > to', () => {
    create({ from: '2026-12-10', to: '2026-12-01' });
    expect(http.match((req) => req.url.includes('/analytics/dashboard'))).toHaveLength(0);
  });

  it('shows 400 error', async () => {
    create();
    http.match((req) => req.url === `${AHEAD_API}/analytics/dashboard`).forEach((req) =>
      req.flush(problem400Fixture([{ field: 'from', message: 'Некорректная дата' }]), {
        status: 400,
        statusText: 'Bad Request',
        headers: { 'Content-Type': 'application/problem+json' },
      }),
    );
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Некорректная дата');
  });
});
