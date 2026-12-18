import type { CategoryDto } from "./category.types";

export interface DocumentDto {
  documentId: number;
  title: string;
  author: string | null;
  publishYear: number | null;
  description: string | null;
  fileUrl: string | null;
  coverImageUrl: string | null;
  categories: CategoryDto[];
  favoriteCount: number;
}

export interface DocumentCreateRequest {
  title: string;
  author: string;
  publishYear?: number | null;
  description?: string;
  categoryIds: number[];
  fileName?: string;
}

export interface DocumentUpdateRequest {
  title: string;
  author: string;
  publishYear?: number | null;
  description?: string;
  categoryIds?: number[];
}

export interface DocumentQueryParams {
  title?: string;
  page?: number;
  size?: number;
  sort?: string;
}
