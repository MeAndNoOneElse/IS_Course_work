import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { RepairApi } from '@api/repair.api';
import { SessionService } from '@core/auth/session.service';
import { RepairsStore } from './repairs.store';
import {
  employeeUserFixture,
  managerUserFixture,
  pageFixture,
  repairFixture,
} from '../../../../_shared6/ahead67-fixtures';

describe('RepairsStore', () => {
  let store: RepairsStore;
  let api: { list: ReturnType<typeof vi.fn> };
  let session: { isManager: ReturnType<typeof signal<boolean>>; role: ReturnType<typeof signal>; user: ReturnType<typeof signal> };

  beforeEach(() => {
    api = { list: vi.fn() };
    session = {
      isManager: signal(false),
      role: signal<'CLIENT' | 'EMPLOYEE' | 'MANAGER' | null>('EMPLOYEE'),
      user: signal(employeeUserFixture()),
    };
    TestBed.configureTestingModule({
      providers: [RepairsStore, { provide: RepairApi, useValue: api }, { provide: SessionService, useValue: session }],
    });
    store = TestBed.inject(RepairsStore);
  });

  it('employee strips spotId, manager passes it', () => {
    api.list.mockReturnValue(of(pageFixture([])));
    store.load({ spotId: 1 });
    expect((api.list.mock.calls[0][0] as Record<string, unknown>)['spotId']).toBeUndefined();

    session.isManager.set(true);
    session.role.set('MANAGER');
    session.user.set(managerUserFixture());
    store.load({ spotId: 1 });
    expect(api.list).toHaveBeenLastCalledWith(expect.objectContaining({ spotId: 1 }));
  });

  it('loads items and patchQuery resets page', () => {
    api.list.mockReturnValue(of(pageFixture([repairFixture()], { totalElements: 1 })));
    store.load();
    expect(store.items()).toHaveLength(1);
    store.setPage(2);
    store.patchQuery({ status: 'PENDING' });
    expect(store.query().page).toBe(0);
    expect(store.query().status).toBe('PENDING');
  });

  it('invalidate() makes a later load refetch', () => {
    api.list.mockReturnValue(of(pageFixture([])));
    store.load();
    store.invalidate();
    store.load();
    expect(api.list).toHaveBeenCalledTimes(2);
  });
});
