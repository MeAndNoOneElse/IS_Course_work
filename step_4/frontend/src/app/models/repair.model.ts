import type { RepairAction, RequestStatus } from './enums';

export interface RepairRequest {
  id: number;
  inventoryId: number;
  price: number;
  status: RequestStatus;
  createdAt: string;
  typeName?: string | null;
  size?: number | null;
  spotId?: number | null;
  repairCenterId?: number | null;
  repairCenterAddress?: string | null;
  description?: string | null;
  completedAt?: string | null;
}

export interface RepairUpdateRequest {
  repairCenterId?: number | null;
  price?: number | null;
  status?: RequestStatus;
}

export interface RepairRecommendation {
  inventoryId: number;
  recommendedAction: RepairAction;
  reasons: string[];
  repairCost?: number | null;
  newItemPrice?: number | null;
  remainingDurabilityDays?: number | null;
}
