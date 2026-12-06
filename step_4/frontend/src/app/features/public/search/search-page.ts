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
import { EMPTY_SEARCH_QUERY, SearchQuery, SearchStore } from './search.store';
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

function isComplete(query: SearchQuery): boolean {
  return (
    query.spotId !== null &&
    query.typeId !== null &&
    query.size !== null &&
    query.start !== null &&
    query.end !== null
  );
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
  return end.getTime() > start.getTime() && start.getTime() >= Date.now();
}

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

  protected onReset(): void {
    this.searchStore.reset();
    this.bookingItem.set(null);
    this.dialogVisible.set(false);
    this.lastUrlKey = queryKey(EMPTY_SEARCH_QUERY);
    void this.router.navigate(['/search'], { queryParams: {}, replaceUrl: true });
  }

  protected onSpotChange(spotId: number): void {
    this.searchStore.patchQuery({ spotId });
    this.loadSizes();
    this.syncUrl(this.searchStore.query());
  }

  protected onTypeChange(typeId: number): void {
    this.searchStore.patchQuery({ typeId });
    this.loadSizes();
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
    this.searchStore.search(this.searchStore.query());
  }

  protected onRetrySearch(): void {
    this.searchStore.search(this.searchStore.query());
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

    if (isComplete(query) && isFutureRange(query)) {
      this.runSearch(query, false);
    }
  }

  private runSearch(query: SearchQuery, syncUrl: boolean): void {
    this.searchStore.search(query);
    if (syncUrl) {
      this.syncUrl(query);
    }
  }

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

  private loadSizes(): void {
    const query = this.searchStore.query();
    if (query.spotId !== null && query.typeId !== null) {
      this.searchStore.loadSizes(query.spotId, query.typeId);
    }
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
