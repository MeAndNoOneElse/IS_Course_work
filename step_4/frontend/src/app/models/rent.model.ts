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
}

export interface ReturnRequest {
  damaged?: boolean;
  description?: string | null;
}

export interface ReturnResponse {
  id: number;
  state: RentState;
  inventoryState: InventoryState;
  repairRequestId?: number | null;
}
