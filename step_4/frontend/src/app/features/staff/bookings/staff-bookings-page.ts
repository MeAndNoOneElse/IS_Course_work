import { Component, DestroyRef, OnInit, effect, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';

import { ErrorMapper } from '@core/errors/error-mapper';
import { ENUM_LABELS } from '@core/i18n/enum-labels';
import { RU } from '@core/i18n/ru';
import { SessionService } from '@core/auth/session.service';
import { DictionaryService } from '@core/services/dictionary.service';
import { compactParams, parsePage, parsePageSize } from '@core/util/query.util';
import type { ApiProblem } from '@models/api.model';
import type { BookingStatus } from '@models/enums';
import type { Spot } from '@models/catalog.model';
import { MoneyPipe } from '@shared/pipes/money.pipe';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';
import { DataTable } from '@shared/ui/data-table/data-table';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { TableModule } from 'primeng/table';

import { StaffBookingsStore } from './staff-bookings.store';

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
  selector: 'gp-staff-bookings-page',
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
  templateUrl: './staff-bookings-page.html',
  styleUrl: './staff-bookings-page.scss',
})
export class StaffBookingsPage implements OnInit {
  protected readonly ru = RU;
  protected readonly statusOptions = STATUS_OPTIONS;

  protected readonly store = inject(StaffBookingsStore);
  protected readonly session = inject(SessionService);
  private readonly dictionaries = inject(DictionaryService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly errorMapper = inject(ErrorMapper);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly spots = signal<Spot[]>([]);
  protected readonly status = signal<BookingStatus | ''>('');

  constructor() {
    // 403 при загрузке -> страница «Недостаточно прав» (§3.3 Requirements).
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
      spotId: this.parseSpotId(params.get('spotId')),
      dateFrom: params.get('dateFrom') ?? undefined,
      dateTo: params.get('dateTo') ?? undefined,
      status: (params.get('status') as BookingStatus | null) ?? undefined,
    });

    if (this.session.isManager()) {
      this.dictionaries.spots().subscribe({
        next: (spots) => this.spots.set(spots),
        error: () => this.spots.set([]),
      });
    }
  }

  protected onFilterStatus(value: string): void {
    const status = value === '' ? '' : (value as BookingStatus);
    this.status.set(status);
    this.store.patchQuery({ status: status === '' ? undefined : (status as BookingStatus) });
    this.store.load();
    this.syncUrl();
  }

  protected onFilterSpot(value: number | null): void {
    this.store.patchQuery({ spotId: value ?? undefined });
    this.store.load();
    this.syncUrl();
  }

  protected onFilterDate(field: 'dateFrom' | 'dateTo', value: string): void {
    this.store.patchQuery({ [field]: value === '' ? undefined : value });
    this.store.load();
    this.syncUrl();
  }

  protected onPageChange(event: { page: number; size: number }): void {
    this.store.load({ page: event.page, size: event.size });
    this.syncUrl();
  }

  protected onRowClick(row: unknown): void {
    const booking = row as { id: number };
    void this.router.navigate(['/app/bookings', booking.id]);
  }

  protected retry(): void {
    this.store.reload();
  }

  protected first(): number {
    return this.store.query().page * this.store.query().size;
  }

  private onProblem(problem: ApiProblem | null): void {
    if (problem && this.errorMapper.present(problem).action === 'forbidden') {
      void this.router.navigate(['/forbidden']);
    }
  }

  private parseSpotId(raw: string | null): number | undefined {
    if (raw === null || raw === '') {
      return undefined;
    }
    const value = Number(raw);
    return Number.isFinite(value) ? value : undefined;
  }

  private syncUrl(): void {
    const query = this.store.query();
    void this.router.navigate([], {
      queryParams: compactParams({
        page: query.page,
        size: query.size,
        spotId: query.spotId,
        dateFrom: query.dateFrom,
        dateTo: query.dateTo,
        status: this.status() === '' ? null : this.status(),
      }),
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }
}
