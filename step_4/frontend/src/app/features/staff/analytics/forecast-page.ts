import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { RU } from '@core/i18n/ru';
import { PageTitleService } from '@core/services/page-title.service';
import { DictionaryService } from '@core/services/dictionary.service';
import { DateUtil } from '@core/util/date.util';
import type { InventoryType } from '@models/catalog.model';
import type { Spot } from '@models/catalog.model';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';

import { ForecastStore } from './forecast.store';

/** Прогноз спроса (U000/U023/U024). */
@Component({
  selector: 'gp-forecast-page',
  standalone: true,
  imports: [
    PageHeader,
    LoadingSkeleton,
    EmptyState,
    ErrorPanel,
    StatusBadge,
    FormsModule,
    RuDatePipe,
  ],
  templateUrl: './forecast-page.html',
  styleUrl: './forecast-page.scss',
})
export class ForecastPage implements OnInit {
  protected readonly ru = RU;

  protected readonly store = inject(ForecastStore);
  private readonly dictionaries = inject(DictionaryService);
  private readonly titles = inject(PageTitleService);

  protected readonly spots = signal<Spot[]>([]);
  protected readonly types = signal<InventoryType[]>([]);
  protected readonly from = signal(DateUtil.todayIso());
  protected readonly to = signal(DateUtil.toApiDate(DateUtil.addDays(new Date(), 3)) ?? DateUtil.todayIso());
  protected readonly spotId = signal<number | null>(null);
  protected readonly typeId = signal<number | null>(null);
  protected readonly size = signal<number | null>(null);

  ngOnInit(): void {
    this.titles.set('Прогноз спроса');
    this.dictionaries.spots().subscribe({
      next: (spots) => this.spots.set(spots),
      error: () => this.spots.set([]),
    });
    this.dictionaries.inventoryTypes().subscribe({
      next: (types) => this.types.set(types),
      error: () => this.types.set([]),
    });
    this.load();
  }

  protected load(): void {
    this.store.load({
      from: this.from(),
      to: this.to(),
      spotId: this.spotId() ?? undefined,
      typeId: this.typeId() ?? undefined,
      size: this.size() ?? undefined,
    });
  }

  protected onFilterChange(): void {
    this.load();
  }

  protected refresh(): void {
    this.store.refresh({
      from: this.from(),
      to: this.to(),
      spotId: this.spotId() ?? undefined,
      typeId: this.typeId() ?? undefined,
      size: this.size() ?? undefined,
    });
  }
}
