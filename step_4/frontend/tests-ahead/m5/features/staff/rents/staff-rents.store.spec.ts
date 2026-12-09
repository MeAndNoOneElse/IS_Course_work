import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom, of, throwError } from 'rxjs';

import { RentApi } from '@api/rent.api';
import { SessionService } from '@core/auth/session.service';
import { DataInvalidationService } from '@core/services/data-invalidation.service';
import { StaffRentsStore } from './staff-rents.store';
import {
  employeeUserFixture,
  managerUserFixture,
  pageFixture,
  problem409Fixture,
  rentFixture,
  returnResponseFixture,
} from '../../../../_shared4/ahead45-fixtures';

function mocks() {
  return {
    rents: {
      list: vi.fn(),
      listMine: vi.fn(),
      get: vi.fn(),
      issue: vi.fn(),
      returnRent: vi.fn(),
    },
    invalidation: { invalidate: vi.fn(), version: vi.fn() },
    session: {
      isManager: signal(false),
      role: signal<'CLIENT' | 'EMPLOYEE' | 'MANAGER' | null>('EMPLOYEE'),
      user: signal(employeeUserFixture()),
      isStaff: signal(true),
      isAuthenticated: signal(true),
    },
  };
}

// Covers PLAYBOOK §8 M5 StaffRentsStore contract, Module M5.
describe('StaffRentsStore', () => {
  let store: StaffRentsStore;
  let m: ReturnType<typeof mocks>;

  beforeEach(() => {
    m = mocks();
    TestBed.configureTestingModule({
      providers: [
        StaffRentsStore,
        { provide: RentApi, useValue: m.rents },
        { provide: DataInvalidationService, useValue: m.invalidation },
        { provide: SessionService, useValue: m.session },
      ],
    });
    store = TestBed.inject(StaffRentsStore);
  });

  it('strips spotId for EMPLOYEE and passes it for MANAGER', () => {
    m.rents.list.mockReturnValue(of(pageFixture([])));

    store.load({ spotId: 1 });
    let query = m.rents.list.mock.calls[0][0] as Record<string, unknown>;
    expect(query['spotId']).toBeUndefined();

    m.session.isManager.set(true);
    m.session.role.set('MANAGER');
    m.session.user.set(managerUserFixture());
    store.load({ spotId: 1 });
    query = m.rents.list.mock.calls[1][0] as Record<string, unknown>;
    expect(query['spotId']).toBe(1);
  });

  it('patchQuery resets page=0', () => {
    store.setPage(3);
    store.patchQuery({ state: 'OVERDUE' });
    expect(store.query().page).toBe(0);
    expect(store.query().state).toBe('OVERDUE');
  });

  it('returnRent POSTs, returns ReturnResponse, and invalidates rents/inventory', async () => {
    const response = returnResponseFixture();
    m.rents.returnRent.mockReturnValue(of(response));

    const result = await firstValueFrom(store.returnRent(51, { damaged: false }));

    expect(m.rents.returnRent).toHaveBeenCalledWith(51, { damaged: false });
    expect(m.invalidation.invalidate).toHaveBeenCalledWith('rents', 'inventory');
    expect(result).toEqual(response);
  });

  it('returnRent propagates 409 RENT_ALREADY_CLOSED', async () => {
    const problem = problem409Fixture('RENT_ALREADY_CLOSED');
    m.rents.returnRent.mockReturnValue(throwError(() => problem));

    await expect(
      firstValueFrom(store.returnRent(51, { damaged: false })),
    ).rejects.toBe(problem);
    expect(m.invalidation.invalidate).not.toHaveBeenCalled();
  });

  it('invalidate() makes a later load refetch', () => {
    m.rents.list.mockReturnValue(of(pageFixture([rentFixture()])));
    store.load();
    store.invalidate();
    store.load();
    expect(m.rents.list).toHaveBeenCalledTimes(2);
  });
});
