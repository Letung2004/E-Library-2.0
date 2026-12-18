import { apiClient, type ApiResult } from "@/lib/api-client";
import type {
  DocumentDto,
  PasswordChangeRequest,
  UserDto,
  UserProfileUpdateRequest,
} from "@/types";

export const userApi = {
  getMe(skipAuthRedirect = false): Promise<ApiResult<UserDto>> {
    return apiClient.get<UserDto>("/users/me", undefined, { skipAuthRedirect });
  },

  updateProfile(
    payload: UserProfileUpdateRequest
  ): Promise<ApiResult<UserDto>> {
    return apiClient.put<UserDto>("/users/me", payload);
  },

  changePassword(payload: PasswordChangeRequest): Promise<ApiResult<void>> {
    return apiClient.put<void>("/users/me/password", payload);
  },

  getMyFavorites(): Promise<ApiResult<DocumentDto[]>> {
    return apiClient.get<DocumentDto[]>("/users/me/favorites");
  },

  addFavorite(documentId: number): Promise<ApiResult<void>> {
    return apiClient.post<void>(`/users/me/favorites/${documentId}`);
  },

  removeFavorite(documentId: number): Promise<ApiResult<void>> {
    return apiClient.delete<void>(`/users/me/favorites/${documentId}`);
  },
};
