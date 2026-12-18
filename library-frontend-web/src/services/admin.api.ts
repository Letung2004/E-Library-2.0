import { apiClient, type ApiResult } from "@/lib/api-client";
import type { AdminUserUpdateRequest, UserDto } from "@/types";

export const adminApi = {
  getAllUsers(): Promise<ApiResult<UserDto[]>> {
    return apiClient.get<UserDto[]>("/admin/users");
  },

  updateUser(
    userId: number,
    payload: AdminUserUpdateRequest
  ): Promise<ApiResult<UserDto>> {
    return apiClient.put<UserDto>(`/admin/users/${userId}`, payload);
  },
};
