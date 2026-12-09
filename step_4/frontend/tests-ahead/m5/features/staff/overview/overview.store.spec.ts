import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { BookingApi } from '@api/booking.api';
import { NotificationApi } from '@api/notification.api';
import { RepairApi } from '@api/repair.api';
import { RentApi } from '@api/rent.api';
import { SessionService } from '@core/auth/session.service';
import { OverviewStore } from './overview.store';
import {
  bookingFixture,
  employeeUserFixture,
  managerUserFixture,
  pageFixture,
  problemFixture,
  rentFixture,
  repairFixture,
} from '../../../../_shared4/ahead45-fixtures';

function mocks() {
  return {
    bookings: { list: vi.fn() },
    rents: { list: vi.fn() },
    repairs: { list: vi.fn() },
    notifications: { unreadCount: vi.fn() },
    session: {
      isManager: signal(false),
      role: signal<'CLIENT' | 'EMPLOYEE' | 'MANAGER' | null>('EMPLOYEE'),
      user: signal(employeeUserFixture()),
      isStaff: signal(true),
      isAuthenticated: signal(true),
    },
  };
}

// Covers PLAYBOOK §8 M5 OverviewStore contract, Module M5.
describe('OverviewStore', () => {
  let store: OverviewStore;
  let m: ReturnType<typeof mocks>;

  beforeEach(() => {
    m = mocks();
    TestBed.configureTestingModule({
      providers: [
        OverviewStore,
        { provide: BookingApi, useValue: m.bookings },
        { provide: RentApi, useValue: m.rents },
        { provide: RepairApi, useValue: m.repairs },
        { provide: NotificationApi, useValue: m.notifications },
        { provide: SessionService, useValue: m.session },
      ],
    });
    store = TestBed.inject(OverviewStore);
  });

  function flushAll(): void {
    m.bookings.list.mockReturnValue(
      of(pageFixture([bookingFixture()], { totalElements: 1 })),
    );
    m.rents.list.mockImplementation((query: { state?: string }) =>
      of(
        pageFixture(
          [rentFixture({ state: query.state === 'OVERDUE' ? 'OVERDUE' : 'ACTIVE' })],
          { totalElements: 1 },
        ),
      ),
    );
    m.repairs.list.mockReturnValue(of(pageFixture([repairFixture()], { totalElements: 1 })));
    m.notifications.unreadCount.mockReturnValue(of({ count: 3 }));
  }

  it('load() composes the five documented blocks for an EMPLOYEE', () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-12-10T10:00:00'));
    flushAll();

    store.load();
    vi.useRealTimers();

    const bookingQuery = m.bookings.list.mock.calls[0][0] as Record<string, unknown>;
    expect(bookingQuery['status']).toBe('UPCOMING');
    expect(bookingQuery['dateFrom']).toBe('2026-12-10');
    expect(bookingQuery['dateTo']).toBe('2026-12-17');
    expect(bookingQuery['spotId']).toBeUndefined();

    expect(m.rents.list).toHaveBeenCalledWith(expect.objectContaining({ state: 'ACTIVE' }));
    expect(m.rents.list).toHaveBeenCalledWith(expect.objectContaining({ state: 'OVERDUE' }));
    expect(m.repairs.list).toHaveBeenCalledWith(expect.objectContaining({ status: 'PENDING' }));
    const repairQuery = m.repairs.list.mock.calls[0][0] as Record<string, unknown>;
    expect(repairQuery['spotId']).toBeUndefined();
    expect(m.notifications.unreadCount).toHaveBeenCalled();

    expect(store.bookings()).toHaveLength(1);
    expect(store.activeRents()).toHaveLength(1);
    expect(store.overdueRents()).toHaveLength(1);
    expect(store.pendingRepairs()).toHaveLength(1);
    expect(store.unreadCount()).toBe(3);
    expect(store.errorBookings()).toBeNull();
  });

  it('passes spotId to manager queries', () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-12-10T10:00:00'));
    m.session.isManager.set(true);
    m.session.role.set('MANAGER');
    m.session.user.set(managerUserFixture());
    flushAll();

    store.load(1);
    vi.useRealTimers();

    expect(m.bookings.list).toHaveBeenCalledWith(expect.objectContaining({ spotId: 1 }));
    expect(m.rents.list).toHaveBeenCalledWith(expect.objectContaining({ spotId: 1 }));
    expect(m.repairs.list).toHaveBeenCalledWith(expect.objectContaining({ spotId: 1 }));
  });

  it('keeps blocks independent when bookings fail', () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-12-10T10:00:00'));
    flushAll();
    m.bookings.list.mockReturnValue(
      throwError(() => problemFixture({ status: 500, code: 'INTERNAL_ERROR' })),
    );

    store.load();
    vi.useRealTimers();

    expect(store.errorBookings()).not.toBeNull();
    expect(store.activeRents()).toHaveLength(1);
    expect(store.overdueRents()).toHaveLength(1);
    expect(store.pendingRepairs()).toHaveLength(1);
    expect(store.unreadCount()).toBe(3);
  });
});
