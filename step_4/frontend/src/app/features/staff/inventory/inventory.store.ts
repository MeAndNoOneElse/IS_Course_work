import { inject, Injectable } from '@angular/core';

import { InventoryApi } from '@api/inventory.api';
import type { InventoryItem } from '@models/inventory.model';
import type { InventoryQuery } from '@models/query.model';
import { createPagedListState } from '@core/state/list-state';
import { SessionService } from '@core/auth/session.service';

/** Разрешённые поля серверной сортировки (§10.3 Requirements). */
export const INVENTORY_SORT_FIELDS = ['id', 'size', 'state', 'condition', 'wearPercent'] as const;

/**
 * Служебный список инвентаря (FR-UI-INV-01, `GET /inventory`).
 * Для `EMPLOYEE` `spotId` вырезается; `sort` отправляется только из белого списка.
 */
@Injectable({ providedIn: 'root' })
export class InventoryStore {
  private readonly api = inject(InventoryApi);
  private readonly session = inject(SessionService);

  private readonly state = createPagedListState<InventoryItem, InventoryQuery>(
    (query) => this.api.list(this.normalize(query)),
    { page: 0, size: 20 },
  );

  readonly items = this.state.items;
  readonly total = this.state.total;
  readonly loading = this.state.loading;
  readonly error = this.state.error;
  readonly query = this.state.query;

  load(patch?: Partial<InventoryQuery>): void {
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

  patchQuery(patch: Partial<InventoryQuery>): void {
    this.state.patchQuery({ ...patch, sort: this.normalizeSort(patch.sort) });
  }

  invalidate(): void {
    this.state.load();
  }

  private normalize(query: InventoryQuery): InventoryQuery {
    return { ...query, spotId: this.resolveSpotId(query.spotId) };
  }

  private normalizeSort(sort?: string): string | undefined {
    if (!sort) {
      return undefined;
    }
    const [field, order = 'asc'] = sort.split(',');
    const allowed = INVENTORY_SORT_FIELDS.some((candidate) => candidate === field);
    return allowed && (order === 'asc' || order === 'desc') ? `${field},${order}` : undefined;
  }

  private resolveSpotId(value: number | undefined): number | undefined {
    // fixes #20: «Все точки» у менеджера (undefined) не подменяется его точкой.
    return this.session.isManager() ? value : undefined;
  }
}
