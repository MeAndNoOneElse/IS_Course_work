import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { TransferApi } from '@api/transfer.api';
import { DataInvalidationService } from '@core/services/data-invalidation.service';
import { TransferDetailStore } from './transfer-detail.store';
import { problem409Fixture, transferFixture } from '../../../../_shared8/ahead89-fixtures';

describe('TransferDetailStore', () => {
  let store: TransferDetailStore;
  let api: {
    get: ReturnType<typeof vi.fn>;
    addItems: ReturnType<typeof vi.fn>;
    removeItem: ReturnType<typeof vi.fn>;
    ship: ReturnType<typeof vi.fn>;
    deliver: ReturnType<typeof vi.fn>;
    cancel: ReturnType<typeof vi.fn>;
  };
  let invalidation: { invalidate: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    api = {
      get: vi.fn(),
      addItems: vi.fn(),
      removeItem: vi.fn(),
      ship: vi.fn(),
      deliver: vi.fn(),
      cancel: vi.fn(),
    };
    invalidation = { invalidate: vi.fn() };
    TestBed.configureTestingModule({
      providers: [
        TransferDetailStore,
        { provide: TransferApi, useValue: api },
        { provide: DataInvalidationService, useValue: invalidation },
      ],
    });
    store = TestBed.inject(TransferDetailStore);
  });

  it('load()/refresh() set item/loading/error', () => {
    api.get.mockReturnValue(of(transferFixture()));
    store.load(71);
    expect(store.item()?.id).toBe(71);
    store.refresh(71);
    expect(api.get).toHaveBeenCalledTimes(2);
  });

  it.each([
    ['addItems', (id: number) => store.addItems(id, { inventoryIds: [1] })],
    ['removeItem', (id: number) => store.removeItem(id, 1)],
    ['ship', (id: number) => store.ship(id)],
    ['deliver', (id: number) => store.deliver(id)],
    ['cancel', (id: number) => store.cancel(id)],
  ])('%s updates item and invalidates inventory', (method, run) => {
    const updated = transferFixture({ status: 'IN_TRANSIT' });
    (api[method as keyof typeof api] as ReturnType<typeof vi.fn>).mockReturnValue(of(updated));
    run(71);
    expect(store.item()).toEqual(updated);
    expect(invalidation.invalidate).toHaveBeenCalledWith('inventory');
  });

  it('propagates 409 TRANSFER_INVALID_STATE', () => {
    const problem = problem409Fixture('TRANSFER_INVALID_STATE');
    api.ship.mockReturnValue(throwError(() => problem));
    let error: unknown;
    store.ship(71).subscribe({ error: (value: unknown) => (error = value) });
    expect(error).toBe(problem);
  });
});
