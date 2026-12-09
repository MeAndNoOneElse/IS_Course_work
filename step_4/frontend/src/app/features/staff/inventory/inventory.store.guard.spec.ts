import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { InventoryApi } from '@api/inventory.api';
import { SessionService } from '@core/auth/session.service';
import type { Page } from '@models/api.model';
import type { InventoryItem } from '@models/inventory.model';
import type { User } from '@models/auth.model';
import type { Role } from '@models/enums';
import { managerUserFixture, employeeUserFixture } from '../../../../testing/fixtures';
import { InventoryStore } from './inventory.store';

function pageFixture(): Page<InventoryItem> {
  return { content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 };
}

// Guard: фильтр точек у менеджера (fixes #20) — «Все точки» не подменяется точкой сотрудника.
describe('InventoryStore spot filter (guard)', () => {
  function sessionMock(isManager: boolean): {
    isManager: ReturnType<typeof signal<boolean>>;
    role: ReturnType<typeof signal<Role | null>>;
    user: ReturnType<typeof signal<User>>;
    isStaff: ReturnType<typeof signal<boolean>>;
    isAuthenticated: ReturnType<typeof signal<boolean>>;
  } {
    const user = isManager ? managerUserFixture() : employeeUserFixture();
    return {
      isManager: signal(isManager),
      role: signal<Role | null>(isManager ? 'MANAGER' : 'EMPLOYEE'),
      user: signal<User>(user),
      isStaff: signal(true),
      isAuthenticated: signal(true),
    };
  }

  function create(isManager: boolean): {
    store: InventoryStore;
    api: { list: ReturnType<typeof vi.fn> };
  } {
    const api = { list: vi.fn().mockReturnValue(of(pageFixture())) };
    TestBed.configureTestingModule({
      providers: [
        InventoryStore,
        { provide: InventoryApi, useValue: api },
        { provide: SessionService, useValue: sessionMock(isManager) },
      ],
    });
    return { store: TestBed.inject(InventoryStore), api };
  }

  it('sends NO spotId for a MANAGER when "Все точки" is selected', () => {
    const { store, api } = create(true);

    store.patchQuery({ spotId: undefined });
    store.load();

    const query = api.list.mock.calls[0][0] as Record<string, unknown>;
    expect(query['spotId']).toBeUndefined();
  });

  it('passes the exact manager spot when a spot is selected', () => {
    const { store, api } = create(true);

    store.patchQuery({ spotId: 2 });
    store.load();

    const query = api.list.mock.calls[0][0] as Record<string, unknown>;
    expect(query['spotId']).toBe(2);
  });

  it('never sends spotId for an EMPLOYEE, even when a filter is present', () => {
    const { store, api } = create(false);

    store.patchQuery({ spotId: 1 });
    store.load();

    const query = api.list.mock.calls[0][0] as Record<string, unknown>;
    expect(query['spotId']).toBeUndefined();
  });
});
