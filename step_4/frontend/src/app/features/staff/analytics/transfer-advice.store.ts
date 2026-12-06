import { inject, Injectable, signal } from '@angular/core';
import { finalize } from 'rxjs';

import { AnalyticsApi } from '@api/analytics.api';
import type { TransferAdvice } from '@models/analytics.model';
import type { ApiProblem } from '@models/api.model';
import { toApiProblem } from '@features/public/api-problem.util';

export interface TransferPrefill {
  senderSpotId: number;
  recipientSpotId: number;
}

/** Рекомендации по перевозкам (U001). Только отображение + переход к созданию. */
@Injectable({ providedIn: 'root' })
export class TransferAdviceStore {
  readonly items = signal<TransferAdvice[]>([]);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly horizonDays = signal(3);

  private readonly api = inject(AnalyticsApi);

  load(horizonDays?: number): void {
    const horizon = this.clamp(horizonDays ?? this.horizonDays());
    this.horizonDays.set(horizon);
    this.loading.set(true);
    this.error.set(null);
    this.api
      .transferAdvice(horizon)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (items) => this.items.set(items),
        error: (error: unknown) => this.error.set(toApiProblem(error)),
      });
  }

  /** Только две точки; inventoryIds не передаются (подбор вручную). */
  createTransferPrefill(item: TransferAdvice): TransferPrefill {
    return { senderSpotId: item.senderSpotId, recipientSpotId: item.recipientSpotId };
  }

  private clamp(value: number): number {
    if (!Number.isFinite(value)) {
      return 3;
    }
    return Math.min(30, Math.max(1, Math.trunc(value)));
  }
}
