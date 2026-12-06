import { TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';

import { CatalogApi } from '@api/catalog.api';
import type { AvailabilityItem } from '@models/catalog.model';
import type { ApiProblem } from '@models/api.model';
import { SearchStore, EMPTY_SEARCH_QUERY } from './search.store';
import type { SearchQuery } from './search.store';
import {
  availabilityFixture,
  problem400Fixture,
  problem404Fixture,
} from '../../../../_shared/ahead-fixtures';

function catalogApiMock() {
  return { getAvailability: vi.fn(), getSizes: vi.fn() };
}

const validQuery: SearchQuery = {
  spotId: 1,
  typeId: 1,
  size: 160,
  start: '2026-12-12T10:00:00',
  end: '2026-12-12T14:00:00',
};

// Covers PLAYBOOK §8 M3 SearchStore contract, Module M3. No Router.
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

  it('searches availability, toggles loading, and stores results', () => {
    const subject = new Subject<AvailabilityItem[]>();
    api.getAvailability.mockReturnValue(subject.asObservable());

    store.search(validQuery);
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
    expect(store.query()).toEqual(validQuery);
  });

  it('ignores a stale availability response', () => {
    const first = new Subject<AvailabilityItem[]>();
    const second = new Subject<AvailabilityItem[]>();
    api.getAvailability
      .mockReturnValueOnce(first.asObservable())
      .mockReturnValueOnce(second.asObservable());

    store.search(validQuery);
    store.search({ ...validQuery, size: 170 });

    second.next([availabilityFixture({ inventoryId: 2 })]);
    second.complete();
    first.next([availabilityFixture({ inventoryId: 1 })]);
    first.complete();

    expect(store.results()).toHaveLength(1);
    expect(store.results()[0].inventoryId).toBe(2);
  });

  it('treats empty results as empty, not an error', () => {
    api.getAvailability.mockReturnValue(of([]));

    store.search(validQuery);

    expect(store.results()).toEqual([]);
    expect(store.error()).toBeNull();
    expect(store.loading()).toBe(false);
  });

  it.each([
    ['400', problem400Fixture([{ field: 'end', message: 'Интервал некорректен' }])],
    ['404', problem404Fixture()],
  ])('stores a %s availability error', (_label, problem: ApiProblem) => {
    api.getAvailability.mockReturnValue(throwError(() => problem));

    store.search(validQuery);

    expect(store.error()).toBe(problem);
    expect(store.loading()).toBe(false);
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
    store.search(validQuery);
    store.loadSizes(1, 1);

    store.reset();

    expect(store.query()).toEqual(EMPTY_SEARCH_QUERY);
    expect(store.results()).toEqual([]);
    expect(store.sizes()).toEqual([]);
    expect(store.error()).toBeNull();
    expect(store.loading()).toBe(false);
  });
});
