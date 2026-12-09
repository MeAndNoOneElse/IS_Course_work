import { inject, Injectable, signal } from '@angular/core';
import { finalize, Observable } from 'rxjs';

import { AnalyticsApi } from '@api/analytics.api';
import type { ApiProblem } from '@models/api.model';
import type { ReportResponse } from '@models/analytics.model';
import type { ExportReportQuery, ReportQuery } from '@models/query.model';
import { DownloadService } from '@core/http/download.service';
import { toApiProblem } from '@features/public/api-problem.util';

/**
 * Универсальный отчёт (U020/U021/U022): GET /analytics/reports + экспорт CSV/XLSX.
 * typeId в экспорт не передаётся — такой параметр в API отсутствует.
 */
@Injectable({ providedIn: 'root' })
export class ReportsStore {
  readonly report = signal<ReportResponse | null>(null);
  readonly loading = signal(false);
  readonly error = signal<ApiProblem | null>(null);
  readonly exportLoading = signal(false);

  private readonly api = inject(AnalyticsApi);
  private readonly download = inject(DownloadService);
  private lastQuery: ExportReportQuery | null = null;

  /** Валидация диапазона без записи сообщения в состояние страницы. */
  validateRangeSilent(from: string, to: string): boolean {
    return Boolean(from) && Boolean(to) && from <= to;
  }

  load(query: ReportQuery): void {
    this.loading.set(true);
    this.error.set(null);
    this.api
      .reports(query)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (report) => this.report.set(report),
        error: (error: unknown) => this.error.set(toApiProblem(error)),
      });
  }

  runExport(query: ExportReportQuery): Observable<null> {
    this.lastQuery = query;
    this.exportLoading.set(true);
    return new Observable<null>((observer) => {
      const subscription = this.api
        .exportReport(query)
        .pipe(finalize(() => this.exportLoading.set(false)))
        .subscribe({
          next: (response) => {
            this.download.save(
              response,
              `report_${query.type.toLowerCase()}_${query.to.replace(/-/g, '')}.${query.format.toLowerCase()}`,
            );
            observer.next(null);
            observer.complete();
          },
          error: (error: unknown) => observer.error(toApiProblem(error)),
        });
      return () => subscription.unsubscribe();
    });
  }

  runLastExport(): void {
    if (this.lastQuery) {
      this.runExport(this.lastQuery).subscribe({
        error: () => undefined,
      });
    }
  }
}
