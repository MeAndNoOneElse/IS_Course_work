import { inject, Injectable, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { finalize } from 'rxjs';

import { RepairApi } from '@api/repair.api';
import type { ApiProblem } from '@models/api.model';
import type { RepairRequest, RepairUpdateRequest } from '@models/repair.model';
import { DataInvalidationService } from '@core/services/data-invalidation.service';
import { toApiProblem } from '@features/public/api-problem.util';

/** Карточка заявки (U012/U013, FR-UI-REP-02..04). */
@Injectable({ providedIn: 'root' })
export class RepairDetailStore {
  readonly item = signal<RepairRequest | null>(null);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly invalidStateError = signal<ApiProblem | null>(null);

  private readonly api = inject(RepairApi);
  private readonly invalidation = inject(DataInvalidationService);

  load(id: number): void {
    this.loading.set(true);
    this.error.set(null);
    this.invalidStateError.set(null);

    this.api
      .get(id)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (request) => this.item.set(request),
        error: (error: unknown) => this.error.set(toApiProblem(error)),
      });
  }

  refresh(id: number): void {
    this.load(id);
  }

  update(id: number, body: RepairUpdateRequest): Observable<RepairRequest> {
    return this.api.update(id, body).pipe(
      tap((request) => {
        this.item.set(request);
        this.invalidation.invalidate('repairs', 'inventory');
      }),
    );
  }

  complete(id: number): Observable<RepairRequest> {
    return this.api.complete(id).pipe(
      tap((request) => {
        this.item.set(request);
        this.invalidation.invalidate('repairs', 'inventory');
      }),
    );
  }
}
