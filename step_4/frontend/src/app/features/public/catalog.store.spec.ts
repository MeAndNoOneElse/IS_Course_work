import { TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';

import { CatalogApi } from '@api/catalog.api';
import { DictionaryService } from '@core/services/dictionary.service';
import type { InventoryType, Spot, StockSummaryItem } from '@models/catalog.model';
import { CatalogStore } from './catalog.store';
import {
  inventoryTypeFixture,
  problemFixture,
  spotFixture,
  stockSummaryFixture,
} from '../../../testing/fixtures';

function dictionaryMock() {
  return {
    spots: vi.fn(),
    inventoryTypes: vi.fn(),
    repairCenters: vi.fn(),
    invalidate: vi.fn(),
  };
}

function catalogApiMock() {
  return { getStockSummary: vi.fn() };
}

// Covers PLAYBOOK §8 M3 CatalogStore contract, Module M3.
describe('CatalogStore', () => {
  let store: CatalogStore;
  let dictionary: ReturnType<typeof dictionaryMock>;
  let api: ReturnType<typeof catalogApiMock>;

  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-12-10T10:00:00'));
    dictionary = dictionaryMock();
    api = catalogApiMock();
    TestBed.configureTestingModule({
      providers: [
        CatalogStore,
        { provide: DictionaryService, useValue: dictionary },
        { provide: CatalogApi, useValue: api },
      ],
    });
    store = TestBed.inject(CatalogStore);
  });

  afterEach(() => vi.useRealTimers());

  it('loads spots through DictionaryService and toggles loadingSpots', () => {
    const subject = new Subject<Spot[]>();
    dictionary.spots.mockReturnValue(subject.asObservable());

    store.loadSpots();
    expect(store.loadingSpots()).toBe(true);
    subject.next([spotFixture()]);
    subject.complete();

    expect(store.loadingSpots()).toBe(false);
    expect(store.spots()).toHaveLength(1);
    expect(store.errorSpots()).toBeNull();
  });

  it('loads types through DictionaryService and toggles loadingTypes', () => {
    const subject = new Subject<InventoryType[]>();
    dictionary.inventoryTypes.mockReturnValue(subject.asObservable());

    store.loadTypes();
    expect(store.loadingTypes()).toBe(true);
    subject.next([inventoryTypeFixture()]);
    subject.complete();

    expect(store.loadingTypes()).toBe(false);
    expect(store.types()).toHaveLength(1);
    expect(store.errorTypes()).toBeNull();
  });

  it('passes force=true to DictionaryService and invalidates spots/types', () => {
    dictionary.spots.mockReturnValue(of([]));
    dictionary.inventoryTypes.mockReturnValue(of([]));

    store.loadSpots(true);
    store.loadTypes(true);
    store.invalidate('spots');
    store.invalidate('types');

    expect(dictionary.spots).toHaveBeenCalledWith(true);
    expect(dictionary.inventoryTypes).toHaveBeenCalledWith(true);
    expect(dictionary.invalidate).toHaveBeenCalledWith('spots');
    expect(dictionary.invalidate).toHaveBeenCalledWith('inventoryTypes');
  });

  it('loads stock summary and toggles loadingStock', () => {
    const subject = new Subject<StockSummaryItem[]>();
    api.getStockSummary.mockReturnValue(subject.asObservable());

    store.loadStockSummary();
    expect(store.loadingStock()).toBe(true);
    expect(api.getStockSummary).toHaveBeenCalled();

    subject.next([stockSummaryFixture()]);
    subject.complete();
    expect(store.loadingStock()).toBe(false);
    expect(store.stockSummary()).toHaveLength(1);
  });

  it('caches stock for 60 seconds', () => {
    api.getStockSummary.mockReturnValue(of([stockSummaryFixture()]));

    store.loadStockSummary();
    store.loadStockSummary();
    expect(api.getStockSummary).toHaveBeenCalledTimes(1);

    vi.advanceTimersByTime(60_001);
    store.loadStockSummary();
    expect(api.getStockSummary).toHaveBeenCalledTimes(2);
  });

  it('uses separate stock cache keys for different spotId values', () => {
    api.getStockSummary.mockReturnValue(of([stockSummaryFixture()]));

    store.loadStockSummary(1);
    store.loadStockSummary(2);
    store.loadStockSummary(1);

    expect(api.getStockSummary).toHaveBeenCalledTimes(2);
    expect(api.getStockSummary).toHaveBeenNthCalledWith(1, 1);
    expect(api.getStockSummary).toHaveBeenNthCalledWith(2, 2);
  });

  it('deduplicates an in-flight stock request', () => {
    const subject = new Subject<StockSummaryItem[]>();
    api.getStockSummary.mockReturnValue(subject.asObservable());

    store.loadStockSummary(1);
    store.loadStockSummary(1);
    expect(api.getStockSummary).toHaveBeenCalledTimes(1);

    subject.next([stockSummaryFixture()]);
    subject.complete();
    expect(store.stockSummary()).toHaveLength(1);
  });

  it('invalidate("stock") clears the cache', () => {
    api.getStockSummary.mockReturnValue(of([stockSummaryFixture()]));

    store.loadStockSummary(1);
    store.invalidate('stock');
    store.loadStockSummary(1);

    expect(api.getStockSummary).toHaveBeenCalledTimes(2);
  });

  it('keeps blocks independent when stock fails', () => {
    dictionary.spots.mockReturnValue(of([spotFixture()]));
    dictionary.inventoryTypes.mockReturnValue(of([inventoryTypeFixture()]));
    store.loadSpots();
    store.loadTypes();

    const problem = problemFixture({ status: 500, code: 'INTERNAL_ERROR' });
    api.getStockSummary.mockReturnValue(throwError(() => problem));
    store.loadStockSummary();

    expect(store.errorStock()).toBe(problem);
    expect(store.spots()).toHaveLength(1);
    expect(store.types()).toHaveLength(1);
    expect(store.errorSpots()).toBeNull();
    expect(store.errorTypes()).toBeNull();
  });
});
