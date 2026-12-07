import { TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';

import { CatalogApi } from '@api/catalog.api';
import {
  availabilityFixture,
  problem400Fixture,
  problem404Fixture,
} from '../../../../testing/fixtures';
import {
  DEFAULT_INTERVAL_HOURS,
  EMPTY_SEARCH_QUERY,
  SearchStore,
  type AvailabilityRequest,
} from './search.store';
import type { AvailabilityItem } from '@models/catalog.model';
import type { ApiProblem } from '@models/api.model';

function catalogApiMock() {
  return { getAvailability: vi.fn(), getSizes: vi.fn() };
}

const validQuery: AvailabilityRequest = {
  spotId: 1,
  typeId: 1,
  size: 160,
  start: '2026-12-12T10:00:00',
  end: '2026-12-12T14:00:00',
};

// Covers fixes #11: стор сводит комбинации availability-запросов. No Router.
describe('SearchStore', () => {
  let store: SearchStore;
  let api: ReturnType<typeof catalogApiMock>;

  beforeEach(() => {
    api = catalogApiMock();
    TestBed.configureTestingModule({
      providers: [SearchStore, { provide: CatalogApi, useValue: api }],
    });
    store = TestBed.inject(SearchStore);
  });

  it('searchRequests availability, toggles loading, and flattens results', () => {
    const subject = new Subject<AvailabilityItem[]>();
    api.getAvailability.mockReturnValue(subject.asObservable());

    store.searchRequests([validQuery]);
    expect(store.loading()).toBe(true);
    expect(api.getAvailability).toHaveBeenCalledWith(1, {
      typeId: 1,
      size: 160,
      start: '2026-12-12T10:00:00',
      end: '2026-12-12T14:00:00',
    });

    subject.next([availabilityFixture()]);
    subject.complete();

    expect(store.loading()).toBe(false);
    expect(store.results()).toHaveLength(1);
    expect(store.error()).toBeNull();
  });

  it('runs multiple combos in parallel and keeps the order', () => {
    const comboA = [availabilityFixture({ inventoryId: 10 })];
    const comboB = [availabilityFixture({ inventoryId: 11 })];
    api.getAvailability
      .mockReturnValueOnce(of(comboA))
      .mockReturnValueOnce(of(comboB));

    store.searchRequests([
      validQuery,
      { ...validQuery, spotId: 2, size: 165 },
    ]);

    expect(api.getAvailability).toHaveBeenCalledTimes(2);
    expect(store.results().map((item) => item.inventoryId)).toEqual([10, 11]);
    expect(store.loading()).toBe(false);
  });

  it('ignores a stale availability response', () => {
    const first = new Subject<AvailabilityItem[]>();
    const second = new Subject<AvailabilityItem[]>();
    api.getAvailability
      .mockReturnValueOnce(first.asObservable())
      .mockReturnValueOnce(second.asObservable());

    store.searchRequests([validQuery]);
    store.searchRequests([{ ...validQuery, size: 170 }]);

    second.next([availabilityFixture({ inventoryId: 2 })]);
    second.complete();
    first.next([availabilityFixture({ inventoryId: 1 })]);
    first.complete();

    expect(store.results()).toHaveLength(1);
    expect(store.results()[0].inventoryId).toBe(2);
  });

  it('treats empty results as empty, not an error', () => {
    api.getAvailability.mockReturnValue(of([]));

    store.searchRequests([validQuery]);

    expect(store.results()).toEqual([]);
    expect(store.error()).toBeNull();
    expect(store.loading()).toBe(false);
  });

  it.each([
    ['400', problem400Fixture([{ field: 'end', message: 'Интервал некорректен' }])],
    ['404', problem404Fixture()],
  ])('stores a %s availability error', (_label, problem: ApiProblem) => {
    api.getAvailability.mockReturnValue(throwError(() => problem));

    store.searchRequests([validQuery]);

    expect(store.error()).toBe(problem);
    expect(store.loading()).toBe(false);
  });

  it('clears results for an empty request list', () => {
    api.getAvailability.mockReturnValue(of([availabilityFixture()]));
    store.searchRequests([validQuery]);

    store.searchRequests([]);

    expect(store.results()).toEqual([]);
    expect(store.loading()).toBe(false);
    expect(api.getAvailability).toHaveBeenCalledTimes(1);
  });

  it('patchQuery updates typeId and resets size without calling the API', () => {
    store.patchQuery({ spotId: 1, typeId: 1, size: 160 });
    store.patchQuery({ typeId: 2 });

    expect(store.query().typeId).toBe(2);
    expect(store.query().size).toBeNull();
    expect(api.getAvailability).not.toHaveBeenCalled();
  });

  it('loadSizes uses getSizes and guards against stale responses', () => {
    const first = new Subject<number[]>();
    const second = new Subject<number[]>();
    api.getSizes
      .mockReturnValueOnce(first.asObservable())
      .mockReturnValueOnce(second.asObservable());

    store.loadSizes(1, 1);
    expect(store.loadingSizes()).toBe(true);
    store.loadSizes(1, 2);

    second.next([150]);
    second.complete();
    first.next([160, 170]);
    first.complete();

    expect(store.sizes()).toEqual([150]);
    expect(store.loadingSizes()).toBe(false);
  });

  it('reset() clears query/results/sizes/error/loading', () => {
    api.getAvailability.mockReturnValue(of([availabilityFixture()]));
    api.getSizes.mockReturnValue(of([]));
    store.searchRequests([validQuery]);
    store.loadSizes(1, 1);

    store.reset();

    expect(store.query()).toEqual(EMPTY_SEARCH_QUERY);
    expect(store.results()).toEqual([]);
    expect(store.sizes()).toEqual([]);
    expect(store.error()).toBeNull();
    expect(store.loading()).toBe(false);
  });

  it('documents the default interval constant for fixes #11', () => {
    expect(DEFAULT_INTERVAL_HOURS).toBe(5);
  });
});
