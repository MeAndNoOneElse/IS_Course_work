import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom, of, throwError } from 'rxjs';

import { BookingApi } from '@api/booking.api';
import { RentApi } from '@api/rent.api';
import { SessionService } from '@core/auth/session.service';
import { DataInvalidationService } from '@core/services/data-invalidation.service';
import { StaffBookingsStore } from './staff-bookings.store';
import {
  bookingFixture,
  employeeUserFixture,
  managerUserFixture,
  pageFixture,
  problem409Fixture,
  rentFixture,
} from '../../../../_shared4/ahead45-fixtures';

function mocks() {
  return {
    bookings: {
      list: vi.fn(),
      get: vi.fn(),
      cancel: vi.fn(),
      listMine: vi.fn(),
      create: vi.fn(),
    },
    rents: {
      issue: vi.fn(),
      list: vi.fn(),
      listMine: vi.fn(),
      get: vi.fn(),
      returnRent: vi.fn(),
    },
    invalidation: { invalidate: vi.fn(), version: vi.fn() },
    session: {
      isManager: signal(false),
      role: signal<'CLIENT' | 'EMPLOYEE' | 'MANAGER' | null>('EMPLOYEE'),
      user: signal(employeeUserFixture()),
      isStaff: signal(true),
      isAuthenticated: signal(true),
    },
  };
}

// Covers PLAYBOOK §8 M5 StaffBookingsStore contract, Module M5.
describe('StaffBookingsStore', () => {
  let store: StaffBookingsStore;
  let m: ReturnType<typeof mocks>;

  beforeEach(() => {
    m = mocks();
    TestBed.configureTestingModule({
      providers: [
        StaffBookingsStore,
        { provide: BookingApi, useValue: m.bookings },
        { provide: RentApi, useValue: m.rents },
        { provide: DataInvalidationService, useValue: m.invalidation },
        { provide: SessionService, useValue: m.session },
      ],
    });
    store = TestBed.inject(StaffBookingsStore);
  });

  it('strips spotId for EMPLOYEE and passes it for MANAGER', () => {
    m.bookings.list.mockReturnValue(of(pageFixture([])));

    store.load({ spotId: 1 });
    let query = m.bookings.list.mock.calls[0][0] as Record<string, unknown>;
    expect(query['spotId']).toBeUndefined();

    m.session.isManager.set(true);
    m.session.role.set('MANAGER');
    m.session.user.set(managerUserFixture());
    store.load({ spotId: 1 });
    query = m.bookings.list.mock.calls[1][0] as Record<string, unknown>;
    expect(query['spotId']).toBe(1);
  });

  it('patchQuery resets page=0', () => {
    store.setPage(2);
    store.patchQuery({ status: 'ACTIVE' });
    expect(store.query().page).toBe(0);
    expect(store.query().status).toBe('ACTIVE');
  });

  it('cancel calls DELETE and refetches', () => {
    m.bookings.list.mockReturnValue(of(pageFixture([bookingFixture()])));
    store.load();
    m.bookings.cancel.mockReturnValue(of(void 0));

    store.cancel(42).subscribe();

    expect(m.bookings.cancel).toHaveBeenCalledWith(42);
    expect(m.bookings.list).toHaveBeenCalledTimes(2);
  });

  it('cancel 409 keeps items', () => {
    m.bookings.list.mockReturnValue(of(pageFixture([bookingFixture()])));
    store.load();
    const before = store.items();
    const problem = problem409Fixture('BOOKING_CONFLICT');
    m.bookings.cancel.mockReturnValue(throwError(() => problem));

    let error: unknown;
    store.cancel(42).subscribe({ error: (value: unknown) => (error = value) });

    expect(error).toBe(problem);
    expect(store.items()).toBe(before);
  });

  it('issueRent uses booking fields, returns Rent, and invalidates bookings/rents', async () => {
    const booking = bookingFixture({ spotId: 1, clientId: 1, inventoryId: 10 });
    const rent = rentFixture({ id: 51 });
    m.rents.issue.mockReturnValue(of(rent));

    const result = await firstValueFrom(store.issueRent(booking, 4));

    expect(m.rents.issue).toHaveBeenCalledWith({
      clientId: 1,
      inventoryId: 10,
      spotId: 1,
      durationHours: 4,
    });
    expect(m.invalidation.invalidate).toHaveBeenCalledWith('bookings', 'rents');
    expect(result).toEqual(rent);
  });

  it('issueRent refuses a foreign spot and a null spot', () => {
    try {
      store.issueRent(bookingFixture({ spotId: 2 }), 1);
    } catch {
      /* expected */
    }
    try {
      store.issueRent(bookingFixture({ spotId: null }), 1);
    } catch {
      /* expected */
    }

    expect(m.rents.issue).not.toHaveBeenCalled();
    expect(m.invalidation.invalidate).not.toHaveBeenCalled();
  });

  it('invalidate() makes a later load refetch', () => {
    m.bookings.list.mockReturnValue(of(pageFixture([])));
    store.load();
    store.invalidate();
    store.load();
    expect(m.bookings.list).toHaveBeenCalledTimes(2);
  });
});
