import { signal, type Signal, type WritableSignal } from '@angular/core';
import { Observable, type Subscription } from 'rxjs';

import type { ApiProblem, Page } from '@models/api.model';
import type { PageQuery } from '@models/query.model';

export interface ListState<T> {
  readonly items: Signal<readonly T[]>;
  readonly total: Signal<number>;
  readonly loading: Signal<boolean>;
  readonly error: Signal<ApiProblem | null>;
}

export interface PagedListState<T, Q extends PageQuery> extends ListState<T> {
  readonly query: Signal<Q>;
  load(patch?: Partial<Q>): void;
  reload(): void;
  setPage(page: number): void;
  setSize(size: 10 | 20 | 50): void;
  patchQuery(patch: Partial<Q>): void;
}

export function createPagedListState<T, Q extends PageQuery>(
  loader: (query: Q) => Observable<Page<T>>,
  initialQuery: Q,
): PagedListState<T, Q> {
  const items: WritableSignal<readonly T[]> = signal<readonly T[]>([]);
  const total = signal(0);
  const loading = signal(false);
  const error = signal<ApiProblem | null>(null);
  const query = signal<Q>({ ...initialQuery });

  let sequence = 0;
  let activeSubscription: Subscription | null = null;

  const run = (patch?: Partial<Q>): void => {
    if (patch) {
      query.update((current) => ({ ...current, ...patch }));
    }
    const current = query();
    const currentSequence = ++sequence;

    loading.set(true);
    error.set(null);

    activeSubscription?.unsubscribe();
    activeSubscription = loader(current).subscribe({
      next: (page) => {
        if (currentSequence !== sequence) {
          return;
        }
        items.set(page.content);
        total.set(page.totalElements);
      },
      error: (problem: ApiProblem) => {
        if (currentSequence !== sequence) {
          return;
        }
        error.set(problem);
        items.set([]);
        total.set(0);
        loading.set(false);
      },
      complete: () => {
        if (currentSequence === sequence) {
          loading.set(false);
        }
      },
    });
  };

  return {
    items: items.asReadonly(),
    total: total.asReadonly(),
    loading: loading.asReadonly(),
    error: error.asReadonly(),
    query: query.asReadonly(),
    load: run,
    reload: () => run(),
    setPage: (page: number) => query.update((current) => ({ ...current, page })),
    setSize: (size: 10 | 20 | 50) => query.update((current) => ({ ...current, size })),
    patchQuery: (patch: Partial<Q>) =>
      query.update((current) => ({ ...current, ...patch, page: 0 })),
  };
}
