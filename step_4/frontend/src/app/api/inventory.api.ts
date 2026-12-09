import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { ApiClient } from '@core/http/api-client';
import type { Page } from '@models/api.model';
import type {
  AttentionItem,
  DamageRequest,
  HistoryEntry,
  InventoryItem,
  PricingRequest,
  PurchaseRequest,
  PurchaseResponse,
  WriteOffRequest,
} from '@models/inventory.model';
import type { InventoryQuery } from '@models/query.model';
import type { RepairRecommendation, RepairRequest } from '@models/repair.model';

@Injectable({ providedIn: 'root' })
export class InventoryApi {
  private readonly client = inject(ApiClient);

  list(query: InventoryQuery): Observable<Page<InventoryItem>> {
    return this.client.get<Page<InventoryItem>>('/inventory', {
      page: query.page,
      size: query.size,
      sort: query.sort,
      spotId: query.spotId,
      typeId: query.typeId,
      itemSize: query.itemSize,
      state: query.state,
      condition: query.condition,
      search: query.search,
    });
  }

  get(id: number): Observable<InventoryItem> {
    return this.client.get<InventoryItem>(`/inventory/${id}`);
  }

  history(id: number): Observable<HistoryEntry[]> {
    return this.client.get<HistoryEntry[]>(`/inventory/${id}/history`);
  }

  purchase(body: PurchaseRequest): Observable<PurchaseResponse> {
    return this.client.post<PurchaseResponse>('/inventory/purchases', body);
  }

  writeOff(id: number, body: WriteOffRequest): Observable<void> {
    return this.client.post<void>(`/inventory/${id}/write-off`, body);
  }

  setPricing(id: number, body: PricingRequest): Observable<void> {
    return this.client.put<void>(`/inventory/${id}/pricing`, body);
  }

  reportDamage(id: number, body: DamageRequest): Observable<RepairRequest> {
    return this.client.post<RepairRequest>(`/inventory/${id}/damage`, body);
  }

  repairRecommendation(id: number): Observable<RepairRecommendation> {
    return this.client.get<RepairRecommendation>(`/inventory/${id}/repair-recommendation`);
  }

  attention(spotId?: number): Observable<AttentionItem[]> {
    return this.client.get<AttentionItem[]>('/inventory/attention', { spotId });
  }
}
