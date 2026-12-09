import { inject, Injectable, signal } from '@angular/core';
import { Observable, shareReplay } from 'rxjs';

import { CatalogApi } from '@api/catalog.api';
import { DictionaryService } from '@core/services/dictionary.service';
import type { ApiProblem } from '@models/api.model';
import type { InventoryType, Spot, StockSummaryItem } from '@models/catalog.model';

import { toApiProblem } from './api-problem.util';

const STOCK_TTL_MS = 60 * 1000;

interface StockCacheEntry {
  at: number;
  data$: Observable<StockSummaryItem[]>;
}

@Injectable({ providedIn: 'root' })
export class CatalogStore {
  readonly spots = signal<Spot[]>([]);
  readonly types = signal<InventoryType[]>([]);
  readonly stockSummary = signal<StockSummaryItem[]>([]);

  readonly loadingSpots = signal(false);
  readonly loadingTypes = signal(false);
  readonly loadingStock = signal(false);

  readonly errorSpots = signal<ApiProblem | null>(null);
  readonly errorTypes = signal<ApiProblem | null>(null);
  readonly errorStock = signal<ApiProblem | null>(null);

  private readonly dictionary = inject(DictionaryService);
  private readonly api = inject(CatalogApi);

  private readonly stockCache = new Map<string, StockCacheEntry>();
  private readonly stockSequences = new Map<string, number>();
  private stockGeneration = 0;

  loadSpots(force = false): void {
    this.loadingSpots.set(true);
    this.errorSpots.set(null);
    this.dictionary.spots(force).subscribe({
      next: (spots) => this.spots.set(spots),
      error: (error: unknown) => {
        this.errorSpots.set(toApiProblem(error));
        this.loadingSpots.set(false);
      },
      complete: () => this.loadingSpots.set(false),
    });
  }

  loadTypes(force = false): void {
    this.loadingTypes.set(true);
    this.errorTypes.set(null);
    this.dictionary.inventoryTypes(force).subscribe({
      next: (types) => this.types.set(types),
      error: (error: unknown) => {
        this.errorTypes.set(toApiProblem(error));
        this.loadingTypes.set(false);
      },
      complete: () => this.loadingTypes.set(false),
    });
  }

  loadStockSummary(spotId?: number, force = false): void {
    const key = String(spotId ?? 'all');
    const now = Date.now();
    const cached = this.stockCache.get(key);

    if (!force && cached && now - cached.at < STOCK_TTL_MS) {
      this.errorStock.set(null);
      cached.data$.subscribe({
        next: (items) => this.stockSummary.set(items),
        error: (error: unknown) => this.errorStock.set(toApiProblem(error)),
      });
      return;
    }

    const generation = this.stockGeneration;
    const sequence = (this.stockSequences.get(key) ?? 0) + 1;
    this.stockSequences.set(key, sequence);

    this.loadingStock.set(true);
    this.errorStock.set(null);

    const data$ = this.api
      .getStockSummary(spotId)
      .pipe(shareReplay({ bufferSize: 1, refCount: false }));

    this.stockCache.set(key, { at: now, data$ });

    const isCurrent = (): boolean =>
      this.stockGeneration === generation && this.stockSequences.get(key) === sequence;

    data$.subscribe({
      next: (items) => {
        if (isCurrent()) {
          this.stockSummary.set(items);
        }
      },
      error: (error: unknown) => {
        if (this.stockCache.get(key)?.data$ === data$) {
          this.stockCache.delete(key);
        }
        if (isCurrent()) {
          this.errorStock.set(toApiProblem(error));
          this.loadingStock.set(false);
        }
      },
      complete: () => {
        if (isCurrent()) {
          this.loadingStock.set(false);
        }
      },
    });
  }

  invalidate(kind?: 'spots' | 'types' | 'stock'): void {
    if (!kind) {
      this.dictionary.invalidate();
      this.resetStockCache();
      return;
    }

    if (kind === 'spots') {
      this.dictionary.invalidate('spots');
      return;
    }

    if (kind === 'types') {
      this.dictionary.invalidate('inventoryTypes');
      return;
    }

    this.resetStockCache();
  }

  private resetStockCache(): void {
    this.stockCache.clear();
    this.stockGeneration += 1;
  }
}
