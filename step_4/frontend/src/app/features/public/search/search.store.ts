import { inject, Injectable, signal } from '@angular/core';

import { CatalogApi } from '@api/catalog.api';
import type { ApiProblem } from '@models/api.model';
import type { AvailabilityItem } from '@models/catalog.model';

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

function queryKey(query: SearchQuery): string {
  return [
    query.spotId ?? '',
    query.typeId ?? '',
    query.size ?? '',
    query.start ?? '',
    query.end ?? '',
  ].join('|');
}

function isComplete(
  query: SearchQuery,
): query is SearchQuery & { spotId: number; typeId: number; size: number; start: string; end: string } {
  return (
    query.spotId !== null &&
    query.typeId !== null &&
    query.size !== null &&
    query.start !== null &&
    query.end !== null
  );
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

  search(query: SearchQuery): void {
    const next: SearchQuery = { ...query };
    const key = queryKey(next);

    if (this.loading() && key === this.activeKey) {
      return;
    }

    this.query.set(next);

    if (!isComplete(next)) {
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

    this.api
      .getAvailability(next.spotId, {
        typeId: next.typeId,
        size: next.size,
        start: next.start,
        end: next.end,
      })
      .subscribe({
        next: (items) => {
          if (sequence === this.sequence) {
            this.results.set(items);
          }
        },
        error: (error: unknown) => {
          if (sequence === this.sequence) {
            this.error.set(toApiProblem(error));
            this.loading.set(false);
          }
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
