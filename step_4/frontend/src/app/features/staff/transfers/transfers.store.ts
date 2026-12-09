import { inject, Injectable } from '@angular/core';

import { TransferApi } from '@api/transfer.api';
import type { Transfer } from '@models/transfer.model';
import type { TransferQuery } from '@models/query.model';
import { createPagedListState } from '@core/state/list-state';
import { SessionService } from '@core/auth/session.service';

/** Список перевозок (FR-UI-TRF-01). Фильтры точек — только MANAGER. */
@Injectable({ providedIn: 'root' })
export class TransfersStore {
  private readonly api = inject(TransferApi);
  private readonly session = inject(SessionService);

  private readonly state = createPagedListState<Transfer, TransferQuery>(
    (query) => this.api.list(this.stripPoints(query)),
    { page: 0, size: 20 },
  );

  readonly items = this.state.items;
  readonly total = this.state.total;
  readonly loading = this.state.loading;
  readonly error = this.state.error;
  readonly query = this.state.query;

  load(patch?: Partial<TransferQuery>): void {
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

  patchQuery(patch: Partial<TransferQuery>): void {
    this.state.patchQuery(patch);
  }

  invalidate(): void {
    this.state.load();
  }

  private stripPoints(query: TransferQuery): TransferQuery {
    if (this.session.isManager()) {
      return query;
    }
    // Для сотрудника точки-фильтры вырезаются — бэкенд ограничивает выборку.
    return { ...query, senderSpotId: undefined, recipientSpotId: undefined };
  }
}
