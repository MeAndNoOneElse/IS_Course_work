import { HttpResponse } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { ApiClient } from '@core/http/api-client';
import type {
  Dashboard,
  FinancialReport,
  ForecastItem,
  InventoryReport,
  ReportResponse,
  TransferAdvice,
} from '@models/analytics.model';
import type {
  DateRangeQuery,
  ExportReportQuery,
  InventoryReportQuery,
  ReportQuery,
} from '@models/query.model';

@Injectable({ providedIn: 'root' })
export class AnalyticsApi {
  private readonly client = inject(ApiClient);

  dashboard(query: DateRangeQuery): Observable<Dashboard> {
    return this.client.get<Dashboard>('/analytics/dashboard', {
      from: query.from,
      to: query.to,
      spotId: query.spotId,
    });
  }

  financial(query: DateRangeQuery): Observable<FinancialReport> {
    return this.client.get<FinancialReport>('/analytics/financial', {
      from: query.from,
      to: query.to,
      spotId: query.spotId,
    });
  }

  inventory(query: InventoryReportQuery): Observable<InventoryReport> {
    return this.client.get<InventoryReport>('/analytics/inventory', {
      from: query.from,
      to: query.to,
      spotId: query.spotId,
      typeId: query.typeId,
    });
  }

  reports(query: ReportQuery): Observable<ReportResponse> {
    return this.client.get<ReportResponse>('/analytics/reports', {
      type: query.type,
      from: query.from,
      to: query.to,
      spotId: query.spotId,
      typeId: query.typeId,
    });
  }

  exportReport(query: ExportReportQuery): Observable<HttpResponse<Blob>> {
    return this.client.getBlob('/analytics/reports/export', {
      type: query.type,
      format: query.format,
      from: query.from,
      to: query.to,
      spotId: query.spotId,
    });
  }

  forecast(query: DateRangeQuery): Observable<ForecastItem[]> {
    return this.client.get<ForecastItem[]>('/analytics/forecast', {
      from: query.from,
      to: query.to,
      spotId: query.spotId,
      typeId: query.typeId,
      size: query.size,
    });
  }

  refreshForecast(): Observable<void> {
    return this.client.post<void>('/analytics/forecast/refresh');
  }

  transferAdvice(horizonDays: number): Observable<TransferAdvice[]> {
    return this.client.get<TransferAdvice[]>('/analytics/transfer-advice', { horizonDays });
  }
}
