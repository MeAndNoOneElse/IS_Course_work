import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, ParamMap, Router } from '@angular/router';

import { SessionService } from '@core/auth/session.service';
import { DateUtil } from '@core/util/date.util';
import { compactParams, parseOptionalInt } from '@core/util/query.util';
import type { Booking } from '@models/booking.model';
import type { AvailabilityItem } from '@models/catalog.model';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { BookingDialog } from '@shared/ui/booking-dialog/booking-dialog';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';

import { CatalogStore } from '../catalog.store';
import {
  DEFAULT_INTERVAL_HOURS,
  EMPTY_SEARCH_QUERY,
  SearchQuery,
  SearchStore,
  type AvailabilityRequest,
} from './search.store';
import { SearchForm } from './search-form/search-form';
import { SearchResults } from './search-results/search-results';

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
 * fixes #11: страница разворачивает частичный запрос в комбинации:
 * точка × тип × размер; интервал по умолчанию — «сейчас» + 5 часов.
 */
@Component({
  selector: 'gp-search-page',
  standalone: true,
  imports: [PageHeader, SearchForm, SearchResults, BookingDialog, ErrorPanel],
  templateUrl: './search-page.html',
  styleUrl: './search-page.scss',
})
export class SearchPage implements OnInit {
  protected readonly searchStore = inject(SearchStore);
  protected readonly catalog = inject(CatalogStore);

  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly session = inject(SessionService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly canBook = computed(() => this.session.role() === 'CLIENT');
  protected readonly dictionariesLoading = computed(
    () => this.catalog.loadingSpots() || this.catalog.loadingTypes(),
  );
  protected readonly dictionariesError = computed(
    () => this.catalog.errorSpots() ?? this.catalog.errorTypes(),
  );

  protected readonly bookingItem = signal<AvailabilityItem | null>(null);
  protected readonly dialogVisible = signal(false);

  private lastUrlKey: string | null = null;
  private lastCombosKey: string | null = null;

  ngOnInit(): void {
    this.catalog.loadSpots();
    this.catalog.loadTypes();

    this.route.queryParamMap
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((params) => this.applyUrlQuery(params));
  }

  protected onSearch(query: SearchQuery): void {
    this.runSearch(query, true);
  }

  /** fixes #2: динамический поиск при изменении любого поля формы. */
  protected onQueryChange(query: SearchQuery): void {
    this.runSearch(query, false);
  }

  protected onReset(): void {
    this.searchStore.reset();
    this.bookingItem.set(null);
    this.dialogVisible.set(false);
    this.lastUrlKey = queryKey(EMPTY_SEARCH_QUERY);
    this.lastCombosKey = null;
    void this.router.navigate(['/search'], { queryParams: {}, replaceUrl: true });
  }

  protected onSpotChange(spotId: number | null): void {
    this.searchStore.patchQuery({ spotId: spotId ?? null });
    if (spotId !== null) {
      const typeId = this.searchStore.query().typeId;
      if (typeId !== null) {
        this.searchStore.loadSizes(spotId, typeId);
      }
    }
    this.syncUrl(this.searchStore.query());
  }

  protected onTypeChange(typeId: number | null): void {
    this.searchStore.patchQuery({ typeId: typeId ?? null });
    const spotId = this.searchStore.query().spotId;
    if (spotId !== null && typeId !== null) {
      this.searchStore.loadSizes(spotId, typeId);
    }
    this.syncUrl(this.searchStore.query());
  }

  protected onBook(item: AvailabilityItem): void {
    if (!this.canBook()) {
      void this.router.navigate(['/login'], {
        queryParams: { returnUrl: this.returnUrl() },
      });
      return;
    }
    this.bookingItem.set(item);
    this.dialogVisible.set(true);
  }

  protected onDialogVisible(visible: boolean): void {
    this.dialogVisible.set(visible);
    if (!visible) {
      this.bookingItem.set(null);
    }
  }

  protected onBookingCreated(booking: Booking): void {
    this.dialogVisible.set(false);
    this.bookingItem.set(null);
    void this.router.navigate(['/my/bookings', booking.id]);
  }

  protected onAvailabilityStale(): void {
    this.runSearch(this.searchStore.query(), false);
  }

  protected onRetrySearch(): void {
    this.runSearch(this.searchStore.query(), false);
  }

  protected onChangeParams(): void {
    const element = document.getElementById('search-form');
    if (element && typeof element.scrollIntoView === 'function') {
      element.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  }

  protected retryDictionaries(): void {
    this.catalog.loadSpots(true);
    this.catalog.loadTypes(true);
  }

  private applyUrlQuery(params: ParamMap): void {
    const query: SearchQuery = {
      spotId: parseOptionalInt(params.get('spotId')) ?? null,
      typeId: parseOptionalInt(params.get('typeId')) ?? null,
      size: parseOptionalInt(params.get('size')) ?? null,
      start: params.get('start'),
      end: params.get('end'),
    };

    this.searchStore.patchQuery(query);

    if (query.spotId !== null && query.typeId !== null) {
      this.searchStore.loadSizes(query.spotId, query.typeId);
    }

    const key = queryKey(query);
    if (this.lastUrlKey === key) {
      return;
    }
    this.lastUrlKey = key;

    if (isFutureRange(query) || hasNoInterval(query)) {
      this.runSearch(query, false);
    }
  }

  private runSearch(query: SearchQuery, syncUrl: boolean): void {
    const requests = this.expand(query);
    if (syncUrl) {
      this.syncUrl(query);
    }
    this.searchStore.searchRequests(requests);
  }

  /** Разворачивает частичный запрос в список конкретных availability-запросов. */
  private expand(query: SearchQuery): AvailabilityRequest[] {
    const interval = resolveInterval(query);
    if (interval === null) {
      return [];
    }
    const [start, end] = interval;

    const spotIds =
      query.spotId !== null ? [query.spotId] : this.catalog.spots().map((spot) => spot.id);
    if (spotIds.length === 0) {
      return [];
    }

    const requests: AvailabilityRequest[] = [];
    for (const spotId of spotIds) {
      const typeIds =
        query.typeId !== null
          ? [query.typeId]
          : this.catalog.types().map((type) => type.id);
      for (const typeId of typeIds) {
        const sizeIds =
          query.size !== null
            ? [query.size]
            : this.knownSizes(spotId, typeId);
        for (const size of sizeIds) {
          requests.push({ spotId, typeId, size, start, end });
        }
      }
    }
    return requests;
  }

  private knownSizes(spotId: number, typeId: number): number[] {
    const cacheKey = `${spotId}:${typeId}`;
    const cached = this.sizeCache.get(cacheKey);
    if (cached) {
      return cached;
    }
    // Размеры неизвестны — запрашиваются асинхронно и повторяют поиск по готовности.
    void this.searchStore
      .loadSizesAsync(spotId, typeId)
      .then((sizes) => {
        this.sizeCache.set(cacheKey, sizes);
        if (sizes.length > 0) {
          this.runSearch(this.searchStore.query(), false);
        }
      })
      .catch(() => undefined);
    return [];
  }

  private readonly sizeCache = new Map<string, number[]>();

  private syncUrl(query: SearchQuery): void {
    this.lastUrlKey = queryKey(query);
    void this.router.navigate(['/search'], {
      queryParams: compactParams({
        spotId: query.spotId,
        typeId: query.typeId,
        size: query.size,
        start: query.start,
        end: query.end,
      }),
      replaceUrl: true,
    });
  }

  private returnUrl(): string {
    const query = this.searchStore.query();
    const params = compactParams({
      spotId: query.spotId,
      typeId: query.typeId,
      size: query.size,
      start: query.start,
      end: query.end,
    });
    const serialized = Object.entries(params)
      .map(([key, value]) => `${encodeURIComponent(key)}=${encodeURIComponent(value)}`)
      .join('&');
    return serialized ? `/search?${serialized}` : '/search';
  }
}

function isFutureRange(query: SearchQuery): boolean {
  if (!query.start || !query.end) {
    return false;
  }
  const start = DateUtil.parseApiDateTime(query.start);
  const end = DateUtil.parseApiDateTime(query.end);
  if (!start || !end) {
    return false;
  }
  return end.getTime() > start.getTime();
}

function hasNoInterval(query: SearchQuery): boolean {
  return !query.start && !query.end;
}

function resolveInterval(query: SearchQuery): [string, string] | null {
  const startValue = query.start;
  const endValue = query.end;

  const now = new Date();
  const dateOf = (value: string): Date | null => DateUtil.parseApiDateTime(value);

  if (startValue && endValue) {
    const start = dateOf(startValue);
    const end = dateOf(endValue);
    if (!start || !end || !endAfter(startValue, endValue)) {
      return null;
    }
    return [startValue, endValue];
  }

  if (startValue && !endValue) {
    const start = dateOf(startValue);
    if (!start) {
      return null;
    }
    const endPlus = shiftHours(start, DEFAULT_INTERVAL_HOURS);
    return endPlus === null ? null : [startValue, endPlus];
  }

  if (!startValue && endValue) {
    const end = dateOf(endValue);
    if (!end) {
      return null;
    }
    const start = shiftHours(end, -DEFAULT_INTERVAL_HOURS);
    return start === null ? null : [start, endValue];
  }

  // fixes #11: оба поля пусты — дефолтный интервал «сейчас» + 5 часов.
  const startIso = DateUtil.toApiDateTime(
    `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(
      now.getDate(),
    ).padStart(2, '0')}T${String(now.getHours()).padStart(2, '0')}:${String(
      now.getMinutes(),
    ).padStart(2, '0')}`,
  );
  if (!startIso) {
    return null;
  }
  const endIso = shiftHours(startIso, DEFAULT_INTERVAL_HOURS);
  return endIso === null ? null : [startIso, endIso];
}

function endAfter(start: string, end: string): boolean {
  const startDate = DateUtil.parseApiDateTime(start);
  const endDate = DateUtil.parseApiDateTime(end);
  if (!startDate || !endDate) {
    return false;
  }
  return endDate.getTime() > startDate.getTime();
}

function shiftHours(value: Date | string | null, hours: number): string | null {
  const date = typeof value === 'string' ? DateUtil.parseApiDateTime(value) : value;
  if (!date) {
    return null;
  }
  const shifted = new Date(date.getTime() + hours * 60 * 60 * 1000);
  const pad = (part: number): string => String(part).padStart(2, '0');
  return `${shifted.getFullYear()}-${pad(shifted.getMonth() + 1)}-${pad(shifted.getDate())}T${pad(
    shifted.getHours(),
  )}:${pad(shifted.getMinutes())}:${pad(shifted.getSeconds())}`;
}
