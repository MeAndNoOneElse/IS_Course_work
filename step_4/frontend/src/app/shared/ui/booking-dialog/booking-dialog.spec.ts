import { ComponentFixture, TestBed } from '@angular/core/testing';
import type { Mock } from 'vitest';
import type { Booking } from '@models/booking.model';
import { HttpTestingController } from '@angular/common/http/testing';
import { MessageService } from 'primeng/api';

import { SessionService } from '@core/auth/session.service';
import { BookingDialog } from './booking-dialog';
import {
  AHEAD_API,
  byControl,
  findButtonByText,
  provideAheadProviders,
  rootText,
} from '../../../../testing/ahead-page-harness';
import {
  bookingFixture,
  clientUserFixture,
  problem400Fixture,
  problem404Fixture,
  problem409Fixture,
  problemFixture,
  tokenResponseFixture,
} from '../../../../testing/fixtures';

// Covers FR-UI-BKG-01, PLAYBOOK §5.4/§8 M3, Module M3.
describe('BookingDialog', () => {
  let fixture: ComponentFixture<BookingDialog>;
  let http: HttpTestingController;
  let created: Mock<(value: Booking) => void>;
  let visibleChange: Mock<(value: boolean) => void>;
  let add: ReturnType<typeof vi.spyOn>;

  function create(
    start = '2026-12-12T10:00:00',
    end = '2026-12-12T14:00:00',
  ): void {
    TestBed.configureTestingModule({
      imports: [BookingDialog],
      providers: provideAheadProviders([]),
    });
    TestBed.inject(SessionService).applyTokenResponse(
      tokenResponseFixture({ user: clientUserFixture() }),
    );
    fixture = TestBed.createComponent(BookingDialog);
    fixture.componentRef.setInput('inventoryId', 10);
    fixture.componentRef.setInput('start', start);
    fixture.componentRef.setInput('end', end);
    fixture.componentRef.setInput('visible', true);
    fixture.detectChanges();

    http = TestBed.inject(HttpTestingController);
    created = vi.fn<(value: Booking) => void>();
    visibleChange = vi.fn<(value: boolean) => void>();
    fixture.componentInstance.created.subscribe(created);
    fixture.componentInstance.visibleChange.subscribe(visibleChange);
    add = vi.spyOn(TestBed.inject(MessageService), 'add');
  }

  function dialogRoot(): HTMLElement | null {
    return document.body.querySelector<HTMLElement>('.p-dialog');
  }

  function dialogText(): string {
    return dialogRoot()?.textContent ?? '';
  }

  function submit(): void {
    const root = dialogRoot();
    expect(root).not.toBeNull();
    findButtonByText(root as HTMLElement, 'Забронировать')?.click();
    fixture.detectChanges();
  }

  afterEach(() => {
    http.verify();
  });

  it('shows readonly inventoryId and editable start/end controls', () => {
    create();
    const text = dialogRoot()?.textContent ?? '';

    expect(text).toContain('10');
    expect(byControl(dialogRoot() as HTMLElement, 'start')).not.toBeNull();
    expect(byControl(dialogRoot() as HTMLElement, 'end')).not.toBeNull();
  });

  it('blocks submit when end is not after start', () => {
    create('2026-12-12T14:00:00', '2026-12-12T10:00:00');
    submit();

    expect(http.match((req) => req.url === `${AHEAD_API}/bookings`)).toHaveLength(0);
    expect(dialogText()).toContain('Время окончания должно быть позже начала');
  });

  it('creates a booking, emits created, and closes on success', async () => {
    create();
    submit();

    const req = http.expectOne(`${AHEAD_API}/bookings`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      inventoryId: 10,
      start: '2026-12-12T10:00:00',
      end: '2026-12-12T14:00:00',
    });
    const booking = bookingFixture({ inventoryId: 10 });
    req.flush(booking);

    await fixture.whenStable();
    fixture.detectChanges();

    expect(created).toHaveBeenCalledWith(booking);
    expect(visibleChange).toHaveBeenCalledWith(false);
    expect(JSON.stringify(add.mock.calls)).toContain('Бронь создана');
  });

  it('disables submit while the booking request is in flight', () => {
    create();
    submit();

    const button = findButtonByText(dialogRoot() as HTMLElement, 'Забронировать');
    expect(button?.disabled).toBe(true);

    http.expectOne(`${AHEAD_API}/bookings`).flush(bookingFixture());
  });

  it('shows BOOKING_CONFLICT and keeps the dialog open', async () => {
    create();
    submit();

    http.expectOne(`${AHEAD_API}/bookings`).flush(
      problemFixture({
        status: 409,
        code: 'BOOKING_CONFLICT',
        detail: 'Этот предмет уже забронирован на выбранный интервал. Выберите другой.',
      }),
      { status: 409, statusText: 'Conflict', headers: { 'Content-Type': 'application/problem+json' } },
    );
    await fixture.whenStable();
    fixture.detectChanges();

    expect(dialogText()).toContain('Этот предмет уже забронирован');
    expect(visibleChange).not.toHaveBeenCalledWith(false);
    expect(created).not.toHaveBeenCalled();
  });

  it('shows INVENTORY_NOT_AVAILABLE and keeps the dialog open', async () => {
    create();
    submit();

    http.expectOne(`${AHEAD_API}/bookings`).flush(
      problemFixture({
        status: 409,
        code: 'INVENTORY_NOT_AVAILABLE',
        detail: 'Предмет недоступен для бронирования',
      }),
      { status: 409, statusText: 'Conflict', headers: { 'Content-Type': 'application/problem+json' } },
    );
    await fixture.whenStable();
    fixture.detectChanges();

    expect(dialogText()).toContain('Предмет недоступен для бронирования');
    expect(visibleChange).not.toHaveBeenCalledWith(false);
  });

  it('shows 400 field errors without closing', async () => {
    create();
    submit();

    http.expectOne(`${AHEAD_API}/bookings`).flush(
      problem400Fixture([{ field: 'end', message: 'Некорректная дата' }]),
      { status: 400, statusText: 'Bad Request', headers: { 'Content-Type': 'application/problem+json' } },
    );
    await fixture.whenStable();
    fixture.detectChanges();

    expect(dialogText()).toContain('Некорректная дата');
    expect(visibleChange).not.toHaveBeenCalledWith(false);
  });

  it('shows "Предмет не найден" on 404 without closing', async () => {
    create();
    submit();

    http.expectOne(`${AHEAD_API}/bookings`).flush(problemFixture({ status: 404, code: 'NOT_FOUND', detail: 'Предмет не найден' }), {
      status: 404,
      statusText: 'Not Found',
      headers: { 'Content-Type': 'application/problem+json' },
    });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(dialogText()).toContain('Предмет не найден');
    expect(visibleChange).not.toHaveBeenCalledWith(false);
  });
});
