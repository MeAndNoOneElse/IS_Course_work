import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { InventoryApi } from '@api/inventory.api';
import { SessionService } from '@core/auth/session.service';
import { InventoryStore } from './inventory.store';
import {
  employeeUserFixture,
  inventoryFixture,
  managerUserFixture,
  pageFixture,
} from '../../../../_shared6/ahead67-fixtures';

function mocks() {
  return {
    api: { list: vi.fn(), get: vi.fn(), history: vi.fn() },
    session: {
      isManager: signal(false),
      role: signal<'CLIENT' | 'EMPLOYEE' | 'MANAGER' | null>('EMPLOYEE'),
      user: signal(employeeUserFixture()),
      isStaff: signal(true),
      isAuthenticated: signal(true),
    },
  };
}

describe('InventoryStore', () => {
  let store: InventoryStore;
  let m: ReturnType<typeof mocks>;

  beforeEach(() => {
    m = mocks();
    TestBed.configureTestingModule({
      providers: [
        InventoryStore,
        { provide: InventoryApi, useValue: m.api },
        { provide: SessionService, useValue: m.session },
      ],
    });
    store = TestBed.inject(InventoryStore);
  });

  it('loads items/total/loading/error/query', () => {
    m.api.list.mockReturnValue(of(pageFixture([inventoryFixture()], { totalElements: 1 })));
    store.load();
    expect(m.api.list).toHaveBeenCalledWith({ page: 0, size: 20 });
    expect(store.items()).toHaveLength(1);
    expect(store.total()).toBe(1);
    expect(store.error()).toBeNull();
  });

  it('employee strips spotId, manager passes it', () => {
    m.api.list.mockReturnValue(of(pageFixture([])));
    store.load({ spotId: 1 });
    expect((m.api.list.mock.calls[0][0] as Record<string, unknown>)['spotId']).toBeUndefined();

    m.session.isManager.set(true);
    m.session.role.set('MANAGER');
    m.session.user.set(managerUserFixture());
    store.load({ spotId: 1 });
    expect(m.api.list).toHaveBeenLastCalledWith(expect.objectContaining({ spotId: 1 }));
  });

  it('patchQuery resets page=0 and reload/setPage/setSize use the query', () => {
    store.setPage(2);
    store.patchQuery({ state: 'NEEDS_REPAIR' });
    expect(store.query().page).toBe(0);
    expect(store.query().state).toBe('NEEDS_REPAIR');

    m.api.list.mockReturnValue(of(pageFixture([])));
    store.setSize(50);
    store.reload();
    expect(m.api.list).toHaveBeenCalledWith(expect.objectContaining({ size: 50 }));
  });

  it('passes only whitelisted sort values', () => {
    m.api.list.mockReturnValue(of(pageFixture([])));
    store.patchQuery({ sort: 'wearPercent,desc' });
    store.reload();
    expect((m.api.list.mock.calls[0][0] as Record<string, unknown>)['sort']).toBe(
      'wearPercent,desc',
    );

    store.patchQuery({ sort: 'typeName,asc' });
    store.reload();
    expect((m.api.list.mock.calls[1][0] as Record<string, unknown>)['sort']).toBeUndefined();
  });

  it('invalidate() makes a later load refetch', () => {
    m.api.list.mockReturnValue(of(pageFixture([])));
    store.load();
    store.invalidate();
    store.load();
    expect(m.api.list).toHaveBeenCalledTimes(2);
  });
});
