import { TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';

import { BookingApi } from '@api/booking.api';
import type { Page } from '@models/api.model';
import type { Booking } from '@models/booking.model';
import { BookingsStore } from './bookings.store';
import {
  bookingFixture,
  pageFixture,
  problem409Fixture,
} from '../../../../_shared4/ahead45-fixtures';

function bookingApiMock() {
  return { listMine: vi.fn(), list: vi.fn(), get: vi.fn(), create: vi.fn(), cancel: vi.fn() };
}

// Covers PLAYBOOK §8 M4 BookingsStore contract, Module M4.
describe('BookingsStore', () => {
  let store: BookingsStore;
  let api: ReturnType<typeof bookingApiMock>;

  beforeEach(() => {
    api = bookingApiMock();
    TestBed.configureTestingModule({
      providers: [BookingsStore, { provide: BookingApi, useValue: api }],
    });
    store = TestBed.inject(BookingsStore);
  });

  it('loads items/total/loading/error/query', () => {
    const subject = new Subject<Page<Booking>>();
    api.listMine.mockReturnValue(subject.asObservable());

    store.load();
    expect(store.loading()).toBe(true);
    expect(api.listMine).toHaveBeenCalledWith({ page: 0, size: 20 });

    subject.next(pageFixture([bookingFixture()], { totalElements: 1 }));
    subject.complete();

    expect(store.loading()).toBe(false);
    expect(store.items()).toHaveLength(1);
    expect(store.total()).toBe(1);
    expect(store.error()).toBeNull();
    expect(store.query()).toEqual({ page: 0, size: 20 });
  });

  it('load(patch) forwards the status filter', () => {
    api.listMine.mockReturnValue(of(pageFixture([])));

    store.load({ status: 'FINISHED' });

    expect(store.query().status).toBe('FINISHED');
    expect(api.listMine).toHaveBeenCalledWith(expect.objectContaining({ status: 'FINISHED' }));
  });

  it('setPage/setSize/reload use the updated query', () => {
    api.listMine.mockReturnValue(of(pageFixture([])));

    store.setPage(2);
    store.setSize(50);
    store.reload();

    expect(store.query().page).toBe(2);
    expect(store.query().size).toBe(50);
    expect(api.listMine).toHaveBeenCalledWith({ page: 2, size: 50 });
  });

  it('cancel(204) refetches the same page and keeps filters', () => {
    api.listMine.mockReturnValue(of(pageFixture([bookingFixture()], { totalElements: 2 })));
    store.load({ status: 'UPCOMING' });
    api.cancel.mockReturnValue(of(void 0));

    store.cancel(42).subscribe();

    expect(api.cancel).toHaveBeenCalledWith(42);
    expect(api.listMine).toHaveBeenCalledTimes(2);
    expect(api.listMine).toHaveBeenLastCalledWith(
      expect.objectContaining({ page: 0, status: 'UPCOMING' }),
    );
  });

  it('cancel(204) on the last row of page > 0 loads the previous page', () => {
    store.setPage(1);
    api.listMine.mockReturnValueOnce(
      of(pageFixture([bookingFixture()], { page: 1, totalElements: 21 })),
    );
    store.load();
    api.cancel.mockReturnValue(of(void 0));
    api.listMine.mockReturnValueOnce(of(pageFixture([], { page: 0, totalElements: 20 })));

    store.cancel(42).subscribe();

    expect(api.listMine).toHaveBeenLastCalledWith(expect.objectContaining({ page: 0 }));
  });

  it('cancel(409) rethrows and keeps the list', () => {
    api.listMine.mockReturnValue(of(pageFixture([bookingFixture()])));
    store.load();
    const before = store.items();
    const problem = problem409Fixture('BOOKING_CONFLICT');
    api.cancel.mockReturnValue(throwError(() => problem));

    let error: unknown;
    store.cancel(42).subscribe({ error: (value: unknown) => (error = value) });

    expect(error).toBe(problem);
    expect(store.items()).toBe(before);
  });

  it('invalidate() keeps items until the next response', () => {
    api.listMine.mockReturnValueOnce(of(pageFixture([bookingFixture()])));
    store.load();
    const before = store.items();

    store.invalidate();
    const subject = new Subject<Page<Booking>>();
    api.listMine.mockReturnValueOnce(subject.asObservable());
    store.load();

    expect(store.items()).toBe(before);

    subject.next(pageFixture([bookingFixture({ id: 99 })]));
    subject.complete();
    expect(store.items()[0].id).toBe(99);
  });
});
