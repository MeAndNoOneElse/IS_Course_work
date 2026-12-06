import { TestBed } from '@angular/core/testing';

import { DataInvalidationService } from '@core/services/data-invalidation.service';

// Covers PLAYBOOK §4.8 DataInvalidationService, Module M5.
// InvalidationKey is being synced to:
// 'bookings' | 'rents' | 'inventory' | 'repairs' | 'analytics'.
describe('DataInvalidationService', () => {
  let service: DataInvalidationService;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [DataInvalidationService] });
    service = TestBed.inject(DataInvalidationService);
  });

  it('starts with all five documented versions at 0', () => {
    expect(service.versions()).toEqual({
      bookings: 0,
      rents: 0,
      inventory: 0,
      repairs: 0,
      analytics: 0,
    });
    expect(service.version('bookings')()).toBe(0);
    expect(service.version('rents')()).toBe(0);
    expect(service.version('inventory')()).toBe(0);
    expect(service.version('repairs')()).toBe(0);
    expect(service.version('analytics')()).toBe(0);
  });

  it('increments only the requested keys', () => {
    service.invalidate('bookings', 'rents');

    expect(service.version('bookings')()).toBe(1);
    expect(service.version('rents')()).toBe(1);
    expect(service.version('inventory')()).toBe(0);
    expect(service.version('repairs')()).toBe(0);
    expect(service.version('analytics')()).toBe(0);
  });

  it('increments every key in one call', () => {
    service.invalidate('bookings', 'rents', 'inventory', 'repairs', 'analytics');

    expect(service.versions()).toEqual({
      bookings: 1,
      rents: 1,
      inventory: 1,
      repairs: 1,
      analytics: 1,
    });
  });

  it('deduplicates repeated keys in one invalidate call', () => {
    service.invalidate('bookings', 'bookings', 'rents', 'repairs', 'repairs', 'analytics');

    expect(service.version('bookings')()).toBe(1);
    expect(service.version('rents')()).toBe(1);
    expect(service.version('inventory')()).toBe(0);
    expect(service.version('repairs')()).toBe(1);
    expect(service.version('analytics')()).toBe(1);
  });

  it('increments again on a subsequent invalidate call', () => {
    service.invalidate('inventory');
    service.invalidate('inventory');

    expect(service.version('inventory')()).toBe(2);
    expect(service.versions()).toEqual({
      bookings: 0,
      rents: 0,
      inventory: 2,
      repairs: 0,
      analytics: 0,
    });
  });

  it('does not notify when called with no keys', () => {
    service.invalidate();
    expect(service.versions()).toEqual({
      bookings: 0,
      rents: 0,
      inventory: 0,
      repairs: 0,
      analytics: 0,
    });
  });

  it('returns a key-specific signal that reflects the shared record', () => {
    const bookings = service.version('bookings');
    const repairs = service.version('repairs');
    const analytics = service.version('analytics');

    expect(bookings()).toBe(0);
    service.invalidate('bookings', 'repairs', 'analytics');

    expect(bookings()).toBe(1);
    expect(repairs()).toBe(1);
    expect(analytics()).toBe(1);
    expect(service.versions().bookings).toBe(1);
  });
});
