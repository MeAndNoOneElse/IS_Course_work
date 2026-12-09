import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { ApiClient } from '@core/http/api-client';
import type { Page } from '@models/api.model';
import type { Booking, BookingCreateRequest } from '@models/booking.model';
import type { BookingQuery, MyBookingQuery } from '@models/query.model';

@Injectable({ providedIn: 'root' })
export class BookingApi {
  private readonly client = inject(ApiClient);

  create(body: BookingCreateRequest): Observable<Booking> {
    return this.client.post<Booking>('/bookings', body);
  }

  listMine(query: MyBookingQuery): Observable<Page<Booking>> {
    return this.client.get<Page<Booking>>('/bookings/my', {
      page: query.page,
      size: query.size,
      status: query.status,
    });
  }

  list(query: BookingQuery): Observable<Page<Booking>> {
    return this.client.get<Page<Booking>>('/bookings', {
      page: query.page,
      size: query.size,
      spotId: query.spotId,
      dateFrom: query.dateFrom,
      dateTo: query.dateTo,
      status: query.status,
    });
  }

  get(id: number): Observable<Booking> {
    return this.client.get<Booking>(`/bookings/${id}`);
  }

  cancel(id: number, message?: string): Observable<void> {
    return this.client.post<void>(`/bookings/${id}/cancel`, { message });
  }
}
