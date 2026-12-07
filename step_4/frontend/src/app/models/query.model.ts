import type {
  BookingStatus,
  EmployeePosition,
  ExportFormat,
  InventoryCondition,
  InventoryState,
  RentState,
  ReportType,
  RequestStatus,
  TransferStatus,
} from './enums';

export interface PageQuery {
  page: number;
  size: number;
}

export interface MyBookingQuery extends PageQuery {
  status?: BookingStatus;
}

export interface BookingQuery extends PageQuery {
  spotId?: number;
  dateFrom?: string;
  dateTo?: string;
  status?: BookingStatus;
}

export interface MyRentQuery extends PageQuery {
  state?: RentState;
}

export interface RentQuery extends PageQuery {
  spotId?: number;
  state?: RentState;
  /** fixes #8: поиск аренд по имени клиента. */
  clientLike?: string;
}

export interface InventoryQuery extends PageQuery {
  sort?: string;
  spotId?: number;
  typeId?: number;
  itemSize?: number;
  state?: InventoryState;
  condition?: InventoryCondition;
  search?: string;
}

export interface RepairQuery extends PageQuery {
  status?: RequestStatus;
  spotId?: number;
}

export interface TransferQuery extends PageQuery {
  status?: TransferStatus;
  senderSpotId?: number;
  recipientSpotId?: number;
}

export interface NotificationQuery extends PageQuery {
  unreadOnly?: boolean;
}

export interface EmployeeQuery extends PageQuery {
  position?: EmployeePosition;
  spotId?: number;
  search?: string;
}

export interface AvailabilityQuery {
  typeId: number;
  size: number;
  start: string;
  end: string;
}

export interface DateRangeQuery {
  from: string;
  to: string;
  spotId?: number;
  typeId?: number;
  size?: number;
}

export interface InventoryReportQuery extends DateRangeQuery {
  typeId?: number;
}

export interface ReportQuery extends DateRangeQuery {
  type: ReportType;
  typeId?: number;
}

export interface ExportReportQuery {
  type: ReportType;
  format: ExportFormat;
  from: string;
  to: string;
  spotId?: number;
}
