import { inject, Injectable } from '@angular/core';
import { tap } from 'rxjs';
import type { Observable } from 'rxjs';

import { EmployeeApi } from '@api/employee.api';
import type { Employee } from '@models/employee.model';
import type {
  EmployeeCreateRequest,
  EmployeeUpdateRequest,
  ResetPasswordRequest,
} from '@models/employee.model';
import type { EmployeeQuery } from '@models/query.model';
import { createPagedListState } from '@core/state/list-state';

/** Справочник сотрудников (FR-UI-ADM-01..05). */
@Injectable({ providedIn: 'root' })
export class EmployeesStore {
  private readonly api = inject(EmployeeApi);

  private readonly state = createPagedListState<Employee, EmployeeQuery>(
    // sort не отправляется (белый список полей не зафиксирован в контракте).
    (query) => this.api.list(query),
    { page: 0, size: 20 },
  );

  readonly items = this.state.items;
  readonly total = this.state.total;
  readonly loading = this.state.loading;
  readonly error = this.state.error;
  readonly query = this.state.query;

  load(patch?: Partial<EmployeeQuery>): void {
    this.state.load(patch);
  }

  reload(): void {
    this.state.load();
  }

  setPage(page: number): void {
    this.state.setPage(page);
  }

  setSize(size: 10 | 20 | 50): void {
    this.state.setSize(size);
  }

  patchQuery(patch: Partial<EmployeeQuery>): void {
    this.state.patchQuery(patch);
  }

  invalidate(): void {
    this.state.load();
  }

  create(body: EmployeeCreateRequest): Observable<Employee> {
    return this.api.create(body).pipe(tap(() => this.state.load()));
  }

  update(id: number, body: EmployeeUpdateRequest): Observable<Employee> {
    return this.api.update(id, body).pipe(tap(() => this.state.load()));
  }

  remove(id: number): Observable<void> {
    return this.api.delete(id).pipe(tap(() => this.state.load()));
  }

  resetPassword(id: number, body: ResetPasswordRequest): Observable<void> {
    return this.api.resetPassword(id, body);
  }
}
