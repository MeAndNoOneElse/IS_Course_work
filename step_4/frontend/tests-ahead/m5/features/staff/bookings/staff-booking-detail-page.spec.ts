import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';
import { MessageService } from 'primeng/api';

import { SessionService } from '@core/auth/session.service';
import { StaffBookingsStore } from './staff-bookings.store';
import { ConfirmService } from '@core/services/confirm.service';
import { StaffBookingDetailPage } from './staff-booking-detail-page';
import {
  AHEAD_API,
  AheadDummyPage,
  createPage,
  findButtonByText,
  rootText,
} from '../../../../_shared4/ahead45-harness';
import {
  bookingFixture,
  employeeTokenFixture,
  managerTokenFixture,
  problem403Fixture,
  problem404Fixture,
  rentFixture,
} from '../../../../_shared4/ahead45-fixtures';

const routes = [
  { path: 'app/bookings/:id', component: AheadDummyPage },
  { path: 'app/bookings', component: AheadDummyPage },
  { path: 'app/rents/:id', component: AheadDummyPage },
  { path: 'forbidden', component: AheadDummyPage },
  { path: '**', component: AheadDummyPage },
];

const routeStub = {
  snapshot: { paramMap: convertToParamMap({ id: '42' }) },
  paramMap: of(convertToParamMap({ id: '42' })),
};

// Covers FR-UI-EBKG-02..04, PLAYBOOK §8 M5, Module M5.
describe('StaffBookingDetailPage', () => {
  let fixture: ComponentFixture<StaffBookingDetailPage>;
  let http: HttpTestingController;
  let router: Router;
  let navigate: ReturnType<typeof vi.spyOn>;
  let navigateByUrl: ReturnType<typeof vi.spyOn>;
  let confirm: { confirm: ReturnType<typeof vi.fn> };

  function create(manager = false): void {
    confirm = { confirm: vi.fn().mockResolvedValue(true) };
    fixture = createPage(StaffBookingDetailPage, [
      provideRouter(routes),
      { provide: ActivatedRoute, useValue: routeStub },
      { provide: ConfirmService, useValue: confirm },
    ]);
    TestBed.inject(SessionService).applyTokenResponse(
      manager ? managerTokenFixture() : employeeTokenFixture(),
    );
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  }

  function load(overrides: Parameters<typeof bookingFixture>[0] = {}): void {
    http.expectOne(`${AHEAD_API}/bookings/42`).flush(
      bookingFixture({ id: 42, status: 'UPCOMING', spotId: 1, ...overrides }),
    );
  }

  afterEach(() => {
    http.verify();
  });

  it('renders client, spot, and issue/cancel actions for a non-FINISHED booking', async () => {
    create();
    load();
    await fixture.whenStable();
    fixture.detectChanges();

    const text = rootText(fixture);
    expect(text).toContain('Иван Клиентов');
    expect(text).toContain('ул. Горная, 1');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Выдать')).not.toBeNull();
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Отменить')).not.toBeNull();
  });

  it('hides issue and shows the exact spot-undefined message when spotId=null', async () => {
    create();
    load({ spotId: null });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(rootText(fixture)).toContain('Точка брони не определена — выдача недоступна');
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Выдать')).toBeNull();
  });

  it('hides issue for an EMPLOYEE whose spot differs from booking.spotId', async () => {
    create(false);
    load({ spotId: 2 });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Выдать')).toBeNull();
  });

  it('shows issue for a MANAGER even when booking.spotId differs', async () => {
    create(true);
    load({ spotId: 2 });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Выдать')).not.toBeNull();
  });

  it('hides issue/cancel for FINISHED', async () => {
    create();
    load({ status: 'FINISHED' });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Выдать')).toBeNull();
    expect(findButtonByText(fixture.nativeElement as HTMLElement, 'Отменить')).toBeNull();
  });

  it('opens the issue dialog', async () => {
    create();
    load();
    await fixture.whenStable();
    fixture.detectChanges();

    findButtonByText(fixture.nativeElement as HTMLElement, 'Выдать')?.click();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(document.body.querySelector('.p-dialog')).not.toBeNull();
  });

  it('cancels the booking after confirmation and returns to the list', async () => {
    create();
    load();
    await fixture.whenStable();
    fixture.detectChanges();

    findButtonByText(fixture.nativeElement as HTMLElement, 'Отменить')?.click();
    fixture.detectChanges();

    const req = http.expectOne(`${AHEAD_API}/bookings/42`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });

    await fixture.whenStable();
    fixture.detectChanges();

    expect(
      JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]),
    ).toContain('/app/bookings');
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
  it('navigates to /app/rents/:id after issue', async () => {
    const store = { issueRent: vi.fn().mockReturnValue(of(rentFixture({ id: 51 }))) };
    fixture = createPage(StaffBookingDetailPage, [
      provideRouter(routes),
      { provide: ActivatedRoute, useValue: routeStub },
      { provide: ConfirmService, useValue: { confirm: vi.fn().mockResolvedValue(true) } },
      { provide: StaffBookingsStore, useValue: store },
    ]);
    TestBed.inject(SessionService).applyTokenResponse(employeeTokenFixture());
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    const add = vi.spyOn(TestBed.inject(MessageService), 'add');
    load();
    await fixture.whenStable();
    fixture.detectChanges();
    findButtonByText(fixture.nativeElement as HTMLElement, '\u0412\u044b\u0434\u0430\u0442\u044c')?.click();
    fixture.detectChanges();
    await fixture.whenStable();
    const dialog = document.body.querySelector<HTMLElement>('.p-dialog');
    if (dialog) { findButtonByText(dialog, '\u0412\u044b\u0434\u0430\u0442\u044c')?.click(); }
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    const calls = JSON.stringify([navigate.mock.calls, navigateByUrl.mock.calls]);
    expect(calls).toContain('/app/rents');
    expect(calls).toContain('51');
    expect(JSON.stringify(add.mock.calls)).toContain('\u0418\u043d\u0432\u0435\u043d\u0442\u0430\u0440\u044c \u0432\u044b\u0434\u0430\u043d');
    http
      .match((request) => request.url === `${AHEAD_API}/rents/51`)
      .forEach((request) => request.flush(rentFixture({ id: 51 })));
  });
});
