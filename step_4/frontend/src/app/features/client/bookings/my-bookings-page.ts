import { Component, OnInit, effect, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';

import { ErrorMapper } from '@core/errors/error-mapper';
import { ENUM_LABELS } from '@core/i18n/enum-labels';
import { RU } from '@core/i18n/ru';
import { compactParams, parsePage, parsePageSize } from '@core/util/query.util';
import type { BookingStatus } from '@models/enums';
import { MoneyPipe } from '@shared/pipes/money.pipe';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';
import { DataTable } from '@shared/ui/data-table/data-table';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { TableModule } from 'primeng/table';

import { BookingsStore } from './bookings.store';

interface StatusOption {
  value: BookingStatus | '';
  label: string;
}

const STATUS_OPTIONS: StatusOption[] = [
  { value: '', label: 'Все статусы' },
  { value: 'UPCOMING', label: ENUM_LABELS['bookingStatus']['UPCOMING'] },
  { value: 'ACTIVE', label: ENUM_LABELS['bookingStatus']['ACTIVE'] },
  { value: 'FINISHED', label: ENUM_LABELS['bookingStatus']['FINISHED'] },
];

@Component({
  selector: 'gp-my-bookings-page',
  standalone: true,
  imports: [
    PageHeader,
    DataTable,
    EmptyState,
    ErrorPanel,
    FormsModule,
    RuDatePipe,
    MoneyPipe,
    StatusBadge,
    TableModule,
  ],
  templateUrl: './my-bookings-page.html',
  styleUrl: './my-bookings-page.scss',
})
export class MyBookingsPage implements OnInit {
  protected readonly ru = RU;
  protected readonly statusOptions = STATUS_OPTIONS;

  protected readonly store = inject(BookingsStore);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly errorMapper = inject(ErrorMapper);

  protected readonly status = signal<BookingStatus | ''>('');

  constructor() {
    // 403 при загрузке списка → страница «Недостаточно прав» (§3.3 Requirements).
    effect(() => {
      const problem = this.store.error();
      if (problem && this.errorMapper.present(problem).action === 'forbidden') {
        void this.router.navigate(['/forbidden']);
      }
    });
  }

  ngOnInit(): void {
    const params = this.route.snapshot.queryParamMap;
    this.status.set((params.get('status') as BookingStatus | null) ?? '');

    this.store.load({
      page: parsePage(params.get('page')),
      size: parsePageSize(params.get('size')),
      status: (params.get('status') as BookingStatus | null) ?? undefined,
    });
  }

  protected onFilterChange(value: string): void {
    const status = value === '' ? '' : (value as BookingStatus);
    this.status.set(status);
    this.store.patchQuery({ status: status === '' ? undefined : (status as BookingStatus) });
    this.store.load();
    this.syncUrl();
  }

  protected onPageChange(event: { page: number; size: number }): void {
    this.store.load({ page: event.page, size: event.size });
    this.syncUrl();
  }

  protected onRowClick(row: unknown): void {
    const booking = row as { id: number };
    void this.router.navigate(['/my/bookings', booking.id]);
  }

  protected goSearch(): void {
    void this.router.navigate(['/search']);
  }

  protected retry(): void {
    this.store.reload();
  }

  protected first(): number {
    return this.store.query().page * this.store.query().size;
  }

  private syncUrl(): void {
    void this.router.navigate([], {
      queryParams: compactParams({
        page: this.store.query().page,
        size: this.store.query().size,
        status: this.status() === '' ? null : this.status(),
      }),
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }
}
