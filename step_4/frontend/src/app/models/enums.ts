export const USER_TYPES = ['CLIENT', 'EMPLOYEE'] as const;
export type UserType = (typeof USER_TYPES)[number];

export const ROLES = ['CLIENT', 'EMPLOYEE', 'MANAGER'] as const;
export type Role = (typeof ROLES)[number];

export const EMPLOYEE_POSITIONS = ['MANAGER', 'CASHIER', 'TECHNICIAN'] as const;
export type EmployeePosition = (typeof EMPLOYEE_POSITIONS)[number];

export const INVENTORY_STATES = [
  'AVAILABLE',
  'BOOKED',
  'RENTED',
  'NEEDS_REPAIR',
  'IN_REPAIR',
  'IN_TRANSFER',
  'WRITTEN_OFF',
] as const;
export type InventoryState = (typeof INVENTORY_STATES)[number];

export const INVENTORY_CONDITIONS = ['GOOD', 'WORN', 'DAMAGED'] as const;
export type InventoryCondition = (typeof INVENTORY_CONDITIONS)[number];

export const RENT_STATES = ['ACTIVE', 'COMPLETED', 'OVERDUE'] as const;
export type RentState = (typeof RENT_STATES)[number];

export const REQUEST_STATUSES = ['PENDING', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'] as const;
export type RequestStatus = (typeof REQUEST_STATUSES)[number];

export const TRANSFER_STATUSES = ['CREATED', 'IN_TRANSIT', 'DELIVERED', 'CANCELLED'] as const;
export type TransferStatus = (typeof TRANSFER_STATUSES)[number];

export const WRITE_OFF_REASONS = ['OVER_WORN', 'BROKEN_BEYOND_REPAIR', 'LOST', 'EXPIRED'] as const;
export type WriteOffReason = (typeof WRITE_OFF_REASONS)[number];

export const BOOKING_STATUSES = ['UPCOMING', 'ACTIVE', 'FINISHED'] as const;
export type BookingStatus = (typeof BOOKING_STATUSES)[number];

export const DEMAND_LEVELS = ['LOW', 'MEDIUM', 'HIGH', 'PEAK'] as const;
export type DemandLevel = (typeof DEMAND_LEVELS)[number];

export const REPAIR_ACTIONS = ['REPAIR', 'WRITE_OFF', 'DEFER'] as const;
export type RepairAction = (typeof REPAIR_ACTIONS)[number];

export const REPORT_TYPES = ['FINANCIAL', 'INVENTORY'] as const;
export type ReportType = (typeof REPORT_TYPES)[number];

export const EXPORT_FORMATS = ['CSV', 'XLSX'] as const;
export type ExportFormat = (typeof EXPORT_FORMATS)[number];

export type EnumGroup =
  | 'inventoryState'
  | 'inventoryCondition'
  | 'rentState'
  | 'bookingStatus'
  | 'requestStatus'
  | 'transferStatus'
  | 'writeOffReason'
  | 'repairAction'
  | 'demandLevel'
  | 'employeePosition'
  | 'role'
  | 'userType'
  | 'reportType'
  | 'exportFormat'
  | 'historyType';
