import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';
import { MessageService } from 'primeng/api';

import { SessionService } from '@core/auth/session.service';
import { ConfirmService } from '@core/services/confirm.service';
import { MyBookingDetailPage } from './my-booking-detail-page';
import {
  AHEAD_API,
  AheadDummyPage,
  createPage,
  findButtonByText,
  rootText,
} from '../../../../_shared4/ahead45-harness';
import {
  bookingFixture,
  clientUserFixture,
  problem403Fixture,
  problem404Fixture,
  problem409Fixture,
  tokenResponseFixture,
} from '../../../../_shared4/ahead45-fixtures';

const routes = [
  { path: 'my/bookings/:id', component: AheadDummyPage },
  { path: 'my/bookings', component: AheadDummyPage },
  { path: 'forbidden', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];

const routeStub = {
  snapshot: { paramMap: convertToParamMap({ id: '42' }) },
  paramMap: of(convertToParamMap({ id: '42' })),
};

// Covers FR-UI-BKG-03/04, PLAYBOOK §8 M4, Module M4.
describe('MyBookingDetailPage', () => {
  let fixture: ComponentFixture<MyBookingDetailPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;
  let confirm: { confirm: ReturnType<typeof vi.fn> };
  let add: ReturnType<typeof vi.spyOn>;

  function create(): void {
    confirm = { confirm: vi.fn().mockResolvedValue(true) };
    fixture = createPage(MyBookingDetailPage, [
      provideRouter(routes),
      { provide: ActivatedRoute, useValue: routeStub },
      { provide: ConfirmService, useValue: confirm },
    ]);
    TestBed.inject(SessionService).applyTokenResponse(
      tokenResponseFixture({ user: clientUserFixture() }),
    );
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    add = vi.spyOn(TestBed.inject(MessageService), 'add');
  }

  function loadBooking(status: 'UPCOMING' | 'ACTIVE' | 'FINISHED' = 'UPCOMING'): void {
    http.expectOne(`${AHEAD_API}/bookings/42`).flush(
      bookingFixture({
        id: 42,
        status,
        typeName: 'Горные лыжи',
        spotAddress: 'ул. Горная, 1',
      }),
    );
  }

  function cancel(): void {
    findButtonByText(fixture.nativeElement as HTMLElement, 'Отменить бронь')?.click();
    fixture.detectChanges();
  }

  afterEach(() => {
    http.verify();
  });

  it('renders booking fields and the status badge', async () => {
    create();
    loadBooking('UPCOMING');
    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('Иван Клиентов');
    expect(text).toContain('Горные лыжи');
    expect(text).toContain('ул. Горная, 1');
    expect(text).toContain('Предстоит');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Отменить бронь')).not.toBeNull();
  });

  it('hides cancel actions for a FINISHED booking', async () => {
    create();
    loadBooking('FINISHED');
    await fixture.whenStable();
    fixture.detectChanges();

    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Отменить бронь')).toBeNull();
  });

  it('cancels after confirmation, toasts, and goes to /my/bookings without refetching the deleted card', async () => {
    create();
    loadBooking('UPCOMING');
    await fixture.whenStable();
    fixture.detectChanges();

    cancel();

    expect(confirm.confirm).toHaveBeenCalled();
    const req = http.expectOne(`${AHEAD_API}/bookings/42`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });

    await fixture.whenStable();
    fixture.detectChanges();

    expect(
      JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]),
    ).toContain('/my/bookings');
    expect(JSON.stringify(add.mock.calls)).toContain('Бронь отменена');
    expect(http.match((request) => request.url === `${AHEAD_API}/bookings/42`)).toHaveLength(0);
  });

  it('shows the conflict message and hides the cancel button after 409', async () => {
    create();
    loadBooking('UPCOMING');
    await fixture.whenStable();
    fixture.detectChanges();

    cancel();
    http.expectOne(`${AHEAD_API}/bookings/42`).flush(
      problem409Fixture('BOOKING_CONFLICT'),
      { status: 409, statusText: 'Conflict', headers: { 'Content-Type': 'application/problem+json' } },
    );

    http.match((request) => request.url === `${AHEAD_API}/bookings/42`).forEach((request) =>
      request.flush(bookingFixture({ id: 42, status: 'ACTIVE' })),
    );

    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('Бронь уже началась — отмена невозможна');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Отменить бронь')).toBeNull();
  });

  it('shows "Бронь не найдена" on 404', async () => {
    create();
    http.expectOne(`${AHEAD_API}/bookings/42`).flush(problem404Fixture(), {
      status: 404,
      statusText: 'Not Found',
      headers: { 'Content-Type': 'application/problem+json' },
    });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('Бронь не найдена');
  });

  it('redirects to /forbidden on 403', async () => {
    create();
    http.expectOne(`${AHEAD_API}/bookings/42`).flush(problem403Fixture(), {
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
