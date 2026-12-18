import type { Role, UserStatus } from "./auth.types";

export interface UserDto {
  userId: number;
  username: string;
  email: string;
  fullName: string | null;
  role: Role;
  status: UserStatus;
}

export interface UserProfileUpdateRequest {
  email: string;
  fullName?: string;
}

export interface PasswordChangeRequest {
  oldPassword: string;
  newPassword: string;
}

export interface AdminUserUpdateRequest {
  role: Role;
  status: UserStatus;
  fullName?: string;
}
