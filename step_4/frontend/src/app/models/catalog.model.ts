import type { InventoryCondition } from './enums';

export interface Spot {
  id: number;
  address: string;
}

export interface SpotRequest {
  address: string;
}

export interface InventoryType {
  id: number;
  name: string;
  durabilityDays?: number | null;
}

export interface InventoryTypeRequest {
  name: string;
  durabilityDays?: number | null;
}

export interface RepairCenter {
  id: number;
  address: string;
}

export interface RepairCenterRequest {
  address: string;
}

export interface AvailabilityItem {
  inventoryId: number;
  condition: InventoryCondition;
  wearPercent: number;
  price?: number | null;
}

export interface StockSummaryItem {
  spotId: number;
  spotAddress: string;
  typeId: number;
  typeName: string;
  size: number;
  availableCount: number;
}
