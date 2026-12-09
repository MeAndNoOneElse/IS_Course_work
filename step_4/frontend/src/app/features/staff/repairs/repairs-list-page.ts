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
import type { RequestStatus } from '@models/enums';
import type { Spot } from '@models/catalog.model';
import { MoneyPipe } from '@shared/pipes/money.pipe';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';
import { DataTable } from '@shared/ui/data-table/data-table';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { TableModule } from 'primeng/table';

import { RepairsStore } from './repairs.store';

interface StatusOption {
  value: RequestStatus | '';
  label: string;
}

const STATUS_OPTIONS: StatusOption[] = [
  { value: '', label: 'Все статусы' },
  { value: 'PENDING', label: ENUM_LABELS['requestStatus']['PENDING'] },
  { value: 'IN_PROGRESS', label: ENUM_LABELS['requestStatus']['IN_PROGRESS'] },
  { value: 'COMPLETED', label: ENUM_LABELS['requestStatus']['COMPLETED'] },
  { value: 'CANCELLED', label: ENUM_LABELS['requestStatus']['CANCELLED'] },
];

@Component({
  selector: 'gp-repairs-list-page',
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
  templateUrl: './repairs-list-page.html',
  styleUrl: './repairs-list-page.scss',
})
export class RepairsListPage implements OnInit {
  protected readonly ru = RU;
  protected readonly statusOptions = STATUS_OPTIONS;

  protected readonly store = inject(RepairsStore);
  protected readonly session = inject(SessionService);
  private readonly dictionaries = inject(DictionaryService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly errorMapper = inject(ErrorMapper);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly spots = signal<Spot[]>([]);
  protected readonly status = signal<RequestStatus | ''>('');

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
    this.status.set((params.get('status') as RequestStatus | null) ?? '');

    this.store.load({
      page: parsePage(params.get('page')),
      size: parsePageSize(params.get('size')),
      spotId: this.parseNumeric(params.get('spotId')),
      status: (params.get('status') as RequestStatus | null) ?? undefined,
    });

    if (this.session.isManager()) {
      this.dictionaries.spots().subscribe({
        next: (spots) => this.spots.set(spots),
        error: () => this.spots.set([]),
      });
    }
  }

  protected onFilterStatus(value: string): void {
    const status = value === '' ? '' : (value as RequestStatus);
    this.status.set(status);
    this.store.patchQuery({ status: status === '' ? undefined : (status as RequestStatus) });
    this.store.load();
    this.syncUrl();
  }

  protected onFilterSpot(value: number | null): void {
    this.store.patchQuery({ spotId: value ?? undefined });
    this.store.load();
    this.syncUrl();
  }

  protected onPageChange(event: { page: number; size: number }): void {
    this.store.load({ page: event.page, size: event.size });
    this.syncUrl();
  }

  protected onRowClick(row: unknown): void {
    const repair = row as { id: number };
    void this.router.navigate(['/app/repairs', repair.id]);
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

  private parseNumeric(raw: string | null): number | undefined {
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
        spotId: this.session.isManager() ? query.spotId : null,
        status: this.status() === '' ? null : this.status(),
      }),
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }
}
