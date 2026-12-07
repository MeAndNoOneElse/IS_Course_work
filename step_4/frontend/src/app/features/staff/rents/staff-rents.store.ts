import { inject, Injectable } from '@angular/core';
import { Observable, tap } from 'rxjs';

import { RentApi } from '@api/rent.api';
import type { Rent } from '@models/rent.model';
import type { RentQuery } from '@models/query.model';
import type { ReturnRequest, ReturnResponse } from '@models/rent.model';
import { createPagedListState } from '@core/state/list-state';
import { SessionService } from '@core/auth/session.service';
import { DataInvalidationService } from '@core/services/data-invalidation.service';

/** Аренды точки (FR-UI-ERNT-01..03). Для EMPLOYEE точка ограничена сервером. */
@Injectable({ providedIn: 'root' })
export class StaffRentsStore {
  private readonly api = inject(RentApi);
  private readonly session = inject(SessionService);
  private readonly invalidation = inject(DataInvalidationService);

  private readonly state = createPagedListState<Rent, RentQuery>(
    (query) =>
      this.api.list({
        ...query,
        spotId: this.resolveSpotId(query.spotId),
        clientLike: query.clientLike,
      }),
    { page: 0, size: 20 },
  );

  readonly items = this.state.items;
  readonly total = this.state.total;
  readonly loading = this.state.loading;
  readonly error = this.state.error;
  readonly query = this.state.query;

  load(patch?: Partial<RentQuery>): void {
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

  patchQuery(patch: Partial<RentQuery>): void {
    this.state.patchQuery(patch);
  }

  invalidate(): void {
    this.state.load();
  }

  /** Возврат инвентаря (U018, `POST /rents/{id}/return`). */
  returnRent(id: number, body: ReturnRequest): Observable<ReturnResponse> {
    return this.api.returnRent(id, body).pipe(
      tap(() => this.invalidation.invalidate('rents', 'inventory')),
      tap(() => this.state.load()),
    );
  }

  private resolveSpotId(value: number | undefined): number | undefined {
    // fixes #20: «Все точки» у менеджера (undefined) не подменяется его точкой.
    return this.session.isManager() ? value : undefined;
  }
}
