import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { CatalogApi } from '@api/catalog.api';
import { RepairCentersStore } from './repair-centers.store';
import { repairCenterFixture } from '../../../../../_shared10/ahead1011-fixtures';

describe('RepairCentersStore', () => {
  it('loads and creates repair centers', () => {
    const api = {
      listRepairCenters: vi.fn().mockReturnValue(of([repairCenterFixture()])),
      createRepairCenter: vi.fn().mockReturnValue(of(repairCenterFixture())),
      updateRepairCenter: vi.fn(),
      deleteRepairCenter: vi.fn(),
    };
    TestBed.configureTestingModule({
      providers: [RepairCentersStore, { provide: CatalogApi, useValue: api }],
    });
    const store = TestBed.inject(RepairCentersStore) as unknown as {
      load: () => void;
      items: () => unknown[];
      create: (body: { address?: string; name?: string }) => { subscribe: () => void };
    };
    store.load();
    expect(store.items()).toHaveLength(1);
    store.create({ address: 'R' }).subscribe();
    expect(api.createRepairCenter).toHaveBeenCalledWith({ address: 'R' });
  });
});
