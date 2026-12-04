export type Role = 'CUSTOMER' | 'ADMIN';

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  fullName: string;
  email: string;
  panNumber: string;
  password: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  role: Role;
  customerId: number | null;
}

export interface RegisterResponse {
  userId: number;
  customerId: number;
  fullName: string;
  email: string;
  role: Role;
  createdAt: string;
}

export interface UserMeResponse {
  userId: number;
  email: string;
  role: Role;
  customerId: number | null;
}
