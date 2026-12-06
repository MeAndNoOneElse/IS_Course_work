import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { InventoryApi } from '@api/inventory.api';
import { InventoryDetailStore } from './inventory-detail.store';
import {
  historyFixture,
  inventoryFixture,
  problemFixture,
  repairRecommendationFixture,
} from '../../../../_shared6/ahead67-fixtures';

describe('InventoryDetailStore', () => {
  let store: InventoryDetailStore;
  let api: { get: ReturnType<typeof vi.fn>; history: ReturnType<typeof vi.fn>; repairRecommendation: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    api = { get: vi.fn(), history: vi.fn(), repairRecommendation: vi.fn() };
    TestBed.configureTestingModule({
      providers: [InventoryDetailStore, { provide: InventoryApi, useValue: api }],
    });
    store = TestBed.inject(InventoryDetailStore);
  });

  it('load() fetches item and history but not recommendation', () => {
    api.get.mockReturnValue(of(inventoryFixture()));
    api.history.mockReturnValue(of([historyFixture()]));

    store.load(10);

    expect(store.item()?.id).toBe(10);
    expect(store.history()).toHaveLength(1);
    expect(api.repairRecommendation).not.toHaveBeenCalled();
    expect(store.loadingItem()).toBe(false);
    expect(store.loadingHistory()).toBe(false);
  });

  it('history error does not clear item', () => {
    api.get.mockReturnValue(of(inventoryFixture()));
    api.history.mockReturnValue(throwError(() => problemFixture({ status: 500 })));

    store.load(10);

    expect(store.item()).not.toBeNull();
    expect(store.errorHistory()).not.toBeNull();
    expect(store.errorItem()).toBeNull();
  });

  it('loadRecommendation() sets recommendation independently', () => {
    api.repairRecommendation.mockReturnValue(of(repairRecommendationFixture()));

    store.loadRecommendation(10);

    expect(store.recommendation()?.inventoryId).toBe(10);
    expect(store.errorRecommendation()).toBeNull();
  });

  it('recommendation error does not break item/history', () => {
    api.get.mockReturnValue(of(inventoryFixture()));
    api.history.mockReturnValue(of([historyFixture()]));
    api.repairRecommendation.mockReturnValue(
      throwError(() => problemFixture({ status: 404, code: 'NOT_FOUND' })),
    );

    store.load(10);
    store.loadRecommendation(10);

    expect(store.item()).not.toBeNull();
    expect(store.history()).toHaveLength(1);
    expect(store.errorRecommendation()).not.toBeNull();
  });

  it('refresh() refetches item/history and only a loaded recommendation', () => {
    api.get.mockReturnValue(of(inventoryFixture()));
    api.history.mockReturnValue(of([]));
    store.load(10);
    store.loadRecommendation(10);
    api.repairRecommendation.mockReturnValue(of(repairRecommendationFixture()));

    store.refresh(10);

    expect(api.get).toHaveBeenCalledTimes(2);
    expect(api.history).toHaveBeenCalledTimes(2);
    expect(api.repairRecommendation).toHaveBeenCalledTimes(2);
  });

  it('loadHistory() can reload only history', () => {
    api.history.mockReturnValue(of([historyFixture()]));
    store.loadHistory(10);
    expect(store.history()).toHaveLength(1);
    expect(api.get).not.toHaveBeenCalled();
  });
});
