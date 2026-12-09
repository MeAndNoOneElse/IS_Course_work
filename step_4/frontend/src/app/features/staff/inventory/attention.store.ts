import { inject, Injectable, signal } from '@angular/core';

import { InventoryApi } from '@api/inventory.api';
import type { ApiProblem } from '@models/api.model';
import type { AttentionItem } from '@models/inventory.model';
import { toApiProblem } from '@features/public/api-problem.util';

/** «Требует внимания» (U010, FR-UI-INV-05, `GET /inventory/attention`). */
@Injectable({ providedIn: 'root' })
export class AttentionStore {
  readonly items = signal<AttentionItem[]>([]);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly spotId = signal<number | null>(null);

  private readonly api = inject(InventoryApi);

  load(spotId?: number | null): void {
    this.spotId.set(spotId ?? null);
    this.loading.set(true);
    this.error.set(null);

    this.api
      .attention(spotId ?? undefined)
      // Критерий сортировки: износ по убыванию (клиентская сортировка непагинируемого массива).
      .subscribe({
        next: (items) => this.items.set([...items].sort((a, b) => (b.wearPercent ?? 0) - (a.wearPercent ?? 0))),
        error: (error: unknown) => this.error.set(toApiProblem(error)),
        complete: () => this.loading.set(false),
      });
  }
}
