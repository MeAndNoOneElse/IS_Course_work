import { inject, Injectable, signal } from '@angular/core';
import { finalize } from 'rxjs';

import { AnalyticsApi } from '@api/analytics.api';
import type { Dashboard, FinancialReport, InventoryReport } from '@models/analytics.model';
import type { ApiProblem } from '@models/api.model';
import type { DateRangeQuery, InventoryReportQuery } from '@models/query.model';
import { toApiProblem } from '@features/public/api-problem.util';

export interface AnalyticsQuery {
  from: string;
  to: string;
  spotId?: number;
}

/** Дашборд + финансовый/инвентарный отчёты (FR-UI-ANL-01..03). */
@Injectable({ providedIn: 'root' })
export class AnalyticsStore {
  readonly dashboard = signal<Dashboard | null>(null);
  readonly financial = signal<FinancialReport | null>(null);
  readonly inventory = signal<InventoryReport | null>(null);

  readonly loadingDashboard = signal(false);
  readonly loadingFinancial = signal(false);
  readonly loadingInventory = signal(false);

  readonly errorDashboard = signal<ApiProblem | null>(null);
  readonly errorFinancial = signal<ApiProblem | null>(null);
  readonly errorInventory = signal<ApiProblem | null>(null);

  readonly rangeError = signal<string | null>(null);

  private readonly api = inject(AnalyticsApi);

  validateRange(from: string, to: string): boolean {
    if (!from || !to) {
      this.rangeError.set('Укажите период');
      return false;
    }
    if (from > to) {
      this.rangeError.set('Дата начала позже даты окончания');
      return false;
    }
    this.rangeError.set(null);
    return true;
  }

  loadDashboard(query: AnalyticsQuery): void {
    this.loadingDashboard.set(true);
    this.errorDashboard.set(null);
    this.api
      .dashboard(this.toDateRange(query))
      .pipe(finalize(() => this.loadingDashboard.set(false)))
      .subscribe({
        next: (dashboard) => this.dashboard.set(dashboard),
        error: (error: unknown) => this.errorDashboard.set(toApiProblem(error)),
      });
  }

  loadFinancial(query: AnalyticsQuery): void {
    this.loadingFinancial.set(true);
    this.errorFinancial.set(null);
    this.api
      .financial(this.toDateRange(query))
      .pipe(finalize(() => this.loadingFinancial.set(false)))
      .subscribe({
        next: (report) => this.financial.set(report),
        error: (error: unknown) => this.errorFinancial.set(toApiProblem(error)),
      });
  }

  loadInventory(query: AnalyticsQuery & { typeId?: number }): void {
    this.loadingInventory.set(true);
    this.errorInventory.set(null);
    const request: InventoryReportQuery = { ...this.toDateRange(query), typeId: query.typeId };
    this.api
      .inventory(request)
      .pipe(finalize(() => this.loadingInventory.set(false)))
      .subscribe({
        next: (report) => this.inventory.set(report),
        error: (error: unknown) => this.errorInventory.set(toApiProblem(error)),
      });
  }

  private toDateRange(query: AnalyticsQuery): DateRangeQuery {
    return { from: query.from, to: query.to, spotId: query.spotId };
  }
}
