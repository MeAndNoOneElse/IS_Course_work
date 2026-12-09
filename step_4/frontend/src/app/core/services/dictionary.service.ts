import { Injectable, inject } from '@angular/core';
import { Observable, catchError, shareReplay, throwError } from 'rxjs';

import { CatalogApi } from '@api/catalog.api';
import type { InventoryType, RepairCenter, Spot } from '@models/catalog.model';

export type DictionaryKey = 'spots' | 'inventoryTypes' | 'repairCenters';

const TTL_MS = 5 * 60 * 1000;

interface CacheEntry {
  at: number;
  data$: Observable<unknown>;
}

@Injectable({ providedIn: 'root' })
export class DictionaryService {
  private readonly api = inject(CatalogApi);
  private readonly cache = new Map<DictionaryKey, CacheEntry>();

  spots(force = false): Observable<Spot[]> {
    return this.load('spots', force, () => this.api.listSpots());
  }

  inventoryTypes(force = false): Observable<InventoryType[]> {
    return this.load('inventoryTypes', force, () => this.api.listInventoryTypes());
  }

  repairCenters(force = false): Observable<RepairCenter[]> {
    return this.load('repairCenters', force, () => this.api.listRepairCenters());
  }

  invalidate(key?: DictionaryKey): void {
    if (key) {
      this.cache.delete(key);
      return;
    }
    this.cache.clear();
  }

  private load<T>(key: DictionaryKey, force: boolean, loader: () => Observable<T[]>): Observable<T[]> {
    const now = Date.now();
    const cached = this.cache.get(key);
    if (!force && cached && now - cached.at < TTL_MS) {
      return cached.data$ as Observable<T[]>;
    }

    const data$ = loader().pipe(
      catchError((error: unknown) => {
        this.cache.delete(key);
        return throwError(() => error);
      }),
      shareReplay({ bufferSize: 1, refCount: false }),
    );

    this.cache.set(key, { at: now, data$ });
    return data$;
  }
}
