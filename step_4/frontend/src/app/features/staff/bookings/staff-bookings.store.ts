import { inject, Injectable } from '@angular/core';
import { Observable, tap } from 'rxjs';

import { BookingApi } from '@api/booking.api';
import { RentApi } from '@api/rent.api';
import type { Booking } from '@models/booking.model';
import type { Rent } from '@models/rent.model';
import type { BookingQuery } from '@models/query.model';
import { createPagedListState } from '@core/state/list-state';
import { SessionService } from '@core/auth/session.service';
import { DataInvalidationService } from '@core/services/data-invalidation.service';

/**
 * Служебные брони точки (FR-UI-EBKG-01..04).
 * Для `EMPLOYEE` параметр `spotId` вырезается — бэкенд ограничивает выборку точкой из JWT.
 */
@Injectable({ providedIn: 'root' })
export class StaffBookingsStore {
  private readonly api = inject(BookingApi);
  private readonly rentApi = inject(RentApi);
  private readonly session = inject(SessionService);
  private readonly invalidation = inject(DataInvalidationService);

  private readonly state = createPagedListState<Booking, BookingQuery>(
    (query) => this.api.list({ ...query, spotId: this.resolveSpotId(query.spotId) }),
    { page: 0, size: 20 },
  );

  readonly items = this.state.items;
  readonly total = this.state.total;
  readonly loading = this.state.loading;
  readonly error = this.state.error;
  readonly query = this.state.query;

  load(patch?: Partial<BookingQuery>): void {
    this.state.load(patch);
  }

  reload(): void {
    this.state.load();
  }

  setPage(page: number): void {
    this.state.setPage(page);
  }

  setSize(size: 10 | 20 | 50): void {
    this.state.setSize(size);
  }

  patchQuery(patch: Partial<BookingQuery>): void {
    this.state.patchQuery(patch);
  }

  invalidate(): void {
    // Список обновится при следующем `load()` (stale-семантика).
    this.state.load();
  }

  cancel(id: number, message?: string): Observable<void> {
    return this.api.cancel(id, message).pipe(tap(() => this.state.load()));
  }

  /** Выдача из брони (U017, `POST /rents`). Требует `booking.spotId != null`. */
  issueRent(booking: Booking, durationHours: number): Observable<Rent> {
    if (booking.spotId === null || booking.spotId === undefined) {
      throw new Error('Бронь без точки проката не может быть выдана');
    }

    const spotId = booking.spotId;
    const user = this.session.user();

    if (user && !this.session.isManager() && user.spotId !== null && user.spotId !== spotId) {
      throw new Error('Бронь относится к другой точке проката');
    }

    return this.rentApi
      .issue({
        clientId: booking.clientId,
        inventoryId: booking.inventoryId,
        spotId,
        durationHours,
      })
      .pipe(tap(() => this.invalidation.invalidate('bookings', 'rents')));
  }

  private resolveSpotId(value: number | undefined): number | undefined {
    // fixes #20: «Все точки» у менеджера (undefined) не подменяется его точкой.
    return this.session.isManager() ? value : undefined;
  }
}
