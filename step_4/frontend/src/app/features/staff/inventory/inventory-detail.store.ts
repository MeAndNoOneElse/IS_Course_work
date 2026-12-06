import { inject, Injectable, signal } from '@angular/core';
import { finalize } from 'rxjs';

import { InventoryApi } from '@api/inventory.api';
import type { ApiProblem } from '@models/api.model';
import type { HistoryEntry, InventoryItem } from '@models/inventory.model';
import type { RepairRecommendation } from '@models/repair.model';
import { SessionService } from '@core/auth/session.service';
import { toApiProblem } from '@features/public/api-problem.util';

/** Карточка инвентаря (FR-UI-INV-02/03/06): предмет, история, рекомендация. */
@Injectable({ providedIn: 'root' })
export class InventoryDetailStore {
  readonly item = signal<InventoryItem | null>(null);
  readonly history = signal<HistoryEntry[]>([]);
  readonly recommendation = signal<RepairRecommendation | null>(null);

  readonly loadingItem = signal(false);
  readonly loadingHistory = signal(false);
  readonly loadingRecommendation = signal(false);

  readonly errorItem = signal<ApiProblem | null>(null);
  readonly errorHistory = signal<ApiProblem | null>(null);
  readonly errorRecommendation = signal<ApiProblem | null>(null);

  private recommendationLoaded = false;
  private readonly api = inject(InventoryApi);
  private readonly session = inject(SessionService);

  load(id: number): void {
    this.loadItem(id);
    this.loadHistory(id);
    this.loadRecommendation(id);
  }

  /** Перезапрос уже загруженных частей (после мутаций). */
  refresh(id: number): void {
    this.loadItem(id);
    if (this.history().length > 0 || this.errorHistory() !== null) {
      this.loadHistory(id);
    }
    if (this.recommendationLoaded) {
      this.loadRecommendation(id);
    }
  }

  loadHistory(id: number): void {
    this.loadingHistory.set(true);
    this.errorHistory.set(null);
    this.api
      .history(id)
      .pipe(finalize(() => this.loadingHistory.set(false)))
      .subscribe({
        next: (history) => this.history.set(history),
        error: (error: unknown) => this.errorHistory.set(toApiProblem(error)),
      });
  }

  isManager(): boolean {
    return this.session.isManager();
  }

  private loadRecommendation(id: number): void {
    if (!this.isManager()) {
      return;
    }
    this.loadingRecommendation.set(true);
    this.errorRecommendation.set(null);
    this.api
      .repairRecommendation(id)
      .pipe(finalize(() => this.loadingRecommendation.set(false)))
      .subscribe({
        next: (recommendation) => {
          this.recommendation.set(recommendation);
          this.recommendationLoaded = true;
        },
        error: (error: unknown) => {
          this.errorRecommendation.set(toApiProblem(error));
          this.recommendationLoaded = false;
        },
      });
  }

  private loadItem(id: number): void {
    this.loadingItem.set(true);
    this.errorItem.set(null);
    this.api
      .get(id)
      .pipe(finalize(() => this.loadingItem.set(false)))
      .subscribe({
        next: (item) => this.item.set(item),
        error: (error: unknown) => this.errorItem.set(toApiProblem(error)),
      });
  }
}
