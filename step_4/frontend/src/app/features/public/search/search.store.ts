import { inject, Injectable, signal } from '@angular/core';
import { forkJoin, Observable, of } from 'rxjs';
import { map } from 'rxjs/operators';

import { CatalogApi } from '@api/catalog.api';
import type { ApiProblem } from '@models/api.model';
import type { AvailabilityItem } from '@models/catalog.model';
import type { AvailabilityQuery } from '@models/query.model';

import { toApiProblem } from '../api-problem.util';

export interface SearchQuery {
  spotId: number | null;
  typeId: number | null;
  size: number | null;
  start: string | null;
  end: string | null;
}

export const EMPTY_SEARCH_QUERY: SearchQuery = {
  spotId: null,
  typeId: null,
  size: null,
  start: null,
  end: null,
};

/** fixes #11: дефолтный интервал — «сейчас» + 5 часов. */
export const DEFAULT_INTERVAL_HOURS = 5;

function queryKey(query: SearchQuery): string {
  return [
    query.spotId ?? '',
    query.typeId ?? '',
    query.size ?? '',
    query.start ?? '',
    query.end ?? '',
  ].join('|');
}

/**
 * fixes #11: форма допускает частичный запрос — страница разворачивает его в
 * комбинации (точка × тип × размер), а стор выполняет их и сводит результаты.
 */
export interface AvailabilityRequest {
  spotId: number;
  typeId: number;
  size: number;
  start: string;
  end: string;
}

@Injectable({ providedIn: 'root' })
export class SearchStore {
  readonly query = signal<SearchQuery>({ ...EMPTY_SEARCH_QUERY });
  readonly results = signal<AvailabilityItem[]>([]);
  readonly sizes = signal<number[]>([]);
  readonly loading = signal(false);
  readonly loadingSizes = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly sizesError = signal<ApiProblem | null>(null);

  private readonly api = inject(CatalogApi);

  private sequence = 0;
  private sizesSequence = 0;
  private activeKey: string | null = null;

  /** Одиночный запрос (все комбинации уже раскрыты вызывающей стороной). */
  searchRequests(requests: AvailabilityRequest[]): void {
    const key = JSON.stringify({ requests, query: queryKey(this.query()) });
    if (this.loading() && key === this.activeKey) {
      return;
    }

    // fixes #11: query не перезаписывается — комбинации раскрывает страница.
    if (requests.length === 0) {
      this.sequence += 1;
      this.activeKey = null;
      this.loading.set(false);
      this.error.set(null);
      this.results.set([]);
      return;
    }

    const sequence = ++this.sequence;
    this.activeKey = key;
    this.loading.set(true);
    this.error.set(null);

    const requests$: Observable<AvailabilityItem[]>[] = requests.map((request) =>
      this.api
        .getAvailability(request.spotId, {
          typeId: request.typeId,
          size: request.size,
          start: request.start,
          end: request.end,
        })
        .pipe(
          map((items) =>
            items.map((item) => ({
              ...item,
              // fixes #11/#13: заполняем контекст комбинации для таблицы.
              typeName: item.typeName ?? null,
              size: item.size ?? request.size,
            })),
          ),
        ),
    );

    forkJoin(requests$)
      .subscribe({
        next: (chunks) => {
          if (sequence !== this.sequence) {
            return;
          }
          this.results.set(chunks.flat());
        },
        error: (error: unknown) => {
          if (sequence !== this.sequence) {
            return;
          }
          this.error.set(toApiProblem(error));
          this.loading.set(false);
        },
        complete: () => {
          if (sequence === this.sequence) {
            this.loading.set(false);
          }
        },
      });
  }

  reset(): void {
    this.sequence += 1;
    this.sizesSequence += 1;
    this.activeKey = null;
    this.query.set({ ...EMPTY_SEARCH_QUERY });
    this.results.set([]);
    this.sizes.set([]);
    this.loading.set(false);
    this.loadingSizes.set(false);
    this.error.set(null);
    this.sizesError.set(null);
  }

  loadSizes(spotId: number, typeId: number): void {
    const sequence = ++this.sizesSequence;
    this.loadingSizes.set(true);
    this.sizesError.set(null);

    this.api.getSizes(spotId, typeId).subscribe({
      next: (sizes) => {
        if (sequence === this.sizesSequence) {
          this.sizes.set(sizes);
        }
      },
      error: (error: unknown) => {
        if (sequence === this.sizesSequence) {
          this.sizes.set([]);
          this.sizesError.set(toApiProblem(error));
          this.loadingSizes.set(false);
        }
      },
      complete: () => {
        if (sequence === this.sizesSequence) {
          this.loadingSizes.set(false);
        }
      },
    });
  }

  /** fixes #11: promise-вариант для «все размеры» при разворачивании запросов. */
  async loadSizesAsync(spotId: number, typeId: number): Promise<number[]> {
    return new Promise((resolve, reject) => {
      this.api.getSizes(spotId, typeId).subscribe({
        next: (sizes) => resolve(sizes),
        error: (error: unknown) => reject(error),
      });
    });
  }

  patchQuery(patch: Partial<SearchQuery>): void {
    const current = this.query();
    const next: SearchQuery = { ...current, ...patch };

    if (
      patch.typeId !== undefined &&
      patch.typeId !== current.typeId &&
      patch.size === undefined
    ) {
      next.size = null;
    }

    this.query.set(next);
  }
}
