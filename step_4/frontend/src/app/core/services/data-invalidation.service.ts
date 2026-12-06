import { Injectable, computed, signal, type Signal, type WritableSignal } from '@angular/core';

export type InvalidationKey = 'bookings' | 'rents' | 'inventory' | 'repairs' | 'analytics';

type VersionMap = Record<InvalidationKey, number>;

const EMPTY_VERSIONS: VersionMap = {
  bookings: 0,
  rents: 0,
  inventory: 0,
  repairs: 0,
  analytics: 0,
};

/**
 * Межмодульная инвалидация данных без импорта feature-сторов (PLAYBOOK §4.8).
 * Страницы читают `version(key)` и при изменении делают refetch.
 */
@Injectable({ providedIn: 'root' })
export class DataInvalidationService {
  private readonly versionsSignal: WritableSignal<Readonly<VersionMap>> = signal<
    Readonly<VersionMap>
  >({ ...EMPTY_VERSIONS });

  readonly versions: Signal<Readonly<VersionMap>> = this.versionsSignal.asReadonly();

  private readonly derivedCache = new Map<InvalidationKey, Signal<number>>();

  invalidate(...keys: InvalidationKey[]): void {
    if (keys.length === 0) {
      return;
    }
    const unique = new Set(keys);
    this.versionsSignal.update((current) => {
      const next: VersionMap = { ...current };
      for (const key of unique) {
        next[key] = next[key] + 1;
      }
      return next;
    });
  }

  /** Ключ-специфичный сигнал версии (кэшируется на ключ). */
  version(key: InvalidationKey): Signal<number> {
    const cached = this.derivedCache.get(key);
    if (cached) {
      return cached;
    }
    const derived = computed(() => this.versionsSignal()[key]);
    this.derivedCache.set(key, derived);
    return derived;
  }
}
