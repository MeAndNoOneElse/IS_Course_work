import {
  Component,
  DestroyRef,
  OnInit,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { Observable, firstValueFrom } from 'rxjs';

import { CatalogApi } from '@api/catalog.api';
import { SessionService } from '@core/auth/session.service';
import { DateUtil } from '@core/util/date.util';
import { MoneyPipe } from '@shared/pipes/money.pipe';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';

import { CatalogStore } from '../catalog.store';

const PRICE_INTERVAL_HOURS = 5;
const PRICE_SPOT_LIMIT = 3;

/**
 * fixes #10: лендинг без таблицы «Остатки по сети» — крупные карточки точек.
 * fixes #2: сама точка кликабельна и ведёт на страницу «Остатки точки».
 * fixes #1: у типов вместо срока эксплуатации — минимальная цена аренды,
 * собранная публичным поиском доступности по размерам предметов в точках.
 */
@Component({
  selector: 'gp-landing-page',
  standalone: true,
  imports: [RouterLink, MoneyPipe, EmptyState, ErrorPanel, LoadingSkeleton],
  templateUrl: './landing-page.html',
  styleUrl: './landing-page.scss',
})
export class LandingPage implements OnInit {
  protected readonly catalog = inject(CatalogStore);
  protected readonly session = inject(SessionService);

  private readonly router = inject(Router);
  private readonly catalogApi = inject(CatalogApi);

  protected readonly typeCards = computed(() => this.catalog.types().slice(0, 8));

  /** fixes #1: минимальная цена за час по каждому типу. */
  protected readonly typeMinPrice = signal<Map<number, number | null>>(new Map());

  private priceLoadStarted = false;
  private destroyed = false;

  constructor() {
    const destroyRef = inject(DestroyRef);
    destroyRef.onDestroy(() => {
      this.destroyed = true;
    });

    effect(() => {
      const spots = this.catalog.spots();
      const types = this.catalog.types();
      if (spots.length === 0 || types.length === 0 || this.priceLoadStarted) {
        return;
      }
      this.priceLoadStarted = true;
      void this.loadTypePrices(spots.slice(0, PRICE_SPOT_LIMIT), types);
    });
  }

  ngOnInit(): void {
    this.catalog.loadSpots();
    this.catalog.loadTypes();
  }

  protected goSearch(): void {
    void this.router.navigate(['/search']);
  }

  protected goStaff(): void {
    void this.router.navigate(['/app']);
  }

  protected retrySpots(): void {    this.catalog.loadSpots(true);
  }

  protected retryTypes(): void {
    this.catalog.loadTypes(true);
  }

  protected priceFor(typeId: number): number | null | undefined {
    return this.typeMinPrice().get(typeId);
  }

  /** Каскад: размеры точки → доступность → минимум цены типа. */
  private async loadTypePrices(
    spots: { id: number }[],
    types: { id: number }[],
  ): Promise<void> {
    this.typeMinPrice.set(new Map(types.map((type) => [type.id, null])));

    for (const type of types) {
      let min: number | null = null;
      for (const spot of spots) {
        if (this.destroyed) {
          return;
        }
        const sizes = await firstOr(
          this.catalogApi.getSizes(spot.id, type.id),
          [] as number[],
        );
        for (const size of sizes) {
          let price: number | null = null;
          try {
            price = await this.cheapestItemPrice(spot.id, type.id, size);
          } catch {
            price = null;
          }
          if (price !== null && (min === null || price < min)) {
            min = price;
            const map = new Map(this.typeMinPrice());
            map.set(type.id, min);
            this.typeMinPrice.set(map);
          }
        }
      }
    }
  }

  /** Цена одного свободного предмета за час, либо null, если предметов нет. */
  private async cheapestItemPrice(
    spotId: number,
    typeId: number,
    size: number,
  ): Promise<number | null> {
    const interval = defaultInterval();
    if (!interval) {
      return null;
    }
    const [start, end] = interval;
    const items = await firstOr(
      this.catalogApi.getAvailability(spotId, { typeId, size, start, end }),
      [] as { price?: number | null }[],
    );
    const prices = items
      .map((item) => item.price)
      .filter((price): price is number => typeof price === 'number');
    return prices.length === 0 ? null : Math.min(...prices);
  }
}

/** Локальный «сейчас» + 5 часов, как в поиске (fixes #11). */
function defaultInterval(): [string, string] | null {
  const now = new Date();
  const pad = (part: number): string => String(part).padStart(2, '0');
  const start = DateUtil.toApiDateTime(
    `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}T${pad(now.getHours())}:${pad(now.getMinutes())}`,
  );
  if (!start) {
    return null;
  }
  const end = new Date(now.getTime() + PRICE_INTERVAL_HOURS * 60 * 60 * 1000);
  const endValue = DateUtil.toApiDateTime(
    `${end.getFullYear()}-${pad(end.getMonth() + 1)}-${pad(end.getDate())}T${pad(end.getHours())}:${pad(end.getMinutes())}`,
  );
  return endValue ? [start, endValue] : null;
}

/** Наблюдение → Promise с безопасным фолбэком (ошибки сети не роняют лендинг). */
async function firstOr<T>(source: Observable<T>, fallback: T): Promise<T> {
  try {
    const value = await firstValueFrom(source);
    return value ?? fallback;
  } catch {
    return fallback;
  }
}
