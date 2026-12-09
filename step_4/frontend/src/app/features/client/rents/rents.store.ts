import { inject, Injectable } from '@angular/core';

import { RentApi } from '@api/rent.api';
import type { Rent } from '@models/rent.model';
import type { MyRentQuery } from '@models/query.model';
import { createPagedListState } from '@core/state/list-state';

/**
 * Client-side store for `GET /rents/my` (FR-UI-CRNT-01). Мутаций нет —
 * возврат инвентаря выполняет сотрудник.
 */
@Injectable({ providedIn: 'root' })
export class RentsStore {
  private readonly api = inject(RentApi);

  private readonly state = createPagedListState<Rent, MyRentQuery>(
    (query) => this.api.listMine(query),
    { page: 0, size: 20 },
  );
  private stale = false;

  readonly items = this.state.items;
  readonly total = this.state.total;
  readonly loading = this.state.loading;
  readonly error = this.state.error;
  readonly query = this.state.query;

  load(patch?: Partial<MyRentQuery>): void {
    this.state.load(patch);
  }

  patchQuery(patch: Partial<MyRentQuery>): void {
    this.state.patchQuery(patch);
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

  invalidate(): void {
    this.stale = true;
  }
}
