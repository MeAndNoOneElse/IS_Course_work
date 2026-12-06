import type { EmployeePosition, Role, UserType } from './enums';

export interface LoginRequest {
  email: string;
  password: string;
}

export interface ClientRegisterRequest {
  name: string;
  email: string;
  password: string;
}

export interface RefreshRequest {
  refreshToken: string;
}

export interface User {
  id: number;
  type: UserType;
  name: string;
  email: string;
  role: Role;
  position?: EmployeePosition | null;
  spotId?: number | null;
  spotAddress?: string | null;
}

export interface TokenResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user: User;
}
