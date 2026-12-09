import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '@core/auth/session.service';
import { StaffRentsPage } from './staff-rents-page';
import {
  AHEAD_API,
  AheadDummyPage,
  byControl,
  createPage,
  provideAheadProviders,
  rootText,
} from '../../../../_shared4/ahead45-harness';
import {
  employeeTokenFixture,
  managerTokenFixture,
  pageFixture,
  problem403Fixture,
  rentFixture,
  spotFixture,
} from '../../../../_shared4/ahead45-fixtures';

const routes = [
  { path: 'app/rents', component: AheadDummyPage },
  { path: 'app/rents/:id', component: AheadDummyPage },
  { path: 'forbidden', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];

const routeStub = {
  snapshot: { queryParamMap: convertToParamMap({}) },
  queryParamMap: of(convertToParamMap({})),
};

// Covers FR-UI-ERNT-01, PLAYBOOK §8 M5, Module M5.
describe('StaffRentsPage', () => {
  let fixture: ComponentFixture<StaffRentsPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;

  function create(manager: boolean, query: Record<string, string> = {}): void {
    routeStub.snapshot.queryParamMap = convertToParamMap(query);
    routeStub.queryParamMap = of(convertToParamMap(query));
    TestBed.configureTestingModule({
      imports: [StaffRentsPage],
      providers: provideAheadProviders([
        provideRouter(routes),
        { provide: ActivatedRoute, useValue: routeStub },
      ]),
    });
    TestBed.inject(SessionService).applyTokenResponse(
      manager ? managerTokenFixture() : employeeTokenFixture(),
    );
    fixture = TestBed.createComponent(StaffRentsPage);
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
    return http.expectOne((req) => req.url === `${AHEAD_API}/rents`);
  }

  function flushSpotsIfRequested(): void {
    http
      .match((req) => req.url === `${AHEAD_API}/spots`)
      .forEach((req) => req.flush([spotFixture()]));
  }

  afterEach(() => {
    http.verify();
  });

  it('does not send spotId for an EMPLOYEE and renders duration/dates', async () => {
    create(false, { spotId: '1', state: 'OVERDUE' });

    const req = listRequest();
    expect(req.request.params.has('spotId')).toBe(false);
    expect(req.request.params.get('state')).toBe('OVERDUE');
    expect(req.request.params.has('sort')).toBe(false);
    req.flush(
      pageFixture([
        rentFixture({
          state: 'OVERDUE',
          durationHours: 4,
          startAt: '2026-12-10T10:00:00',
          dueAt: '2026-12-10T14:00:00',
        }),
      ]),
    );

    await fixture.whenStable();
    fixture.detectChanges();
    const text = rootText(fixture);
    expect(text).toContain('4 ч');
    expect(text).toContain('Просрочена');
    expect(text).toContain('10.12.2026');
  });

  it('sends spotId for a MANAGER and shows the spot filter', async () => {
    create(true, { spotId: '1' });
    flushSpotsIfRequested();

    const req = listRequest();
    expect(req.request.params.get('spotId')).toBe('1');
    req.flush(pageFixture([rentFixture()]));

    await fixture.whenStable();
    fixture.detectChanges();
    expect(byControl(fixture.nativeElement as HTMLElement, 'spotId')).not.toBeNull();
  });

  it('paginates with page=1', async () => {
    create(false);
    listRequest().flush(pageFixture([rentFixture()], { totalElements: 57, totalPages: 3 }));
    await fixture.whenStable();
    fixture.detectChanges();

    const next = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>(
      '.p-paginator-next',
    );
    next?.click();
    fixture.detectChanges();

    const req = listRequest();
    expect(req.request.params.get('page')).toBe('1');
    req.flush(pageFixture([rentFixture({ id: 52 })], { page: 1, totalElements: 57 }));
  });

  it('shows "Аренд нет" when the list is empty', async () => {
    create(false);
    listRequest().flush(pageFixture([], { totalElements: 0, totalPages: 0 }));
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('Аренд нет');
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
