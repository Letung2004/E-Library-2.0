import { apiClient, type ApiResult } from "@/lib/api-client";
import type {
  AuthResponse,
  LoginRequest,
  RegisterRequest,
  UserDto,
} from "@/types";

export const authApi = {
  login(payload: LoginRequest): Promise<ApiResult<AuthResponse>> {
    return apiClient.post<AuthResponse>("/auth/login", payload, {
      skipAuthRedirect: true,
    });
  },

  register(payload: RegisterRequest): Promise<ApiResult<UserDto>> {
    return apiClient.post<UserDto>("/auth/register", payload, {
      skipAuthRedirect: true,
    });
  },
};
