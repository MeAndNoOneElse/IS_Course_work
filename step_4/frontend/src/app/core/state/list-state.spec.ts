import type { Mock } from 'vitest';
import { Observable, of, Subject, throwError } from 'rxjs';

import type { Page } from '@models/api.model';
import type { InventoryItem } from '@models/inventory.model';
import type { InventoryQuery } from '@models/query.model';
import { createPagedListState, type PagedListState } from './list-state';
import { inventoryFixture, pageFixture, problemFixture } from '../../../testing/fixtures';

// Covers PLAYBOOK §5.4 (createPagedListState), Module M1.
describe('createPagedListState', () => {
  let loader: Mock<(query: InventoryQuery) => Observable<Page<InventoryItem>>>;
  let state: PagedListState<InventoryItem, InventoryQuery>;

  beforeEach(() => {
    loader = vi.fn((_query: InventoryQuery) => of(pageFixture<InventoryItem>([])));
    state = createPagedListState<InventoryItem, InventoryQuery>(loader, { page: 0, size: 20 });
  });

  it('starts with empty, non-loading, error-free state and the initial query', () => {
    expect(state.items()).toEqual([]);
    expect(state.total()).toBe(0);
    expect(state.loading()).toBe(false);
    expect(state.error()).toBeNull();
    expect(state.query()).toEqual({ page: 0, size: 20 });
  });

  it('load() sets loading, then fills items/total and clears loading', () => {
    const subject = new Subject<Page<InventoryItem>>();
    loader.mockReturnValue(subject.asObservable());

    state.load();

    expect(state.loading()).toBe(true);
    expect(loader).toHaveBeenCalledWith({ page: 0, size: 20 });

    subject.next(
      pageFixture<InventoryItem>([inventoryFixture()], { totalElements: 57, totalPages: 3 }),
    );
    subject.complete();

    expect(state.loading()).toBe(false);
    expect(state.items()).toHaveLength(1);
    expect(state.total()).toBe(57);
    expect(state.error()).toBeNull();
  });

  it('ignores stale responses from an earlier load', () => {
    const first = new Subject<Page<InventoryItem>>();
    const second = new Subject<Page<InventoryItem>>();
    loader.mockReturnValueOnce(first.asObservable()).mockReturnValueOnce(second.asObservable());

    state.load();
    state.load();

    second.next(pageFixture<InventoryItem>([inventoryFixture({ id: 2 })]));
    second.complete();
    first.next(pageFixture<InventoryItem>([inventoryFixture({ id: 1 })]));
    first.complete();

    expect(state.items()).toHaveLength(1);
    expect(state.items()[0].id).toBe(2);
  });

  it('sets error and clears loading when the loader fails', () => {
    const problem = problemFixture({ status: 500, code: 'INTERNAL_ERROR' });
    loader.mockReturnValue(throwError(() => problem));

    state.load();

    expect(state.error()).toBe(problem);
    expect(state.loading()).toBe(false);
    expect(state.items()).toEqual([]);
  });

  it('patchQuery() merges the patch and resets page to 0', () => {
    state.setPage(3);
    expect(state.query().page).toBe(3);

    state.patchQuery({ state: 'AVAILABLE' });

    expect(state.query().page).toBe(0);
    expect(state.query().state).toBe('AVAILABLE');
  });

  it('setPage() updates page without resetting other query fields', () => {
    state.patchQuery({ state: 'RENTED' });
    state.setPage(2);

    expect(state.query().page).toBe(2);
    expect(state.query().state).toBe('RENTED');
  });

  it('setSize() updates the page size', () => {
    state.setSize(50);

    expect(state.query().size).toBe(50);
  });

  it('reload() reuses the current query', () => {
    state.patchQuery({ condition: 'WORN' });
    loader.mockClear();

    state.reload();

    expect(loader).toHaveBeenCalledWith({ page: 0, size: 20, condition: 'WORN' });
  });

  it('load(patch) sends the merged query to the loader', () => {
    state.load({ state: 'NEEDS_REPAIR' });

    expect(loader).toHaveBeenCalledWith({ page: 0, size: 20, state: 'NEEDS_REPAIR' });
    expect(state.query().state).toBe('NEEDS_REPAIR');
  });
});
