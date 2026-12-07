import type { InventoryState, RentState } from './enums';

export interface RentCreateRequest {
  clientId: number;
  inventoryId: number;
  spotId: number;
  durationHours: number;
}

export interface Rent {
  id: number;
  clientId: number;
  inventoryId: number;
  spotId: number;
  durationHours: number;
  state: RentState;
  startAt: string;
  dueAt: string;
  clientName?: string | null;
  typeName?: string | null;
  size?: number | null;
  employeeId?: number | null;
  employeeName?: string | null;
  spotAddress?: string | null;
  /** fixes #16: фактическая сумма аренды, null — аренда открыта. */
  price?: number | null;
}

export interface ReturnRequest {
  damaged?: boolean;
  description?: string | null;
  /** fixes #16: досрочный возврат — сумма по фактическому времени (минимум 1 час). */
  earlyReturn?: boolean;
}

export interface ReturnResponse {
  id: number;
  state: RentState;
  inventoryState: InventoryState;
  repairRequestId?: number | null;
  /** fixes #16: зафиксированная к оплате сумма. */
  paidPrice?: number | null;
}
