import { inject, Injectable, signal } from '@angular/core';
import { finalize } from 'rxjs';

import { AnalyticsApi } from '@api/analytics.api';
import { CatalogApi } from '@api/catalog.api';
import { NotificationApi } from '@api/notification.api';
import { RentApi } from '@api/rent.api';
import { RepairApi } from '@api/repair.api';
import type { ApiProblem } from '@models/api.model';
import type { Dashboard } from '@models/analytics.model';
import type { ForecastItem } from '@models/analytics.model';
import type { Rent } from '@models/rent.model';
import type { StockSummaryItem } from '@models/catalog.model';
import type { RepairRequest } from '@models/repair.model';
import type { Notification } from '@models/notification.model';
import { DateUtil } from '@core/util/date.util';
import { SessionService } from '@core/auth/session.service';
import { toApiProblem } from '@features/public/api-problem.util';

/**
 * Обзор `/app` (A-3).
 * fixes #5/#20: для менеджера — агрегаты точки (`/analytics/dashboard`) и прогноз
 * перегруза (прогноз за 7 дней + остатки точки), для сотрудника — просроченные
 * аренды своей точки. Все данные — с поддержанных API, без обходных сценариев.
 * fixes #6: последние непрочитанные уведомления читаются прямо с обзора.
 */
@Injectable({ providedIn: 'root' })
export class OverviewStore {
  readonly dashboard = signal<Dashboard | null>(null);
  readonly forecast = signal<ForecastItem[]>([]);
  readonly stock = signal<StockSummaryItem[]>([]);
  readonly overdueRents = signal<Rent[]>([]);
  readonly pendingRepairs = signal<RepairRequest[]>([]);
  readonly unreadCount = signal(0);
  readonly latestUnread = signal<Notification[]>([]);

  readonly loadingDashboard = signal(false);
  readonly loadingForecast = signal(false);
  readonly loadingStock = signal(false);
  readonly loadingOverdueRents = signal(false);
  readonly loadingPendingRepairs = signal(false);
  readonly unreadCountLoading = signal(false);
  readonly loadingLatestUnread = signal(false);

  readonly errorDashboard = signal<ApiProblem | null>(null);
  readonly errorForecast = signal<ApiProblem | null>(null);
  readonly errorStock = signal<ApiProblem | null>(null);
  readonly errorOverdueRents = signal<ApiProblem | null>(null);
  readonly errorPendingRepairs = signal<ApiProblem | null>(null);

  private readonly analyticsApi = inject(AnalyticsApi);
  private readonly catalogApi = inject(CatalogApi);
  private readonly rentsApi = inject(RentApi);
  private readonly repairApi = inject(RepairApi);
  private readonly notificationsApi = inject(NotificationApi);
  private readonly session = inject(SessionService);

  load(spotId?: number): void {
    const managerSpot = this.session.isManager() ? spotId : undefined;

    if (this.session.isManager()) {
      this.loadDashboard(managerSpot);
      this.loadForecast(managerSpot);
      this.loadStock(managerSpot);
    } else {
      this.loadOverdueRents(managerSpot);
      this.loadPendingRepairs(managerSpot);
    }
    this.loadUnreadCount();
    this.loadLatestUnread();
  }

  private loadDashboard(managerSpot?: number): void {
    // Период как в дефолте бэкенда: с 1-го числа текущего месяца по сегодня.
    const now = new Date();
    const monthStart = new Date(now.getFullYear(), now.getMonth(), 1);
    const from = DateUtil.toApiDate(monthStart) ?? DateUtil.todayIso();
    const to = DateUtil.todayIso();
    this.loadingDashboard.set(true);
    this.errorDashboard.set(null);
    this.analyticsApi
      .dashboard({ from, to, spotId: managerSpot })
      .pipe(finalize(() => this.loadingDashboard.set(false)))
      .subscribe({
        next: (dashboard) => this.dashboard.set(dashboard),
        error: (error: unknown) => this.errorDashboard.set(toApiProblem(error)),
      });
  }

  /** Прогноз на ближайшие 7 дней — основа карточки «Перегруз». */
  private loadForecast(managerSpot?: number): void {
    this.loadingForecast.set(true);
    this.errorForecast.set(null);
    const from = DateUtil.todayIso();
    const to = DateUtil.toApiDate(DateUtil.addDays(new Date(), 7)) ?? from;
    this.analyticsApi
      .forecast({ from, to, spotId: managerSpot })
      .pipe(finalize(() => this.loadingForecast.set(false)))
      .subscribe({
        next: (items) => this.forecast.set(items),
        error: (error: unknown) => this.errorForecast.set(toApiProblem(error)),
      });
  }

  private loadStock(managerSpot?: number): void {
    this.loadingStock.set(true);
    this.errorStock.set(null);
    this.catalogApi
      .getStockSummary(managerSpot)
      .pipe(finalize(() => this.loadingStock.set(false)))
      .subscribe({
        next: (items) => this.stock.set(items),
        error: (error: unknown) => this.errorStock.set(toApiProblem(error)),
      });
  }

  private loadOverdueRents(managerSpot?: number): void {
    this.loadingOverdueRents.set(true);
    this.errorOverdueRents.set(null);
    this.rentsApi
      .list({ page: 0, size: 20, spotId: managerSpot, state: 'OVERDUE' })
      .pipe(finalize(() => this.loadingOverdueRents.set(false)))
      .subscribe({
        next: (page) => this.overdueRents.set(page.content),
        error: (error: unknown) => this.errorOverdueRents.set(toApiProblem(error)),
      });
  }

  private loadPendingRepairs(managerSpot?: number): void {
    this.loadingPendingRepairs.set(true);
    this.errorPendingRepairs.set(null);
    this.repairApi
      .list({ page: 0, size: 20, spotId: managerSpot, status: 'PENDING' })
      .pipe(finalize(() => this.loadingPendingRepairs.set(false)))
      .subscribe({
        next: (page) => this.pendingRepairs.set(page.content),
        error: (error: unknown) => this.errorPendingRepairs.set(toApiProblem(error)),
      });
  }

  private loadUnreadCount(): void {
    this.unreadCountLoading.set(true);
    this.notificationsApi
      .unreadCount()
      .pipe(finalize(() => this.unreadCountLoading.set(false)))
      .subscribe({
        next: (count) => this.unreadCount.set(count.count),
        error: () => this.unreadCount.set(0),
      });
  }

  /** fixes #6: последние три непрочитанных уведомления прямо на обзоре. */
  private loadLatestUnread(): void {
    this.loadingLatestUnread.set(true);
    this.notificationsApi
      .list({ page: 0, size: 3, unreadOnly: true })
      .pipe(finalize(() => this.loadingLatestUnread.set(false)))
      .subscribe({
        next: (page) => this.latestUnread.set(page.content),
        error: () => this.latestUnread.set([]),
      });
  }

  /** fixes #6: «Прочитать» из обзора — отметить и обновить список и счётчик. */
  markNotificationRead(id: number): void {
    this.notificationsApi
      .markRead(id)
      .subscribe({
        next: () => {
          this.loadLatestUnread();
          this.loadUnreadCount();
        },
        error: () => undefined,
      });
  }
}
