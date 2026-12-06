import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '@core/auth/session.service';
import { StaffBookingsPage } from './staff-bookings-page';
import {
  AHEAD_API,
  AheadDummyPage,
  byControl,
  createPage,
  provideAheadProviders,
  rootText,
} from '../../../../_shared4/ahead45-harness';
import {
  bookingFixture,
  employeeTokenFixture,
  managerTokenFixture,
  pageFixture,
  problem403Fixture,
  spotFixture,
} from '../../../../_shared4/ahead45-fixtures';

const routes = [
  { path: 'app/bookings', component: AheadDummyPage },
  { path: 'app/bookings/:id', component: AheadDummyPage },
  { path: 'forbidden', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];

const routeStub = {
  snapshot: { queryParamMap: convertToParamMap({}) },
  queryParamMap: of(convertToParamMap({})),
};

// Covers FR-UI-EBKG-01, PLAYBOOK §8 M5, Module M5.
describe('StaffBookingsPage', () => {
  let fixture: ComponentFixture<StaffBookingsPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;

  function create(manager: boolean, query: Record<string, string> = {}): void {
    routeStub.snapshot.queryParamMap = convertToParamMap(query);
    routeStub.queryParamMap = of(convertToParamMap(query));
    TestBed.configureTestingModule({
      imports: [StaffBookingsPage],
      providers: provideAheadProviders([
        provideRouter(routes),
        { provide: ActivatedRoute, useValue: routeStub },
      ]),
    });
    TestBed.inject(SessionService).applyTokenResponse(
      manager ? managerTokenFixture() : employeeTokenFixture(),
    );
    fixture = TestBed.createComponent(StaffBookingsPage);
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
    http
      .match((req) => req.url === `${AHEAD_API}/spots`)
      .forEach((req) => req.flush([spotFixture()]));
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  }

  function listRequest() {
    return http.expectOne((req) => req.url === `${AHEAD_API}/bookings`);
  }

  function flushSpotsIfRequested(): void {
    http
      .match((req) => req.url === `${AHEAD_API}/spots`)
      .forEach((req) => req.flush([spotFixture()]));
  }

  afterEach(() => {
    http.verify();
  });

  it('does not send spotId for an EMPLOYEE', async () => {
    create(false, {
      spotId: '1',
      dateFrom: '2026-12-10',
      dateTo: '2026-12-17',
      status: 'UPCOMING',
    });

    const req = listRequest();
    expect(req.request.params.has('spotId')).toBe(false);
    expect(req.request.params.get('dateFrom')).toBe('2026-12-10');
    expect(req.request.params.get('dateTo')).toBe('2026-12-17');
    expect(req.request.params.get('status')).toBe('UPCOMING');
    expect(req.request.params.has('sort')).toBe(false);
    req.flush(pageFixture([bookingFixture()], { totalElements: 1 }));

    await fixture.whenStable();
    fixture.detectChanges();
    expect(rootText(fixture)).toContain('Горные лыжи');
  });

  it('sends spotId for a MANAGER and shows the spot filter', async () => {
    create(true, { spotId: '1' });
    flushSpotsIfRequested();

    const req = listRequest();
    expect(req.request.params.get('spotId')).toBe('1');
    req.flush(pageFixture([bookingFixture()], { totalElements: 1 }));

    await fixture.whenStable();
    fixture.detectChanges();
    expect(byControl(fixture.nativeElement as HTMLElement, 'spotId')).not.toBeNull();
  });

  it('paginates with page=1', async () => {
    create(false);
    listRequest().flush(pageFixture([bookingFixture()], { totalElements: 57, totalPages: 3 }));
    await fixture.whenStable();
    fixture.detectChanges();

    const next = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>(
      '.p-paginator-next',
    );
    next?.click();
    fixture.detectChanges();

    const req = listRequest();
    expect(req.request.params.get('page')).toBe('1');
    req.flush(pageFixture([bookingFixture({ id: 43 })], { page: 1, totalElements: 57 }));
  });

  it('shows the period empty state', async () => {
    create(false);
    listRequest().flush(pageFixture([], { totalElements: 0, totalPages: 0 }));
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('На выбранный период броней нет');
  });

  it('redirects to /forbidden on 403', async () => {
    create(false);
    listRequest().flush(problem403Fixture(), {
      status: 403,
      statusText: 'Forbidden',
      headers: { 'Content-Type': 'application/problem+json' },
    });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(
      JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]),
    ).toContain('/forbidden');
  });
});
