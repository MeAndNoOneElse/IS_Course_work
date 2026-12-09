import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { CatalogApi } from '@api/catalog.api';
import { InventoryTypesStore } from './inventory-types.store';
import { inventoryTypeFixture } from '../../../../../_shared10/ahead1011-fixtures';

describe('InventoryTypesStore', () => {
  it('loads and creates inventory types', () => {
    const api = {
      listInventoryTypes: vi.fn().mockReturnValue(of([inventoryTypeFixture()])),
      createInventoryType: vi.fn().mockReturnValue(of(inventoryTypeFixture())),
      updateInventoryType: vi.fn(),
      deleteInventoryType: vi.fn(),
    };
    TestBed.configureTestingModule({
      providers: [InventoryTypesStore, { provide: CatalogApi, useValue: api }],
    });
    const store = TestBed.inject(InventoryTypesStore) as unknown as {
      load: () => void;
      items: () => unknown[];
      create: (body: { address?: string; name?: string }) => { subscribe: () => void };
    };
    store.load();
    expect(store.items()).toHaveLength(1);
    store.create({ name: 'Лыжи' }).subscribe();
    expect(api.createInventoryType).toHaveBeenCalledWith({ name: 'Лыжи' });
  });
});
