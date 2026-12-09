import { Component, inject, input, output } from '@angular/core';
import { TableModule } from 'primeng/table';
import { TooltipModule } from 'primeng/tooltip';

import { FormatService } from '@core/services/format.service';
import type { ApiProblem } from '@models/api.model';
import type { AvailabilityItem } from '@models/catalog.model';
import { DataTable } from '@shared/ui/data-table/data-table';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { MoneyPipe } from '@shared/pipes/money.pipe';
import { StatusBadge } from '@shared/ui/status-badge/status-badge';

const NO_PRICE_TOOLTIP = 'Тариф не задан';

@Component({
  selector: 'gp-search-results',
  standalone: true,
  imports: [
    DataTable,
    TableModule,
    TooltipModule,
    StatusBadge,
    EmptyState,
    ErrorPanel,
    MoneyPipe,
  ],
  templateUrl: './search-results.html',
  styleUrl: './search-results.scss',
})
export class SearchResults {
  readonly items = input.required<AvailabilityItem[]>();
  readonly loading = input(false);
  readonly error = input<ApiProblem | null>(null);
  readonly canBook = input(false);

  readonly book = output<AvailabilityItem>();
  readonly retry = output<void>();
  readonly changeParams = output<void>();

  protected readonly noPriceTooltip = NO_PRICE_TOOLTIP;

  private readonly format = inject(FormatService);

  protected wearLabel(item: AvailabilityItem): string {
    const digits = Number.isInteger(item.wearPercent) ? 0 : 1;
    return `Износ ${this.format.percent(item.wearPercent, digits)}`;
  }

  protected hasPrice(item: AvailabilityItem): boolean {
    return item.price !== null && item.price !== undefined;
  }

  protected bookLabel(): string {
    return this.canBook() ? 'Забронировать' : 'Войти и забронировать';
  }

  protected onBook(item: AvailabilityItem): void {
    this.book.emit(item);
  }
}
