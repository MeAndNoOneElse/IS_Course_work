import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { ApiClient } from '@core/http/api-client';
import type { Page } from '@models/api.model';
import type { Rent, RentCreateRequest, ReturnRequest, ReturnResponse } from '@models/rent.model';
import type { MyRentQuery, RentQuery } from '@models/query.model';

@Injectable({ providedIn: 'root' })
export class RentApi {
  private readonly client = inject(ApiClient);

  issue(body: RentCreateRequest): Observable<Rent> {
    return this.client.post<Rent>('/rents', body);
  }

  list(query: RentQuery): Observable<Page<Rent>> {
    return this.client.get<Page<Rent>>('/rents', {
      page: query.page,
      size: query.size,
      spotId: query.spotId,
      state: query.state,
      clientLike: query.clientLike,
    });
  }

  listMine(query: MyRentQuery): Observable<Page<Rent>> {
    return this.client.get<Page<Rent>>('/rents/my', {
      page: query.page,
      size: query.size,
      state: query.state,
    });
  }

  get(id: number): Observable<Rent> {
    return this.client.get<Rent>(`/rents/${id}`);
  }

  returnRent(id: number, body: ReturnRequest): Observable<ReturnResponse> {
    return this.client.post<ReturnResponse>(`/rents/${id}/return`, body);
  }
}
