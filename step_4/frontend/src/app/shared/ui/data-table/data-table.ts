import { NgTemplateOutlet } from '@angular/common';
import { Component, computed, contentChildren, input, output } from '@angular/core';
import type { SortMeta } from 'primeng/api';
import { PrimeTemplate } from 'primeng/api';
import { SkeletonModule } from 'primeng/skeleton';
import { TableModule, type TablePageEvent } from 'primeng/table';

@Component({
  selector: 'gp-data-table',
  standalone: true,
  imports: [NgTemplateOutlet, TableModule, SkeletonModule],
  templateUrl: './data-table.html',
  styleUrl: './data-table.scss',
})
export class DataTable {
  readonly value = input.required<readonly unknown[]>();
  readonly loading = input(false);
  readonly totalRecords = input(0);
  readonly rows = input(20);
  readonly first = input(0);
  readonly lazy = input(true);
  readonly emptyMessage = input('Пока нет данных');
  readonly pageChange = output<{ page: number; size: number }>();
  readonly sortChange = output<{ field: string; order: 'asc' | 'desc' }>();
  readonly rowClick = output<unknown>();

  private readonly templates = contentChildren(PrimeTemplate);

  protected readonly tableRows = computed<unknown[]>(() => [...this.value()]);
  protected readonly headerTemplate = computed(() => this.findTemplate('header'));
  protected readonly bodyTemplate = computed(() => this.findTemplate('body'));
  protected readonly skeletonRows = computed(() =>
    Array.from({ length: Math.max(1, Math.min(this.rows(), 6)) }, (_, index) => index),
  );
  protected readonly rangeLabel = computed(() => {
    const total = Math.max(0, this.totalRecords());
    if (total === 0) {
      return 'Показано 0 из 0';
    }
    const start = Math.min(total, this.first() + 1);
    const end = Math.min(total, this.first() + this.rows());
    return `Показано ${start}–${end} из ${total}`;
  });

  protected onPage(event: TablePageEvent): void {
    const size = event.rows || this.rows();
    const page = Math.floor((event.first || 0) / (size || 1));
    this.pageChange.emit({ page, size });
  }

  protected onSort(event: SortMeta | SortMeta[] | null): void {
    const meta = Array.isArray(event) ? event[0] : event;
    if (!meta || meta.order === 0 || !meta.field) {
      return;
    }
    this.sortChange.emit({
      field: String(meta.field),
      order: meta.order === -1 ? 'desc' : 'asc',
    });
  }

  protected onTableClick(event: MouseEvent): void {
    const target = event.target;
    if (!(target instanceof HTMLElement)) {
      return;
    }
    const row = target.closest('tr');
    const body = row?.parentElement;
    if (!row || !body || body.tagName !== 'TBODY') {
      return;
    }
    if (row.classList.contains('p-datatable-emptymessage')) {
      return;
    }
    const index = Array.from(body.children).indexOf(row);
    const item = this.tableRows()[index];
    if (index >= 0 && item !== undefined) {
      this.rowClick.emit(item);
    }
  }

  private findTemplate(type: string): PrimeTemplate['template'] | null {
    const match = this.templates().find((template) => template.getType() === type);
    return match ? match.template : null;
  }
}
