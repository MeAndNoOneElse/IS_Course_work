import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { RepairApi } from '@api/repair.api';
import { DataInvalidationService } from '@core/services/data-invalidation.service';
import { RepairDetailStore } from './repair-detail.store';
import { problem409Fixture, repairFixture } from '../../../../_shared6/ahead67-fixtures';

describe('RepairDetailStore', () => {
  let store: RepairDetailStore;
  let api: { get: ReturnType<typeof vi.fn>; update: ReturnType<typeof vi.fn>; complete: ReturnType<typeof vi.fn> };
  let invalidation: { invalidate: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    api = { get: vi.fn(), update: vi.fn(), complete: vi.fn() };
    invalidation = { invalidate: vi.fn() };
    TestBed.configureTestingModule({
      providers: [
        RepairDetailStore,
        { provide: RepairApi, useValue: api },
        { provide: DataInvalidationService, useValue: invalidation },
      ],
    });
    store = TestBed.inject(RepairDetailStore);
  });

  it('load() sets item/loading/error', () => {
    api.get.mockReturnValue(of(repairFixture()));
    store.load(61);
    expect(store.item()?.id).toBe(61);
    expect(store.loading()).toBe(false);
    expect(store.error()).toBeNull();
  });

  it('update() updates item and invalidates repairs/inventory', () => {
    const updated = repairFixture({ status: 'IN_PROGRESS' });
    api.update.mockReturnValue(of(updated));
    store.update(61, { status: 'IN_PROGRESS' }).subscribe();
    expect(store.item()).toEqual(updated);
    expect(invalidation.invalidate).toHaveBeenCalledWith('repairs', 'inventory');
  });

  it('complete() updates item and invalidates repairs/inventory', () => {
    const completed = repairFixture({ status: 'COMPLETED' });
    api.complete.mockReturnValue(of(completed));
    store.complete(61).subscribe();
    expect(store.item()).toEqual(completed);
    expect(invalidation.invalidate).toHaveBeenCalledWith('repairs', 'inventory');
  });

  it('propagates 409 REPAIR_INVALID_STATE', () => {
    const problem = problem409Fixture('REPAIR_INVALID_STATE');
    api.complete.mockReturnValue(throwError(() => problem));
    let error: unknown;
    store.complete(61).subscribe({ error: (value: unknown) => (error = value) });
    expect(error).toBe(problem);
  });

  it('refresh() reloads the item', () => {
    api.get.mockReturnValue(of(repairFixture()));
    store.load(61);
    store.refresh(61);
    expect(api.get).toHaveBeenCalledTimes(2);
  });
});
