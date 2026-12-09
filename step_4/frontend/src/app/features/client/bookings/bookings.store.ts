import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { tap } from 'rxjs/operators';

import { BookingApi } from '@api/booking.api';
import type { ApiProblem } from '@models/api.model';
import type { Booking } from '@models/booking.model';
import type { MyBookingQuery } from '@models/query.model';
import { createPagedListState } from '@core/state/list-state';
import { toApiProblem } from '@features/public/api-problem.util';

/**
 * Client-side store for `GET /bookings/my` (FR-UI-BKG-02) и отмены брони
 * (FR-UI-BKG-04, `DELETE /bookings/{id}`). Создание брони — общий
 * `BookingDialog`, здесь его нет.
 */
@Injectable({ providedIn: 'root' })
export class BookingsStore {
  private readonly api = inject(BookingApi);

  private readonly state = createPagedListState<Booking, MyBookingQuery>(
    (query) => this.api.listMine(query),
    { page: 0, size: 20 },
  );
  private stale = false;

  readonly items = this.state.items;
  readonly total = this.state.total;
  readonly loading = this.state.loading;
  readonly error = this.state.error;
  readonly query = this.state.query;

  load(patch?: Partial<MyBookingQuery>): void {
    this.state.load(patch);
  }

  patchQuery(patch: Partial<MyBookingQuery>): void {
    this.state.patchQuery(patch);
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

  invalidate(): void {
    this.stale = true;
  }

  cancel(id: number, message?: string): Observable<void> {
    return this.api.cancel(id, message).pipe(tap(() => this.refetchAfterCancel()));
  }

  /** После удаления: та же страница; если строка была последней — страница назад. */
  private refetchAfterCancel(): void {
    const needsPageBack = this.items().length === 1 && this.query().page > 0;
    if (needsPageBack) {
      this.state.load({ page: this.query().page - 1 });
      return;
    }
    this.state.load();
  }

  private asProblem(error: unknown): ApiProblem {
    return toApiProblem(error);
  }
}
