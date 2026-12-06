import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { ApiClient } from '@core/http/api-client';
import type { Page } from '@models/api.model';
import type { RepairQuery } from '@models/query.model';
import type { RepairRequest, RepairUpdateRequest } from '@models/repair.model';

@Injectable({ providedIn: 'root' })
export class RepairApi {
  private readonly client = inject(ApiClient);

  list(query: RepairQuery): Observable<Page<RepairRequest>> {
    return this.client.get<Page<RepairRequest>>('/repair-requests', {
      page: query.page,
      size: query.size,
      status: query.status,
      spotId: query.spotId,
    });
  }

  get(id: number): Observable<RepairRequest> {
    return this.client.get<RepairRequest>(`/repair-requests/${id}`);
  }

  update(id: number, body: RepairUpdateRequest): Observable<RepairRequest> {
    return this.client.patch<RepairRequest>(`/repair-requests/${id}`, body);
  }

  complete(id: number): Observable<RepairRequest> {
    return this.client.post<RepairRequest>(`/repair-requests/${id}/complete`);
  }
}
