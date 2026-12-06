import { Component, DestroyRef, OnInit, effect, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';

import { ErrorMapper } from '@core/errors/error-mapper';
import { ENUM_LABELS } from '@core/i18n/enum-labels';
import { RU } from '@core/i18n/ru';
import { compactParams, parsePage, parsePageSize } from '@core/util/query.util';
import type { ApiProblem } from '@models/api.model';
import type { RentState } from '@models/enums';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { DurationPipe } from '@shared/pipes/duration.pipe';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';
import { DataTable } from '@shared/ui/data-table/data-table';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { TableModule } from 'primeng/table';

import { RentsStore } from './rents.store';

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
  selector: 'gp-my-rents-page',
  standalone: true,
  imports: [PageHeader, DataTable, EmptyState, ErrorPanel, FormsModule, RuDatePipe, StatusBadge, TableModule, DurationPipe],
  templateUrl: './my-rents-page.html',
  styleUrl: './my-rents-page.scss',
})
export class MyRentsPage implements OnInit {
  protected readonly ru = RU;
  protected readonly stateOptions = STATE_OPTIONS;

  protected readonly store = inject(RentsStore);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly errorMapper = inject(ErrorMapper);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly state = signal<RentState | ''>('');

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
      state: (params.get('state') as RentState | null) ?? undefined,
    });
  }

  protected onFilterChange(value: string): void {
    const state = value === '' ? '' : (value as RentState);
    this.state.set(state);
    this.store.patchQuery({ state: state === '' ? undefined : (state as RentState) });
    this.store.load();
    this.syncUrl();
  }

  protected onPageChange(event: { page: number; size: number }): void {
    this.store.load({ page: event.page, size: event.size });
    this.syncUrl();
  }

  protected onRowClick(row: unknown): void {
    const rent = row as { id: number };
    void this.router.navigate(['/my/rents', rent.id]);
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

  private onProblem(problem: ApiProblem | null): void {
    if (problem && this.errorMapper.present(problem).action === 'forbidden') {
      void this.router.navigate(['/forbidden']);
    }
  }

  private syncUrl(): void {
    void this.router.navigate([], {
      queryParams: compactParams({
        page: this.store.query().page,
        size: this.store.query().size,
        state: this.state() === '' ? null : this.state(),
      }),
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }
}
