import { inject, Injectable, signal } from '@angular/core';
import { finalize } from 'rxjs';

import { BookingApi } from '@api/booking.api';
import { NotificationApi } from '@api/notification.api';
import { RepairApi } from '@api/repair.api';
import { RentApi } from '@api/rent.api';
import type { ApiProblem } from '@models/api.model';
import type { Booking } from '@models/booking.model';
import type { Rent } from '@models/rent.model';
import type { RepairRequest } from '@models/repair.model';
import type { User } from '@models/auth.model';
import { DateUtil } from '@core/util/date.util';
import { SessionService } from '@core/auth/session.service';
import { toApiProblem } from '@features/public/api-problem.util';

/** Обзор `/app` (A-3): композиция поддержанных списков без новых API. */
@Injectable({ providedIn: 'root' })
export class OverviewStore {
  readonly bookings = signal<Booking[]>([]);
  readonly activeRents = signal<Rent[]>([]);
  readonly overdueRents = signal<Rent[]>([]);
  readonly pendingRepairs = signal<RepairRequest[]>([]);
  readonly unreadCount = signal(0);

  readonly loadingBookings = signal(false);
  readonly loadingActiveRents = signal(false);
  readonly loadingOverdueRents = signal(false);
  readonly loadingPendingRepairs = signal(false);
  readonly unreadCountLoading = signal(false);

  readonly errorBookings = signal<ApiProblem | null>(null);
  readonly errorActiveRents = signal<ApiProblem | null>(null);
  readonly errorOverdueRents = signal<ApiProblem | null>(null);
  readonly errorPendingRepairs = signal<ApiProblem | null>(null);

  private readonly bookingsApi = inject(BookingApi);
  private readonly rentsApi = inject(RentApi);
  private readonly repairApi = inject(RepairApi);
  private readonly notificationsApi = inject(NotificationApi);
  private readonly session = inject(SessionService);

  load(spotId?: number): void {
    const today = DateUtil.todayIso();
    const weekLater = DateUtil.toApiDate(DateUtil.addDays(new Date(), 7)) ?? today;
    const managerSpot = this.session.isManager() ? spotId ?? this.currentUserSpot() : undefined;

    this.loadBookings(today, weekLater, managerSpot);
    this.loadRents('ACTIVE', managerSpot);
    this.loadRents('OVERDUE', managerSpot);
    this.loadRepairs(managerSpot);
    this.loadUnreadCount();
  }

  private loadBookings(from: string, to: string, managerSpot?: number): void {
    this.loadingBookings.set(true);
    this.errorBookings.set(null);
    this.bookingsApi
      .list({ page: 0, size: 20, spotId: managerSpot, dateFrom: from, dateTo: to, status: 'UPCOMING' })
      .pipe(finalize(() => this.loadingBookings.set(false)))
      .subscribe({
        next: (page) => this.bookings.set(page.content),
        error: (error: unknown) => this.errorBookings.set(toApiProblem(error)),
      });
  }

  private loadRents(state: 'ACTIVE' | 'OVERDUE', managerSpot?: number): void {
    const target = state === 'ACTIVE' ? this.activeRents : this.overdueRents;
    const loading = state === 'ACTIVE' ? this.loadingActiveRents : this.loadingOverdueRents;
    const error = state === 'ACTIVE' ? this.errorActiveRents : this.errorOverdueRents;

    loading.set(true);
    error.set(null);
    this.rentsApi
      .list({ page: 0, size: 20, spotId: managerSpot, state })
      .pipe(finalize(() => loading.set(false)))
      .subscribe({
        next: (page) => target.set(page.content),
        error: (err: unknown) => error.set(toApiProblem(err)),
      });
  }

  private loadRepairs(managerSpot?: number): void {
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

  private currentUserSpot(): number | undefined {
    const user: User | null = this.session.user();
    return user?.spotId ?? undefined;
  }
}
