import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { ApiClient } from '@core/http/api-client';
import type {
  Employee,
  EmployeeCreateRequest,
  EmployeeUpdateRequest,
  ResetPasswordRequest,
} from '@models/employee.model';
import type { Page } from '@models/api.model';
import type { EmployeeQuery } from '@models/query.model';

@Injectable({ providedIn: 'root' })
export class EmployeeApi {
  private readonly client = inject(ApiClient);

  list(query: EmployeeQuery): Observable<Page<Employee>> {
    return this.client.get<Page<Employee>>('/employees', {
      page: query.page,
      size: query.size,
      position: query.position,
      spotId: query.spotId,
      search: query.search,
    });
  }

  get(id: number): Observable<Employee> {
    return this.client.get<Employee>(`/employees/${id}`);
  }

  create(body: EmployeeCreateRequest): Observable<Employee> {
    return this.client.post<Employee>('/employees', body);
  }

  update(id: number, body: EmployeeUpdateRequest): Observable<Employee> {
    return this.client.patch<Employee>(`/employees/${id}`, body);
  }

  delete(id: number): Observable<void> {
    return this.client.delete<void>(`/employees/${id}`);
  }

  resetPassword(id: number, body: ResetPasswordRequest): Observable<void> {
    return this.client.post<void>(`/employees/${id}/reset-password`, body);
  }
}
