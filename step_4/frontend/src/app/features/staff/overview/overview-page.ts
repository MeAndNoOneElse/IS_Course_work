import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { RU } from '@core/i18n/ru';
import { SessionService } from '@core/auth/session.service';
import { DictionaryService } from '@core/services/dictionary.service';
import type { Spot } from '@models/catalog.model';
import { MoneyPipe } from '@shared/pipes/money.pipe';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';

import { OverviewStore } from './overview.store';

/**
 * Обзор `/app`.
 * fixes #5: у менеджера статистика (загруженность, доходы, расходы, сдано)
 * и прогноз перегруза вместо списков; fixes #6/#7: карточки-ссылки на прогноз
 * и потребность перевозки.
 */
@Component({
  selector: 'gp-overview-page',
  standalone: true,
  imports: [
    PageHeader,
    RouterLink,
    FormsModule,
    MoneyPipe,
    RuDatePipe,
    EmptyState,
    ErrorPanel,
    LoadingSkeleton,
    StatusBadge,
  ],
  templateUrl: './overview-page.html',
  styleUrl: './overview-page.scss',
})
export class OverviewPage implements OnInit {
  protected readonly ru = RU;

  protected readonly store = inject(OverviewStore);
  protected readonly session = inject(SessionService);
  private readonly dictionaries = inject(DictionaryService);

  protected readonly spots = signal<Spot[]>([]);
  protected readonly spotId = signal<number | null>(null);

  /** Агрегаты точки — из поддержанного `GET /analytics/dashboard`. */
  protected readonly utilizationPercent = computed(() => {
    const utilization = this.store.dashboard()?.utilizationPercent;
    return utilization == null ? '—' : `${Number(utilization).toFixed(2).replace('.', ',')}%`;
  });
  protected readonly revenue = computed(() => this.store.dashboard()?.revenue ?? 0);
  protected readonly expenses = computed(() => this.store.dashboard()?.expenses ?? 0);
  protected readonly returnsCount = computed(() => this.store.dashboard()?.returnsCount ?? 0);

  /**
   * fixes #5: перегруз — сравнение пикового прогнозируемого спроса за день
   * с количеством доступного (свободного) инвентаря.
   */
  protected readonly overloadVerdict = computed(() => {
    const forecast = this.store.forecast();
    const stock = this.store.stock();

    if (forecast.length === 0) {
      return 'Прогноз не посчитан — запустите пересчёт на странице прогноза.';
    }
    if (stock.length === 0) {
      return 'Остатки инвентаря недоступны.';
    }

    const demandByDate = new Map<string, number>();
    for (const item of forecast) {
      demandByDate.set(item.forecastDate, (demandByDate.get(item.forecastDate) ?? 0) + item.amount);
    }
    const demandByDateEntries = [...demandByDate.entries()];
    const [peakDate, peakDemand] = demandByDateEntries.sort(
      (a, b) => b[1] - a[1],
    )[0];
    const available = stock.reduce(
      (total, row) => total + row.availableCount,
      0,
    );

    if (this.spotId() !== null) {
      const peakSpotDemand = forecast
        .filter((item) => item.forecastDate === peakDate)
        .reduce((total, item) => total + item.amount, 0);
      const spotAvailable = stock
        .filter((row) => row.spotId === this.spotId())
        .reduce((total, row) => total + row.availableCount, 0);
      return peakSpotDemand > spotAvailable
        ? 'Возможен перегруз в пиковые дни'
        : 'Перегруз не ожидается';
    }
    return peakDemand > available ? 'Возможен перегруз в пиковые дни' : 'Перегруз не ожидается';
  });

  protected readonly overloadDetails = computed<string | null>(() => {
    const forecast = this.store.forecast();
    if (forecast.length === 0) {
      return null;
    }
    const demandByDate = new Map<string, number>();
    for (const item of forecast) {
      demandByDate.set(item.forecastDate, (demandByDate.get(item.forecastDate) ?? 0) + item.amount);
    }
    const entries = [...demandByDate.entries()].sort((a, b) => b[1] - a[1]);
    if (entries.length === 0) {
      return null;
    }
    const [peakDate, peakDemand] = entries[0];
    const available = this.store.stock().reduce((total, row) => total + row.availableCount, 0);
    return `Пиковый день: ${peakDate}, ожидаемый спрос ${peakDemand}, свободно ${available}.`;
  });

  ngOnInit(): void {
    this.store.load();
    if (this.session.isManager()) {
      this.dictionaries.spots().subscribe({
        next: (spots) => this.spots.set(spots),
        error: () => this.spots.set([]),
      });
    }
  }

  protected onSpotChange(value: number | null): void {
    const spotId = value ?? null;
    this.spotId.set(spotId);
    this.store.load(spotId ?? undefined);
  }
}
