import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { TransferApi } from '@api/transfer.api';
import { SessionService } from '@core/auth/session.service';
import { TransfersStore } from './transfers.store';
import {
  employeeUserFixture,
  managerUserFixture,
  pageFixture,
  transferFixture,
} from '../../../../_shared8/ahead89-fixtures';

describe('TransfersStore', () => {
  let store: TransfersStore;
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
      providers: [TransfersStore, { provide: TransferApi, useValue: api }, { provide: SessionService, useValue: session }],
    });
    store = TestBed.inject(TransfersStore);
  });

  it('employee strips sender/recipient spot filters, manager passes them', () => {
    api.list.mockReturnValue(of(pageFixture([])));
    store.load({ senderSpotId: 1, recipientSpotId: 2 });
    let query = api.list.mock.calls[0][0] as Record<string, unknown>;
    expect(query['senderSpotId']).toBeUndefined();
    expect(query['recipientSpotId']).toBeUndefined();

    session.isManager.set(true);
    session.role.set('MANAGER');
    session.user.set(managerUserFixture());
    store.load({ senderSpotId: 1, recipientSpotId: 2 });
    query = api.list.mock.calls[1][0] as Record<string, unknown>;
    expect(query['senderSpotId']).toBe(1);
    expect(query['recipientSpotId']).toBe(2);
  });

  it('loads items and patchQuery resets page', () => {
    api.list.mockReturnValue(of(pageFixture([transferFixture()], { totalElements: 1 })));
    store.load();
    expect(store.items()).toHaveLength(1);
    store.setPage(2);
    store.patchQuery({ status: 'CREATED' });
    expect(store.query().page).toBe(0);
    expect(store.query().status).toBe('CREATED');
  });

  it('invalidate() makes a later load refetch', () => {
    api.list.mockReturnValue(of(pageFixture([])));
    store.load();
    store.invalidate();
    store.load();
    expect(api.list).toHaveBeenCalledTimes(2);
  });
});
