import { inject, Injectable } from '@angular/core';

import { RepairApi } from '@api/repair.api';
import type { RepairRequest } from '@models/repair.model';
import type { RepairQuery } from '@models/query.model';
import { createPagedListState } from '@core/state/list-state';
import { SessionService } from '@core/auth/session.service';

/** Заявки на ремонт (FR-UI-REP-01, `GET /repair-requests`). */
@Injectable({ providedIn: 'root' })
export class RepairsStore {
  private readonly api = inject(RepairApi);
  private readonly session = inject(SessionService);

  private readonly state = createPagedListState<RepairRequest, RepairQuery>(
    (query) => this.api.list({ ...query, spotId: this.resolveSpotId(query.spotId) }),
    { page: 0, size: 20 },
  );

  readonly items = this.state.items;
  readonly total = this.state.total;
  readonly loading = this.state.loading;
  readonly error = this.state.error;
  readonly query = this.state.query;

  load(patch?: Partial<RepairQuery>): void {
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

  patchQuery(patch: Partial<RepairQuery>): void {
    this.state.patchQuery(patch);
  }

  invalidate(): void {
    this.state.load();
  }

  private resolveSpotId(value: number | undefined): number | undefined {
    // fixes #20: «Все точки» у менеджера (undefined) не подменяется его точкой.
    return this.session.isManager() ? value : undefined;
  }
}
