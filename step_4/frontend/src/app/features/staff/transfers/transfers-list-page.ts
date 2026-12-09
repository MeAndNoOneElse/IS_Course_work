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
import type { TransferStatus } from '@models/enums';
import type { Spot } from '@models/catalog.model';
import { MoneyPipe } from '@shared/pipes/money.pipe';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';
import { DataTable } from '@shared/ui/data-table/data-table';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { TableModule } from 'primeng/table';

import { TransfersStore } from './transfers.store';

interface StatusOption {
  value: TransferStatus | '';
  label: string;
}

const STATUS_OPTIONS: StatusOption[] = [
  { value: '', label: 'Все статусы' },
  { value: 'CREATED', label: ENUM_LABELS['transferStatus']['CREATED'] },
  { value: 'IN_TRANSIT', label: ENUM_LABELS['transferStatus']['IN_TRANSIT'] },
  { value: 'DELIVERED', label: ENUM_LABELS['transferStatus']['DELIVERED'] },
  { value: 'CANCELLED', label: ENUM_LABELS['transferStatus']['CANCELLED'] },
];

@Component({
  selector: 'gp-transfers-list-page',
  standalone: true,
  imports: [
    PageHeader,
    DataTable,
    EmptyState,
    ErrorPanel,
    FormsModule,
    MoneyPipe,
    StatusBadge,
    TableModule,
  ],
  templateUrl: './transfers-list-page.html',
  styleUrl: './transfers-list-page.scss',
})
export class TransfersListPage implements OnInit {
  protected readonly ru = RU;
  protected readonly statusOptions = STATUS_OPTIONS;

  protected readonly store = inject(TransfersStore);
  protected readonly session = inject(SessionService);
  private readonly dictionaries = inject(DictionaryService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly errorMapper = inject(ErrorMapper);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly spots = signal<Spot[]>([]);
  protected readonly status = signal<TransferStatus | ''>('');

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
    this.status.set((params.get('status') as TransferStatus | null) ?? '');

    this.store.load({
      page: parsePage(params.get('page')),
      size: parsePageSize(params.get('size')),
      status: (params.get('status') as TransferStatus | null) ?? undefined,
      senderSpotId: this.parseNumeric(params.get('senderSpotId')),
      recipientSpotId: this.parseNumeric(params.get('recipientSpotId')),
    });

    if (this.session.isManager()) {
      this.dictionaries.spots().subscribe({
        next: (spots) => this.spots.set(spots),
        error: () => this.spots.set([]),
      });
    }
  }

  protected onFilterStatus(value: string): void {
    const status = value === '' ? '' : (value as TransferStatus);
    this.status.set(status);
    this.store.patchQuery({ status: status === '' ? undefined : (status as TransferStatus) });
    this.store.load();
    this.syncUrl();
  }

  protected onFilterSpot(field: 'senderSpotId' | 'recipientSpotId', value: number | null): void {
    this.store.patchQuery({ [field]: value ?? undefined });
    this.store.load();
    this.syncUrl();
  }

  protected onCreateTransfer(): void {
    void this.router.navigate(['/app/transfers/new']);
  }

  protected onPageChange(event: { page: number; size: number }): void {
    this.store.load({ page: event.page, size: event.size });
    this.syncUrl();
  }

  protected onRowClick(row: unknown): void {
    const transfer = row as { id: number };
    void this.router.navigate(['/app/transfers', transfer.id]);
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
        status: this.status() === '' ? null : this.status(),
        senderSpotId: query.senderSpotId,
        recipientSpotId: query.recipientSpotId,
      }),
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }
}
