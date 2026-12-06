import type { BookingStatus } from './enums';

export interface BookingCreateRequest {
  inventoryId: number;
  start: string;
  end: string;
}

export interface Booking {
  id: number;
  clientId: number;
  inventoryId: number;
  start: string;
  end: string;
  price: number;
  status: BookingStatus;
  clientName?: string | null;
  typeName?: string | null;
  size?: number | null;
  spotId?: number | null;
  spotAddress?: string | null;
}
