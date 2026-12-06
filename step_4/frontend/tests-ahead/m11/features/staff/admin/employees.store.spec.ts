import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { EmployeeApi } from '@api/employee.api';
import { EmployeesStore } from './employees.store';
import {
  employeeFixture,
  pageFixture,
  problem409Fixture,
} from '../../../../_shared10/ahead1011-fixtures';

describe('EmployeesStore', () => {
  let store: EmployeesStore;
  let api: any;

  beforeEach(() => {
    api = {
      list: vi.fn(),
      get: vi.fn(),
      create: vi.fn(),
      update: vi.fn(),
      delete: vi.fn(),
      resetPassword: vi.fn(),
    };
    TestBed.configureTestingModule({
      providers: [EmployeesStore, { provide: EmployeeApi, useValue: api }],
    });
    store = TestBed.inject(EmployeesStore);
  });

  it('loads with query/page and patchQuery resets page', () => {
    api.list.mockReturnValue(of(pageFixture([employeeFixture()], { totalElements: 1 })));
    store.load({ position: 'CASHIER' });
    expect(store.items()).toHaveLength(1);
    store.setPage(2);
    store.patchQuery({ search: 'Пётр' });
    expect(store.query().page).toBe(0);
    expect(store.query().search).toBe('Пётр');
  });

  it('CRUD methods delegate to the API', () => {
    api.create.mockReturnValue(of(employeeFixture()));
    api.update.mockReturnValue(of(employeeFixture()));
    api.delete.mockReturnValue(of(void 0));
    api.resetPassword.mockReturnValue(of(void 0));

    store.create({ name: 'A', email: 'a@b.ru', password: 'Password1!', position: 'CASHIER', spotId: 1 }).subscribe();
    store.update(2, { position: 'TECHNICIAN' }).subscribe();
    store.remove(2).subscribe();
    store.resetPassword(2, { newPassword: 'NewPassword1!' }).subscribe();

    expect(api.create).toHaveBeenCalled();
    expect(api.update).toHaveBeenCalledWith(2, { position: 'TECHNICIAN' });
    expect(api.delete).toHaveBeenCalledWith(2);
    expect(api.resetPassword).toHaveBeenCalledWith(2, { newPassword: 'NewPassword1!' });
  });

  it('propagates EMAIL_TAKEN and ENTITY_IN_USE', () => {
    const emailTaken = problem409Fixture('EMAIL_TAKEN');
    api.create.mockReturnValue(throwError(() => emailTaken));
    let error: unknown;
    store.create({ name: 'A', email: 'a@b.ru', password: 'Password1!', position: 'CASHIER', spotId: 1 }).subscribe({ error: (value: unknown) => (error = value) });
    expect(error).toBe(emailTaken);

    const inUse = problem409Fixture('ENTITY_IN_USE');
    api.delete.mockReturnValue(throwError(() => inUse));
    store.remove(2).subscribe({ error: (value: unknown) => (error = value) });
    expect(error).toBe(inUse);
  });
});
