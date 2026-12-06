import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';

import { SessionService } from '@core/auth/session.service';
import { ForecastPage } from './forecast-page';
import { AHEAD_API, AheadDummyPage, createPage, findButtonByText, rootText } from '../../../../_shared10/ahead1011-harness';
import { forecastItemFixture, managerTokenFixture } from '../../../../_shared10/ahead1011-fixtures';

describe('ForecastPage', () => {
  let fixture: ComponentFixture<ForecastPage>;
  let http: HttpTestingController;

  function create(): void {
    fixture = createPage(ForecastPage, [provideRouter([{ path: '**', component: AheadDummyPage }])]);
    TestBed.inject(SessionService).applyTokenResponse(managerTokenFixture());
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
  }

  afterEach(() => http.verify());

  it('renders demand badge and source note', async () => {
    create();
    http.match((req) => req.url === `${AHEAD_API}/analytics/forecast`).forEach((req) =>
      req.flush([forecastItemFixture({ demandLevel: 'HIGH' })]),
    );
    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Высокий');
    expect(rootText(fixture)).toContain('истории аренд');
  });

  it('refreshes then reloads', async () => {
    create();
    http.match((req) => req.url === `${AHEAD_API}/analytics/forecast`).forEach((req) => req.flush([]));
    await fixture.whenStable();
    fixture.detectChanges();
    findButtonByText(fixture.nativeElement as HTMLElement, 'Пересчитать прогноз')?.click();
    fixture.detectChanges();
    http.expectOne(`${AHEAD_API}/analytics/forecast/refresh`).flush(null, {
      status: 204,
      statusText: 'No Content',
    });
    http.match((req) => req.url === `${AHEAD_API}/analytics/forecast`).forEach((req) => req.flush([]));
  });
});
