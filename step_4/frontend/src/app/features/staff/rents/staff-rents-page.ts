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
import type { RentState } from '@models/enums';
import type { Spot } from '@models/catalog.model';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { DurationPipe } from '@shared/pipes/duration.pipe';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';
import { DataTable } from '@shared/ui/data-table/data-table';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { TableModule } from 'primeng/table';

import { StaffRentsStore } from './staff-rents.store';

interface StateOption {
  value: RentState | '';
  label: string;
}

const STATE_OPTIONS: StateOption[] = [
  { value: '', label: 'Все статусы' },
  { value: 'ACTIVE', label: ENUM_LABELS['rentState']['ACTIVE'] },
  { value: 'COMPLETED', label: ENUM_LABELS['rentState']['COMPLETED'] },
  { value: 'OVERDUE', label: ENUM_LABELS['rentState']['OVERDUE'] },
];

@Component({
  selector: 'gp-staff-rents-page',
  standalone: true,
  imports: [
    PageHeader,
    DataTable,
    EmptyState,
    ErrorPanel,
    FormsModule,
    RuDatePipe,
    DurationPipe,
    StatusBadge,
    TableModule,
  ],
  templateUrl: './staff-rents-page.html',
  styleUrl: './staff-rents-page.scss',
})
export class StaffRentsPage implements OnInit {
  protected readonly ru = RU;
  protected readonly stateOptions = STATE_OPTIONS;

  protected readonly store = inject(StaffRentsStore);
  protected readonly session = inject(SessionService);
  private readonly dictionaries = inject(DictionaryService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly errorMapper = inject(ErrorMapper);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly spots = signal<Spot[]>([]);
  protected readonly state = signal<RentState | ''>('');
  protected readonly clientLike = signal('');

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
    this.state.set((params.get('state') as RentState | null) ?? '');

    this.store.load({
      page: parsePage(params.get('page')),
      size: parsePageSize(params.get('size')),
      spotId: this.parseSpotId(params.get('spotId')),
      state: (params.get('state') as RentState | null) ?? undefined,
      clientLike: params.get('clientLike') ?? undefined,
    });

    if (this.session.isManager()) {
      this.dictionaries.spots().subscribe({
        next: (spots) => this.spots.set(spots),
        error: () => this.spots.set([]),
      });
    }
  }

  protected onFilterState(value: string): void {
    const state = value === '' ? '' : (value as RentState);
    this.state.set(state);
    this.store.patchQuery({ state: state === '' ? undefined : (state as RentState) });
    this.store.load();
    this.syncUrl();
  }

  protected onFilterSpot(value: number | null): void {
    this.store.patchQuery({ spotId: value ?? undefined });
    this.store.load();
    this.syncUrl();
  }

  protected onFilterClient(value: string): void {
    this.clientLike.set(value);
    this.store.patchQuery({ clientLike: value || undefined });
    this.store.load();
    this.syncUrl();
  }

  protected onPageChange(event: { page: number; size: number }): void {
    this.store.load({ page: event.page, size: event.size });
    this.syncUrl();
  }

  protected onRowClick(row: unknown): void {
    const rent = row as { id: number };
    void this.router.navigate(['/app/rents', rent.id]);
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
        state: this.state() === '' ? null : this.state(),
        clientLike: query.clientLike || undefined,
      }),
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }
}
