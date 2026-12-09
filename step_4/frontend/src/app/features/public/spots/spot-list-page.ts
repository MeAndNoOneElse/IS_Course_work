import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { Router } from '@angular/router';
import { TableModule } from 'primeng/table';

import { DataTable } from '@shared/ui/data-table/data-table';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { PageHeader } from '@shared/ui/page-header/page-header';
import { SearchInput } from '@shared/ui/search-input/search-input';

import { CatalogStore } from '../catalog.store';

type SortField = 'id' | 'address';
type SortOrder = 'asc' | 'desc';

interface SpotRow {
  id: number;
  address: string;
  availableCount: number;
}

@Component({
  selector: 'gp-spot-list-page',
  standalone: true,
  imports: [PageHeader, SearchInput, DataTable, TableModule, ErrorPanel],
  templateUrl: './spot-list-page.html',
  styleUrl: './spot-list-page.scss',
})
export class SpotListPage implements OnInit {
  protected readonly catalog = inject(CatalogStore);

  private readonly router = inject(Router);

  protected readonly searchTerm = signal('');
  protected readonly sortField = signal<SortField>('id');
  protected readonly sortOrder = signal<SortOrder>('asc');

  protected readonly rows = computed<SpotRow[]>(() => {
    const term = this.searchTerm().trim().toLocaleLowerCase('ru-RU');
    const available = new Map<number, number>();
    for (const item of this.catalog.stockSummary()) {
      available.set(item.spotId, (available.get(item.spotId) ?? 0) + item.availableCount);
    }

    const rows = this.catalog
      .spots()
      .filter((spot) => term.length === 0 || spot.address.toLocaleLowerCase('ru-RU').includes(term))
      .map((spot) => ({
        id: spot.id,
        address: spot.address,
        availableCount: available.get(spot.id) ?? 0,
      }));

    const field = this.sortField();
    const direction = this.sortOrder() === 'asc' ? 1 : -1;
    return [...rows].sort((left, right) => {
      if (field === 'address') {
        return left.address.localeCompare(right.address, 'ru-RU') * direction;
      }
      return (left.id - right.id) * direction;
    });
  });

  ngOnInit(): void {
    this.catalog.loadSpots();
    this.catalog.loadStockSummary();
  }

  protected onSearch(value: string): void {
    this.searchTerm.set(value);
  }

  protected sortBy(field: SortField): void {
    if (this.sortField() === field) {
      this.sortOrder.set(this.sortOrder() === 'asc' ? 'desc' : 'asc');
      return;
    }
    this.sortField.set(field);
    this.sortOrder.set('asc');
  }

  protected openSpot(row: unknown): void {
    const spot = row as SpotRow;
    void this.router.navigateByUrl(`/spots/${spot.id}`);
  }

  protected retry(): void {
    this.catalog.loadSpots(true);
    this.catalog.loadStockSummary(undefined, true);
  }

  protected trackSpot(row: SpotRow): number {
    return row.id;
  }
}
