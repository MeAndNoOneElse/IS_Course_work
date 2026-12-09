import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { Router } from '@angular/router';
import { TableModule } from 'primeng/table';

import { FormatService } from '@core/services/format.service';
import type { InventoryType } from '@models/catalog.model';
import { DataTable } from '@shared/ui/data-table/data-table';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { PageHeader } from '@shared/ui/page-header/page-header';

import { CatalogStore } from '../catalog.store';

type SortOrder = 'asc' | 'desc';

@Component({
  selector: 'gp-type-list-page',
  standalone: true,
  imports: [PageHeader, DataTable, TableModule, ErrorPanel],
  templateUrl: './type-list-page.html',
  styleUrl: './type-list-page.scss',
})
export class TypeListPage implements OnInit {
  protected readonly catalog = inject(CatalogStore);

  private readonly router = inject(Router);
  private readonly format = inject(FormatService);

  protected readonly sortOrder = signal<SortOrder>('asc');

  protected readonly rows = computed<InventoryType[]>(() => {
    const direction = this.sortOrder() === 'asc' ? 1 : -1;
    return [...this.catalog.types()].sort(
      (left, right) => left.name.localeCompare(right.name, 'ru-RU') * direction,
    );
  });

  ngOnInit(): void {
    this.catalog.loadTypes();
  }

  protected durability(value: number | null | undefined): string {
    return this.format.days(value);
  }

  protected toggleSort(): void {
    this.sortOrder.set(this.sortOrder() === 'asc' ? 'desc' : 'asc');
  }

  protected find(type: InventoryType): void {
    void this.router.navigate(['/search'], { queryParams: { typeId: type.id } });
  }

  protected retry(): void {
    this.catalog.loadTypes(true);
  }
}
