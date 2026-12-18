export type Role = "QUAN_TRI_VIEN" | "DOC_GIA";

export type UserStatus = "ACTIVE" | "INACTIVE" | "BLOCKED";

export interface LoginRequest {
  username: string;
  password: string;
}

export interface RegisterRequest {
  username: string;
  password: string;
  email: string;
  fullName?: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  username: string;
  role: Role;
  email: string;
}
