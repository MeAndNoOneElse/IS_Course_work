import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';

import { RU } from '@core/i18n/ru';
import { ENUM_LABELS } from '@core/i18n/enum-labels';
import { SessionService } from '@core/auth/session.service';
import { DictionaryService } from '@core/services/dictionary.service';
import { FormatService } from '@core/services/format.service';
import { ToastService } from '@core/services/toast.service';
import { DateUtil } from '@core/util/date.util';
import type { Spot, InventoryType } from '@models/catalog.model';
import type { ExportFormat, ReportType } from '@models/enums';
import type { ExportReportQuery } from '@models/query.model';
import { toApiProblem } from '@features/public/api-problem.util';
import { RuDatePipe } from '@shared/pipes/ru-date.pipe';
import { EmptyState } from '@shared/ui/empty-state/empty-state';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';

import { ReportsStore } from './reports.store';

const COLUMN_LABELS: Record<string, string> = {
  category: 'Категория',
  amount: 'Сумма, ₽',
  income: 'Доход, ₽',
  expenses: 'Расходы, ₽',
  profit: 'Прибыль, ₽',
  total: 'Всего',
  rented: 'В аренде',
  available: 'Доступно',
  needs_repair: 'Требует ремонта',
  written_off: 'Списано',
  utilization_percent: 'Загрузка',
};

@Component({
  selector: 'gp-reports-page',
  standalone: true,
  imports: [PageHeader, LoadingSkeleton, EmptyState, ErrorPanel, RuDatePipe, FormsModule],
  templateUrl: './reports-page.html',
  styleUrl: './reports-page.scss',
})
export class ReportsPage implements OnInit {
  protected readonly ru = RU;
  protected readonly columnLabels = COLUMN_LABELS;
  protected readonly reportTypeLabels = ENUM_LABELS.reportType;

  protected readonly store = inject(ReportsStore);
  protected readonly session = inject(SessionService);
  private readonly dictionaries = inject(DictionaryService);
  private readonly toast = inject(ToastService);
  private readonly router = inject(Router);

  protected readonly spots = signal<Spot[]>([]);
  protected readonly types = signal<InventoryType[]>([]);
  protected readonly type = signal<ReportType>('FINANCIAL');
  protected readonly from = signal(DateUtil.monthStartIso());
  protected readonly to = signal(DateUtil.todayIso());
  protected readonly spotId = signal<number | null>(null);
  protected readonly typeId = signal<number | null>(null);

  ngOnInit(): void {
    this.dictionaries.spots().subscribe({
      next: (spots) => this.spots.set(spots),
      error: () => this.spots.set([]),
    });
    this.dictionaries.inventoryTypes().subscribe({
      next: (types) => this.types.set(types),
      error: () => this.types.set([]),
    });
    this.load();
  }

  protected onTypeChange(value: string): void {
    this.type.set(value as ReportType);
    if (this.type() === 'FINANCIAL') {
      // typeId применим только к отчёту по инвентарю.
      this.typeId.set(null);
    }
    this.load();
  }

  protected load(): void {
    const spotId = this.spotId() ?? undefined;
    const query = {
      type: this.type(),
      from: this.from(),
      to: this.to(),
      spotId,
      typeId: this.type() === 'INVENTORY' ? (this.typeId() ?? undefined) : undefined,
    };
    this.store.load(query);
  }

  protected onExport(format: ExportFormat): void {
    const query: ExportReportQuery = {
      // typeId в экспорт не передаётся (нет в API).
      type: this.type(),
      format,
      from: this.from(),
      to: this.to(),
      spotId: this.spotId() ?? undefined,
    };
    if (!this.store.validateRangeSilent(query.from, query.to)) {
      return;
    }
    this.store
      .runExport(query)
      .pipe(finalize(() => undefined))
      .subscribe({
        next: () => this.toast.success('Файл сформирован'),
        error: (error: unknown) => {
          const problem = toApiProblem(error);
          this.toast.error('Не удалось сформировать файл', problem.detail, problem.code);
        },
      });
  }

  protected goBack(): void {
    void this.router.navigate(['/app/analytics']);
  }

  /** Динамическая таблица: первая колонка — текст, числовые — по правому краю. */
  protected isNumberColumn(rows: readonly Record<string, unknown>[] | undefined, column: string): boolean {
    for (const row of rows ?? []) {
      const value = row[column];
      if (value === null || value === undefined) {
        continue;
      }
      return typeof value === 'number';
    }
    return false;
  }

  protected formatCell(value: unknown): string {
    if (value === null || value === undefined) {
      return '—';
    }
    if (typeof value === 'number') {
      return this.money(value);
    }
    return String(value);
  }

  protected formatMoney(value: unknown): string {
    return this.money(value);
  }

  protected totalsKeys(totals: Record<string, unknown>): string[] {
    return Object.keys(totals);
  }

  private money(value: unknown): string {
    return this.formatService.money(typeof value === 'number' ? value : null);
  }

  private readonly formatService = inject(FormatService);
}
