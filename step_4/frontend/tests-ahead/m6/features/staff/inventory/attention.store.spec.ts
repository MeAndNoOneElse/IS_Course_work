import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { InventoryApi } from '@api/inventory.api';
import { AttentionStore } from './attention.store';
import {
  attentionFixture,
  problemFixture,
} from '../../../../_shared6/ahead67-fixtures';

describe('AttentionStore', () => {
  let store: AttentionStore;
  let api: { attention: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    api = { attention: vi.fn() };
    TestBed.configureTestingModule({
      providers: [AttentionStore, { provide: InventoryApi, useValue: api }],
    });
    store = TestBed.inject(AttentionStore);
  });

  it('load() stores items and the selected spotId', () => {
    api.attention.mockReturnValue(of([attentionFixture()]));

    store.load(1);

    expect(api.attention).toHaveBeenCalledWith(1);
    expect(store.items()).toHaveLength(1);
    expect(store.spotId()).toBe(1);
    expect(store.loading()).toBe(false);
    expect(store.error()).toBeNull();
  });

  it('load(undefined/null) means all spots', () => {
    api.attention.mockReturnValue(of([]));
    store.load();
    expect(api.attention).toHaveBeenCalledWith(undefined);
    store.load(null);
    expect(api.attention).toHaveBeenLastCalledWith(null);
  });

  it('stores errors independently', () => {
    api.attention.mockReturnValue(
      throwError(() => problemFixture({ status: 500, code: 'INTERNAL_ERROR' })),
    );
    store.load();
    expect(store.error()).not.toBeNull();
    expect(store.items()).toEqual([]);
  });
});
