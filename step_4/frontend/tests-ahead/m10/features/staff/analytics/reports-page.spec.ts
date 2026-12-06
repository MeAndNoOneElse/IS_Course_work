import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';

import { SessionService } from '@core/auth/session.service';
import { ReportsPage } from './reports-page';
import { AHEAD_API, AheadDummyPage, createPage, findButtonByText, rootText } from '../../../../_shared10/ahead1011-harness';
import { managerTokenFixture, reportResponseFixture } from '../../../../_shared10/ahead1011-fixtures';

const routes = [{ path: 'app/analytics/reports', component: AheadDummyPage }];

describe('ReportsPage', () => {
  let fixture: ComponentFixture<ReportsPage>;
  let http: HttpTestingController;

  function create(): void {
    fixture = createPage(ReportsPage, [provideRouter(routes)]);
    TestBed.inject(SessionService).applyTokenResponse(managerTokenFixture());
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
  }

  afterEach(() => http.verify());

  it('renders dynamic columns/totals and generatedAt', async () => {
    create();
    http.match((req) => req.url === `${AHEAD_API}/analytics/reports`).forEach((req) =>
      req.flush(reportResponseFixture()),
    );
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('category');
    expect(rootText(fixture)).toContain('Сформирован');
    expect(rootText(fixture)).toContain('150 000');
  });

  it('exports CSV without typeId and has no PDF button', async () => {
    create();
    http.match((req) => req.url === `${AHEAD_API}/analytics/reports`).forEach((req) =>
      req.flush(reportResponseFixture()),
    );
    await fixture.whenStable();
    fixture.detectChanges();
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'PDF')).toBeNull();
    findButtonByText(fixture.nativeElement as HTMLElement, 'CSV')?.click();
    fixture.detectChanges();

    const req = http.expectOne((request) => request.url === `${AHEAD_API}/analytics/reports/export`);
    expect(req.request.params.get('format')).toBe('CSV');
    expect(req.request.params.has('typeId')).toBe(false);
    req.flush(new Blob(['a,b'], { type: 'text/csv' }), {
      status: 200,
      statusText: 'OK',
      headers: { 'Content-Disposition': "attachment; filename*=UTF-8''report.csv" },
    });
  });

  it('still renders table when chart columns are missing', async () => {
    create();
    http.match((req) => req.url === `${AHEAD_API}/analytics/reports`).forEach((req) =>
      req.flush(reportResponseFixture({ columns: ['x'], rows: [{ x: 'v' }], totals: {} })),
    );
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('v');
  });
});
