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
import type { InventoryCondition, InventoryState } from '@models/enums';
import type { InventoryType, Spot } from '@models/catalog.model';
import { MoneyPipe } from '@shared/pipes/money.pipe';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';
import { DataTable } from '@shared/ui/data-table/data-table';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { SearchInput } from '@shared/ui/search-input/search-input';
import { TableModule } from 'primeng/table';

import { InventoryStore } from './inventory.store';
import { PurchaseDialog } from './purchase-dialog/purchase-dialog';

interface Option<T extends string> {
  value: T | '';
  label: string;
}

const STATE_OPTIONS: Option<InventoryState>[] = [
  { value: '', label: 'Все статусы' },
  { value: 'AVAILABLE', label: ENUM_LABELS['inventoryState']['AVAILABLE'] },
  { value: 'BOOKED', label: ENUM_LABELS['inventoryState']['BOOKED'] },
  { value: 'RENTED', label: ENUM_LABELS['inventoryState']['RENTED'] },
  { value: 'NEEDS_REPAIR', label: ENUM_LABELS['inventoryState']['NEEDS_REPAIR'] },
  { value: 'IN_REPAIR', label: ENUM_LABELS['inventoryState']['IN_REPAIR'] },
  { value: 'IN_TRANSFER', label: ENUM_LABELS['inventoryState']['IN_TRANSFER'] },
  { value: 'WRITTEN_OFF', label: ENUM_LABELS['inventoryState']['WRITTEN_OFF'] },
];

const CONDITION_OPTIONS: Option<InventoryCondition>[] = [
  { value: '', label: 'Любое состояние' },
  { value: 'GOOD', label: ENUM_LABELS['inventoryCondition']['GOOD'] },
  { value: 'WORN', label: ENUM_LABELS['inventoryCondition']['WORN'] },
  { value: 'DAMAGED', label: ENUM_LABELS['inventoryCondition']['DAMAGED'] },
];

@Component({
  selector: 'gp-inventory-list-page',
  standalone: true,
  imports: [
    PageHeader,
    DataTable,
    EmptyState,
    ErrorPanel,
    FormsModule,
    MoneyPipe,
    StatusBadge,
    SearchInput,
    TableModule,
    PurchaseDialog,
  ],
  templateUrl: './inventory-list-page.html',
  styleUrl: './inventory-list-page.scss',
})
export class InventoryListPage implements OnInit {
  protected readonly ru = RU;
  protected readonly stateOptions = STATE_OPTIONS;
  protected readonly conditionOptions = CONDITION_OPTIONS;

  protected readonly store = inject(InventoryStore);
  protected readonly session = inject(SessionService);
  private readonly dictionaries = inject(DictionaryService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly errorMapper = inject(ErrorMapper);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly spots = signal<Spot[]>([]);
  protected readonly types = signal<InventoryType[]>([]);
  protected readonly typeId = signal<number | null>(null);
  protected readonly state = signal<InventoryState | ''>('');
  protected readonly condition = signal<InventoryCondition | ''>('');
  protected readonly itemSize = signal<number | null>(null);
  protected readonly purchaseOpen = signal(false);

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
    const typeRaw = params.get('typeId');
    this.typeId.set(typeRaw === null ? null : Number(typeRaw) || null);
    this.state.set((params.get('state') as InventoryState | null) ?? '');
    this.condition.set((params.get('condition') as InventoryCondition | null) ?? '');
    const sizeRaw = params.get('itemSize');
    this.itemSize.set(sizeRaw === null ? null : Number(sizeRaw) || null);

    this.store.load({
      page: parsePage(params.get('page')),
      size: parsePageSize(params.get('size')),
      spotId: this.parseNumeric(params.get('spotId')),
      typeId: this.parseNumeric(params.get('typeId')),
      state: (params.get('state') as InventoryState | null) ?? undefined,
      condition: (params.get('condition') as InventoryCondition | null) ?? undefined,
      itemSize: this.parseNumeric(params.get('itemSize')),
      search: params.get('search') ?? undefined,
    });

    if (this.session.isManager()) {
      this.dictionaries.spots().subscribe({
        next: (spots) => this.spots.set(spots),
        error: () => this.spots.set([]),
      });
    }
    this.dictionaries.inventoryTypes().subscribe({
      next: (types) => this.types.set(types),
      error: () => this.types.set([]),
    });
  }

  protected onSearch(value: string): void {
    this.store.patchQuery({ search: value.trim().length === 0 ? undefined : value.trim() });
    this.store.load();
    this.syncUrl();
  }

  protected onFilterSelect(field: 'typeId' | 'state' | 'condition', value: string | number | null): void {
    const raw = value === null || value === undefined ? '' : String(value);
    if (field === 'typeId') {
      const next = raw === '' ? null : Number(raw);
      this.typeId.set(next);
      this.store.patchQuery({ typeId: next ?? undefined });
    }
    if (field === 'state') {
      const next = raw as InventoryState | '';
      this.state.set(next);
      this.store.patchQuery({ state: next === '' ? undefined : (next as InventoryState) });
    }
    if (field === 'condition') {
      const next = raw as InventoryCondition | '';
      this.condition.set(next);
      this.store.patchQuery({
        condition: next === '' ? undefined : (next as InventoryCondition),
      });
    }
    this.store.load();
    this.syncUrl();
  }

  protected onFilterSpot(value: number | null): void {
    this.store.patchQuery({ spotId: value ?? undefined });
    this.store.load();
    this.syncUrl();
  }

  protected onFilterItemSize(value: string): void {
    const parsed = value === '' ? null : Number(value);
    this.itemSize.set(parsed !== null && Number.isFinite(parsed) ? parsed : null);
    this.store.patchQuery({ itemSize: this.itemSize() ?? undefined });
    this.store.load();
    this.syncUrl();
  }

  protected onSort(event: { field: string; order: 'asc' | 'desc' }): void {
    this.store.patchQuery({ sort: `${event.field},${event.order}` });
    this.store.load();
    this.syncUrl();
  }

  protected onPageChange(event: { page: number; size: number }): void {
    this.store.load({ page: event.page, size: event.size });
    this.syncUrl();
  }

  protected onRowClick(row: unknown): void {
    const item = row as { id: number };
    void this.router.navigate(['/app/inventory', item.id]);
  }

  protected onPurchased(): void {
    this.purchaseOpen.set(false);
    this.store.load();
  }

  protected resetFilters(): void {
    this.typeId.set(null);
    this.state.set('');
    this.condition.set('');
    this.itemSize.set(null);
    this.store.patchQuery({
      spotId: undefined,
      typeId: undefined,
      itemSize: undefined,
      state: undefined,
      condition: undefined,
      search: undefined,
      sort: undefined,
    });
    this.store.load();
    void this.router.navigate([], { queryParams: {}, replaceUrl: true });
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
        sort: query.sort,
        spotId: this.session.isManager() ? query.spotId : null,
        typeId: this.typeId(),
        itemSize: this.itemSize(),
        state: this.state() === '' ? null : this.state(),
        condition: this.condition() === '' ? null : this.condition(),
        search: query.search && query.search.length > 0 ? query.search : null,
      }),
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }
}
