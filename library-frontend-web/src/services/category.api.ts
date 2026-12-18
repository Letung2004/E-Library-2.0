import { apiClient, type ApiResult } from "@/lib/api-client";
import type { CategoryCreateUpdateRequest, CategoryDto } from "@/types";

export const categoryApi = {
  getCategories(): Promise<ApiResult<CategoryDto[]>> {
    return apiClient.get<CategoryDto[]>("/categories");
  },

  createCategory(
    payload: CategoryCreateUpdateRequest
  ): Promise<ApiResult<CategoryDto>> {
    return apiClient.post<CategoryDto>("/categories", payload);
  },

  updateCategory(
    id: number,
    payload: CategoryCreateUpdateRequest
  ): Promise<ApiResult<CategoryDto>> {
    return apiClient.put<CategoryDto>(`/categories/${id}`, payload);
  },

  deleteCategory(id: number): Promise<ApiResult<void>> {
    return apiClient.delete<void>(`/categories/${id}`);
  },
};
