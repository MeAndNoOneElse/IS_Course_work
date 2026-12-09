import type { EmployeePosition } from './enums';

export interface Employee {
  id: number;
  name: string | null;
  email: string | null;
  position: EmployeePosition | null;
  spotId?: number | null;
  spotAddress?: string | null;
}

export interface EmployeeCreateRequest {
  name: string;
  email: string;
  password: string;
  position: EmployeePosition;
  spotId: number;
}

export interface EmployeeUpdateRequest {
  name?: string;
  email?: string;
  position?: EmployeePosition;
  spotId?: number | null;
}

export interface ResetPasswordRequest {
  newPassword: string;
}
