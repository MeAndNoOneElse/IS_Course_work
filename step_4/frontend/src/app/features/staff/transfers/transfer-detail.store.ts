import { inject, Injectable, signal } from '@angular/core';
import { finalize, tap } from 'rxjs';
import { map } from 'rxjs/operators';
import type { Observable } from 'rxjs';

import { InventoryApi } from '@api/inventory.api';
import { TransferApi } from '@api/transfer.api';import type { ApiProblem } from '@models/api.model';
import type { Transfer, TransferCreateRequest, TransferItemsRequest } from '@models/transfer.model';
import type { InventoryItem } from '@models/inventory.model';
import { DataInvalidationService } from '@core/services/data-invalidation.service';
import { toApiProblem } from '@features/public/api-problem.util';

/** Карточка перевозки (FR-UI-TRF-02..08): состав и действия по статусу. */
@Injectable({ providedIn: 'root' })
export class TransferDetailStore {
  readonly item = signal<Transfer | null>(null);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);

  private readonly api = inject(TransferApi);
  private readonly inventoryApi = inject(InventoryApi);
  private readonly invalidation = inject(DataInvalidationService);

  load(id: number): void {
    this.loading.set(true);
    this.error.set(null);
    this.api
      .get(id)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (transfer) => this.item.set(transfer),
        error: (error: unknown) => this.error.set(toApiProblem(error)),
      });
  }

  refresh(id: number): void {
    this.load(id);
  }

  /** Доступные предметы точки-отправителя для диалога упаковки. */
  loadCandidates(spotId: number): Observable<InventoryItem[]> {
    return this.inventoryApi
      .list({ page: 0, size: 100, spotId, state: 'AVAILABLE' })
      .pipe(map((page) => page.content));
  }

  addItems(id: number, body: TransferItemsRequest): Observable<Transfer> {
    return this.api.addItems(id, body).pipe(tap(() => this.invalidation.invalidate('inventory')));
  }

  removeItem(id: number, inventoryId: number): Observable<Transfer> {
    return this.api.removeItem(id, inventoryId).pipe(
      tap(() => this.invalidation.invalidate('inventory')),
    );
  }

  ship(id: number): Observable<Transfer> {
    return this.api.ship(id);
  }

  deliver(id: number): Observable<Transfer> {
    return this.api.deliver(id);
  }

  cancel(id: number): Observable<Transfer> {
    return this.api.cancel(id);
  }

  create(body: TransferCreateRequest): Observable<Transfer> {
    return this.api.create(body);
  }
}
