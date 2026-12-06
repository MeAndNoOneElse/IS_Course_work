import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { CatalogApi } from '@api/catalog.api';
import { SpotsStore } from './spots.store';
import { spotFixture } from '../../../../../_shared10/ahead1011-fixtures';

describe('SpotsStore', () => {
  it('loads and creates spots', () => {
    const api = {
      listSpots: vi.fn().mockReturnValue(of([spotFixture()])),
      createSpot: vi.fn().mockReturnValue(of(spotFixture())),
      updateSpot: vi.fn(),
      deleteSpot: vi.fn(),
    };
    TestBed.configureTestingModule({
      providers: [SpotsStore, { provide: CatalogApi, useValue: api }],
    });
    const store = TestBed.inject(SpotsStore) as unknown as {
      load: () => void;
      items: () => unknown[];
      create: (body: { address?: string; name?: string }) => { subscribe: () => void };
    };
    store.load();
    expect(store.items()).toHaveLength(1);
    store.create({ address: 'A' }).subscribe();
    expect(api.createSpot).toHaveBeenCalledWith({ address: 'A' });
  });
});
