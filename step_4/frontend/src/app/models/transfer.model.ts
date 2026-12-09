import type { TransferStatus } from './enums';

export interface TransferItem {
  inventoryId: number;
  typeName?: string | null;
  size?: number | null;
}

export interface Transfer {
  id: number;
  senderSpotId: number;
  recipientSpotId: number;
  price: number;
  status: TransferStatus;
  items: TransferItem[];
  senderAddress?: string | null;
  recipientAddress?: string | null;
}

export interface TransferCreateRequest {
  senderSpotId: number;
  recipientSpotId: number;
  price: number;
  inventoryIds?: number[] | null;
}

export interface TransferItemsRequest {
  inventoryIds: number[];
}
