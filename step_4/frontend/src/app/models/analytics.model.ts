import type { DemandLevel, ReportType } from './enums';

export interface Dashboard {
  from?: string;
  to?: string;
  spotId?: number | null;
  revenue?: number;
  expenses?: number;
  profit?: number;
  rentsCount?: number;
  bookingsCount?: number;
  returnsCount?: number;
  damagesCount?: number;
  writeOffsCount?: number;
  purchasesCount?: number;
  repairsCount?: number;
  transfersCount?: number;
  utilizationPercent?: number;
}

export interface FinancialRow {
  category?: string;
  amount?: number;
}

export interface FinancialReport {
  from?: string;
  to?: string;
  spotId?: number | null;
  rows?: FinancialRow[];
  income?: number;
  expenses?: number;
  profit?: number;
}

export interface InventoryReportRow {
  typeId?: number;
  typeName?: string;
  size?: number;
  total?: number;
  rented?: number;
  available?: number;
  needsRepair?: number;
  writtenOff?: number;
  utilizationPercent?: number;
}

export interface InventoryReport {
  from?: string;
  to?: string;
  spotId?: number | null;
  rows?: InventoryReportRow[];
}

export interface ReportResponse {
  type: ReportType;
  from: string;
  to: string;
  generatedAt: string;
  columns: string[];
  rows: Record<string, unknown>[];
  spotId?: number | null;
  totals?: Record<string, unknown>;
}

export interface ForecastItem {
  forecastDate: string;
  spotId: number;
  typeId: number;
  size: number;
  amount: number;
  /** fixes #10: текущее количество свободных предметов этой пары (тип, размер) на точке. */
  availableNow: number;
  demandLevel: DemandLevel;
  typeName?: string | null;
}

export interface TransferAdvice {
  senderSpotId: number;
  recipientSpotId: number;
  typeId: number;
  size: number;
  amount: number;
  profitable: boolean;
  typeName?: string | null;
  estimatedTransferCost?: number | null;
  expectedRevenue?: number | null;
  reason?: string | null;
}
