import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';

import { SessionService } from '@core/auth/session.service';
import { OverviewPage } from './overview-page';
import { OverviewStore } from './overview.store';
import {
  AHEAD_API,
  AheadDummyPage,
  byControl,
  createPage,
  provideAheadProviders,
  rootText,
  flushDictionaries,
} from '../../../../_shared4/ahead45-harness';
import {
  bookingFixture,
  employeeTokenFixture,
  managerTokenFixture,
  pageFixture,
  problemFixture,
  rentFixture,
  repairFixture,
  spotFixture,
} from '../../../../_shared4/ahead45-fixtures';

const routes = [{ path: 'app', component: AheadDummyPage }];

// Covers PLAYBOOK §8 M5 overview composition, Module M5.
describe('OverviewPage', () => {
  let fixture: ComponentFixture<OverviewPage>;
  let http: HttpTestingController;
  let store: OverviewStore;

  function create(manager = false): void {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-12-10T10:00:00'));
    TestBed.configureTestingModule({
      imports: [OverviewPage],
      providers: provideAheadProviders([provideRouter(routes)]),
    });
    TestBed.inject(SessionService).applyTokenResponse(
      manager ? managerTokenFixture() : employeeTokenFixture(),
    );
    store = TestBed.inject(OverviewStore);
    fixture = TestBed.createComponent(OverviewPage);
    fixture.detectChanges();
    vi.useRealTimers();
    http = TestBed.inject(HttpTestingController);
  }

  function flushOverview(): void {
    http.match((req) => req.url === `${AHEAD_API}/bookings`).forEach((req) => {
      expect(req.request.params.get('status')).toBe('UPCOMING');
      expect(req.request.params.get('dateFrom')).toBe('2026-12-10');
      expect(req.request.params.get('dateTo')).toBe('2026-12-17');
      req.flush(pageFixture([bookingFixture()], { totalElements: 1 }));
    });
    http.match((req) => req.url === `${AHEAD_API}/rents`).forEach((req) => {
      const state = req.request.params.get('state');
      req.flush(pageFixture([rentFixture({ state: state === 'OVERDUE' ? 'OVERDUE' : 'ACTIVE' })], { totalElements: 1 }));
    });
    http.match((req) => req.url === `${AHEAD_API}/repair-requests`).forEach((req) => {
      expect(req.request.params.get('status')).toBe('PENDING');
      req.flush(pageFixture([repairFixture()], { totalElements: 1 }));
    });
    http
      .match((req) => req.url === `${AHEAD_API}/notifications/unread-count`)
      .forEach((req) => req.flush({ count: 3 }));
    http
      .match((req) => req.url === `${AHEAD_API}/spots`)
      .forEach((req) => req.flush([spotFixture()]));
  }

  afterEach(() => {
    http.verify();
  });

  it('composes bookings, active/overdue rents, pending repairs, and unread count', async () => {
    create();
    flushOverview();
    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('Горные лыжи');
    expect(text).toContain('Иван Клиентов');
    expect(text).toContain('Ожидает');
    expect(text).toContain('3');
    expect(store.bookings()).toHaveLength(1);
    expect(store.activeRents()).toHaveLength(1);
    expect(store.overdueRents()).toHaveLength(1);
    expect(store.pendingRepairs()).toHaveLength(1);
    expect(store.unreadCount()).toBe(3);
  });

  it('keeps other blocks alive when the bookings block fails', async () => {
    create();
    http.match((req) => req.url === `${AHEAD_API}/bookings`).forEach((req) =>
      req.flush(problemFixture({ status: 500, code: 'INTERNAL_ERROR' }), {
        status: 500,
        statusText: 'Server Error',
        headers: { 'Content-Type': 'application/problem+json' },
      }),
    );
    http.match((req) => req.url === `${AHEAD_API}/rents`).forEach((req) => {
      const state = req.request.params.get('state');
      req.flush(pageFixture([rentFixture({ state: state === 'OVERDUE' ? 'OVERDUE' : 'ACTIVE' })]));
    });
    http.match((req) => req.url === `${AHEAD_API}/repair-requests`).forEach((req) =>
      req.flush(pageFixture([repairFixture()])),
    );
    http
      .match((req) => req.url === `${AHEAD_API}/notifications/unread-count`)
      .forEach((req) => req.flush({ count: 2 }));

    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('Не удалось выполнить операцию');
    expect(text).toContain('Иван Клиентов');
    expect(text).toContain('Ожидает');
  });

  it('does not show a spot selector for an EMPLOYEE', async () => {
    create(false);
    flushOverview();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(byControl(fixture.nativeElement as HTMLElement, 'spotId')).toBeNull();
  });

  it('shows a spot selector for a MANAGER', async () => {
    create(true);
    flushOverview();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(byControl(fixture.nativeElement as HTMLElement, 'spotId')).not.toBeNull();
  });
});
