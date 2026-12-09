import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { RU } from '@core/i18n/ru';
import { SessionService } from '@core/auth/session.service';
import { DictionaryService } from '@core/services/dictionary.service';
import { PageTitleService } from '@core/services/page-title.service';
import { DateUtil } from '@core/util/date.util';
import type { Spot } from '@models/catalog.model';
import { MoneyPipe } from '@shared/pipes/money.pipe';
import { CategoryLabelPipe } from '@shared/pipes/category-label.pipe';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';

import { AnalyticsStore } from './analytics.store';

/** Дашборд KPI (U021, FR-UI-ANL-01..03) — только MANAGER. */
@Component({
  selector: 'gp-analytics-dashboard-page',
  standalone: true,
  imports: [
    PageHeader,
    LoadingSkeleton,
    EmptyState,
    ErrorPanel,
    MoneyPipe,
    CategoryLabelPipe,
    FormsModule,
    RouterLink,
  ],
  templateUrl: './analytics-dashboard-page.html',
  styleUrl: './analytics-dashboard-page.scss',
})
export class AnalyticsDashboardPage implements OnInit {
  protected readonly ru = RU;

  protected readonly store = inject(AnalyticsStore);
  protected readonly session = inject(SessionService);
  private readonly dictionaries = inject(DictionaryService);
  private readonly titles = inject(PageTitleService);
  private readonly router = inject(Router);

  protected readonly spots = signal<Spot[]>([]);
  protected readonly from = signal(DateUtil.monthStartIso());
  protected readonly to = signal(DateUtil.todayIso());
  protected readonly spotId = signal<number | null>(null);
  protected readonly typeId = signal<number | null>(null);

  ngOnInit(): void {
    this.titles.set('Аналитика');
    this.dictionaries.spots().subscribe({
      next: (spots) => this.spots.set(spots),
      error: () => this.spots.set([]),
    });
    this.loadAll();
  }

  protected loadAll(): void {
    const query = { from: this.from(), to: this.to(), spotId: this.spotId() ?? undefined };
    if (!this.store.validateRange(query.from, query.to)) {
      return;
    }
    this.store.loadDashboard(query);
    this.store.loadFinancial(query);
    this.store.loadInventory({ ...query, typeId: this.typeId() ?? undefined });
  }

  protected onFilterChange(): void {
    this.loadAll();
  }

  protected goReports(): void {
    void this.router.navigate(['/app/analytics/reports']);
  }
}
