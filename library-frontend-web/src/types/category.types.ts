export interface CategoryDto {
  categoryId: number;
  categoryName: string;
  description: string | null;
}

export interface CategoryCreateUpdateRequest {
  categoryName: string;
  description?: string;
}
