import { Component, input } from '@angular/core';
import type { ChartData, ChartOptions } from 'chart.js';
import { ChartModule } from 'primeng/chart';

export interface ChartCardColumn {
  field: string;
  header: string;
}

@Component({
  selector: 'gp-chart-card',
  standalone: true,
  imports: [ChartModule],
  templateUrl: './chart-card.html',
  styleUrl: './chart-card.scss',
})
export class ChartCard {
  readonly title = input.required<string>();
  readonly type = input.required<'bar' | 'line' | 'pie'>();
  readonly data = input.required<ChartData>();
  readonly options = input<ChartOptions>();
  readonly columns = input<ChartCardColumn[]>([]);
  readonly rows = input<readonly Record<string, unknown>[]>([]);

  protected cellValue(row: Record<string, unknown>, field: string): string {
    const value = row[field];
    return value === null || value === undefined ? '—' : String(value);
  }
}
