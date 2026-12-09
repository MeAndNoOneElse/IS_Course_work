import type { InventoryCondition, InventoryState, WriteOffReason } from './enums';

export interface InventoryItem {
  id: number;
  typeId: number;
  typeName: string;
  size: number;
  state: InventoryState;
  condition: InventoryCondition;
  wearPercent: number;
  spotId?: number | null;
  spotAddress?: string | null;
  price?: number | null;
}

export interface HistoryEntry {
  type: string;
  date: string;
  description?: string;
  amount?: number | null;
  referenceId?: number | null;
}

export interface PurchaseItem {
  typeId: number;
  size: number;
  bookingPercent: number;
  purchasePrice: number;
  source: string;
  spotId?: number | null;
  rentalPrice?: number | null;
}

export interface PurchaseRequest {
  items: PurchaseItem[];
}

export interface PurchaseResult {
  inventoryId: number;
  purchaseId: number;
}

export interface PurchaseResponse {
  items: PurchaseResult[];
}

export interface WriteOffRequest {
  reason: WriteOffReason;
  exploitationDays?: number | null;
}

export interface PricingRequest {
  spotId: number;
  price: number;
}

export interface DamageRequest {
  description: string;
  repairCenterId?: number | null;
}

export interface AttentionItem {
  inventoryId?: number;
  typeName?: string;
  size?: number;
  spotId?: number | null;
  spotAddress?: string | null;
  state?: InventoryState;
  condition?: InventoryCondition;
  wearPercent?: number;
  reason?: string;
}
