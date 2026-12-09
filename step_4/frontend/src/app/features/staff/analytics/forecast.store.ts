import { inject, Injectable, signal } from '@angular/core';
import { finalize } from 'rxjs';

import { AnalyticsApi } from '@api/analytics.api';
import type { ForecastItem } from '@models/analytics.model';
import type { ApiProblem } from '@models/api.model';
import type { DateRangeQuery } from '@models/query.model';
import { toApiProblem } from '@features/public/api-problem.util';

/** Прогноз спроса (U000/U023/U024). */
@Injectable({ providedIn: 'root' })
export class ForecastStore {
  readonly items = signal<ForecastItem[]>([]);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly refreshing = signal(false);

  private readonly api = inject(AnalyticsApi);

  load(query: DateRangeQuery): void {
    // Прогноз строится по истории аренд; внешние источники не используются.
    this.loading.set(true);
    this.error.set(null);
    this.api
      .forecast(query)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (items) => this.items.set([...items].sort((a, b) => a.forecastDate.localeCompare(b.forecastDate))),
        error: (error: unknown) => this.error.set(toApiProblem(error)),
      });
  }

  refresh(query: DateRangeQuery): void {
    this.refreshing.set(true);
    this.api
      .refreshForecast()
      .pipe(finalize(() => this.refreshing.set(false)))
      .subscribe({
        next: () => this.load(query),
        error: (error: unknown) => this.error.set(toApiProblem(error)),
      });
  }
}
