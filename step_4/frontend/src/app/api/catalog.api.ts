import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { ApiClient } from '@core/http/api-client';
import type {
  AvailabilityItem,
  InventoryType,
  InventoryTypeRequest,
  RepairCenter,
  RepairCenterRequest,
  Spot,
  SpotRequest,
  StockSummaryItem,
} from '@models/catalog.model';
import type { AvailabilityQuery } from '@models/query.model';

@Injectable({ providedIn: 'root' })
export class CatalogApi {
  private readonly client = inject(ApiClient);

  listSpots(): Observable<Spot[]> {
    return this.client.get<Spot[]>('/spots');
  }

  getSpot(id: number): Observable<Spot> {
    return this.client.get<Spot>(`/spots/${id}`);
  }

  createSpot(body: SpotRequest): Observable<Spot> {
    return this.client.post<Spot>('/spots', body);
  }

  updateSpot(id: number, body: SpotRequest): Observable<Spot> {
    return this.client.patch<Spot>(`/spots/${id}`, body);
  }

  deleteSpot(id: number): Observable<void> {
    return this.client.delete<void>(`/spots/${id}`);
  }

  listInventoryTypes(): Observable<InventoryType[]> {
    return this.client.get<InventoryType[]>('/inventory-types');
  }

  createInventoryType(body: InventoryTypeRequest): Observable<InventoryType> {
    return this.client.post<InventoryType>('/inventory-types', body);
  }

  updateInventoryType(id: number, body: InventoryTypeRequest): Observable<InventoryType> {
    return this.client.patch<InventoryType>(`/inventory-types/${id}`, body);
  }

  deleteInventoryType(id: number): Observable<void> {
    return this.client.delete<void>(`/inventory-types/${id}`);
  }

  listRepairCenters(): Observable<RepairCenter[]> {
    return this.client.get<RepairCenter[]>('/repair-centers');
  }

  createRepairCenter(body: RepairCenterRequest): Observable<RepairCenter> {
    return this.client.post<RepairCenter>('/repair-centers', body);
  }

  updateRepairCenter(id: number, body: RepairCenterRequest): Observable<RepairCenter> {
    return this.client.patch<RepairCenter>(`/repair-centers/${id}`, body);
  }

  deleteRepairCenter(id: number): Observable<void> {
    return this.client.delete<void>(`/repair-centers/${id}`);
  }

  getStockSummary(spotId?: number): Observable<StockSummaryItem[]> {
    return this.client.get<StockSummaryItem[]>('/stock-summary', { spotId });
  }

  getAvailability(spotId: number, query: AvailabilityQuery): Observable<AvailabilityItem[]> {
    return this.client.get<AvailabilityItem[]>(`/spots/${spotId}/availability`, {
      typeId: query.typeId,
      size: query.size,
      start: query.start,
      end: query.end,
    });
  }

  getSizes(spotId: number, typeId: number): Observable<number[]> {
    return this.client.get<number[]>(`/spots/${spotId}/sizes`, { typeId });
  }
}
