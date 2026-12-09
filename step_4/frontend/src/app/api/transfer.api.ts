import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { ApiClient } from '@core/http/api-client';
import type { Page } from '@models/api.model';
import type { TransferQuery } from '@models/query.model';
import type {
  Transfer,
  TransferCreateRequest,
  TransferItemsRequest,
} from '@models/transfer.model';

@Injectable({ providedIn: 'root' })
export class TransferApi {
  private readonly client = inject(ApiClient);

  list(query: TransferQuery): Observable<Page<Transfer>> {
    return this.client.get<Page<Transfer>>('/transfers', {
      page: query.page,
      size: query.size,
      status: query.status,
      senderSpotId: query.senderSpotId,
      recipientSpotId: query.recipientSpotId,
    });
  }

  create(body: TransferCreateRequest): Observable<Transfer> {
    return this.client.post<Transfer>('/transfers', body);
  }

  get(id: number): Observable<Transfer> {
    return this.client.get<Transfer>(`/transfers/${id}`);
  }

  addItems(id: number, body: TransferItemsRequest): Observable<Transfer> {
    return this.client.post<Transfer>(`/transfers/${id}/inventory`, body);
  }

  removeItem(id: number, inventoryId: number): Observable<Transfer> {
    return this.client.delete<Transfer>(`/transfers/${id}/inventory/${inventoryId}`);
  }

  ship(id: number): Observable<Transfer> {
    return this.client.post<Transfer>(`/transfers/${id}/ship`);
  }

  deliver(id: number): Observable<Transfer> {
    return this.client.post<Transfer>(`/transfers/${id}/deliver`);
  }

  cancel(id: number): Observable<Transfer> {
    return this.client.post<Transfer>(`/transfers/${id}/cancel`);
  }
}
