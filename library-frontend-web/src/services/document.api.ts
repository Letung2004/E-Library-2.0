import { apiClient, type ApiResult } from "@/lib/api-client";
import type {
  DocumentCreateRequest,
  DocumentDto,
  DocumentQueryParams,
  DocumentUpdateRequest,
  Page,
} from "@/types";

export const documentApi = {
  getDocuments(
    params: DocumentQueryParams = {}
  ): Promise<ApiResult<Page<DocumentDto>>> {
    return apiClient.get<Page<DocumentDto>>("/documents", {
      title: params.title?.trim() || undefined,
      page: params.page ?? 0,
      size: params.size ?? 12,
      sort: params.sort,
    });
  },

  searchDocuments(
    keyword: string,
    page = 0,
    size = 12
  ): Promise<ApiResult<Page<DocumentDto>>> {
    return apiClient.get<Page<DocumentDto>>("/documents/search", {
      keyword: keyword.trim(),
      page,
      size,
    });
  },

  /**
   * Tải toàn bộ trang phù hợp từ Backend để lọc theo danh mục phía client
   * (do GET /api/documents hiện chưa hỗ trợ query param categoryId).
   */
  async getDocumentsByCategory(
    categoryId: number,
    title?: string,
    page = 0,
    size = 12
  ): Promise<Page<DocumentDto>> {
    const batchSize = 100;
    const firstBatch = await apiClient.get<Page<DocumentDto>>("/documents", {
      title: title?.trim() || undefined,
      page: 0,
      size: batchSize,
    });

    const allDocs: DocumentDto[] = [...firstBatch.data.content];
    const totalPages = firstBatch.data.totalPages || 1;

    if (totalPages > 1) {
      const requests: Promise<ApiResult<Page<DocumentDto>>>[] = [];
      for (let p = 1; p < totalPages; p += 1) {
        requests.push(
          apiClient.get<Page<DocumentDto>>("/documents", {
            title: title?.trim() || undefined,
            page: p,
            size: batchSize,
          })
        );
      }
      const rest = await Promise.all(requests);
      rest.forEach((res) => allDocs.push(...res.data.content));
    }

    const filtered = allDocs.filter((doc) =>
      doc.categories?.some((cat) => cat.categoryId === categoryId)
    );

    const totalElements = filtered.length;
    const computedTotalPages = Math.max(1, Math.ceil(totalElements / size));
    const safePage = Math.min(page, computedTotalPages - 1);
    const start = safePage * size;
    const content = filtered.slice(start, start + size);

    return {
      content,
      totalElements,
      totalPages: computedTotalPages,
      size,
      number: safePage,
      first: safePage === 0,
      last: safePage >= computedTotalPages - 1,
      numberOfElements: content.length,
      empty: content.length === 0,
    };
  },

  getDocumentById(id: number): Promise<ApiResult<DocumentDto>> {
    return apiClient.get<DocumentDto>(`/documents/${id}`);
  },

  createDocument(
    docInfo: DocumentCreateRequest,
    file: File,
    coverImage?: File | null
  ): Promise<ApiResult<DocumentDto>> {
    const formData = new FormData();
    formData.append(
      "docInfo",
      new Blob([JSON.stringify(docInfo)], { type: "application/json" })
    );
    formData.append("file", file);
    if (coverImage) {
      formData.append("coverImage", coverImage);
    }
    return apiClient.postMultipart<DocumentDto>("/documents", formData);
  },

  updateDocument(
    id: number,
    payload: DocumentUpdateRequest
  ): Promise<ApiResult<DocumentDto>> {
    return apiClient.put<DocumentDto>(`/documents/${id}`, payload);
  },

  deleteDocument(id: number): Promise<ApiResult<void>> {
    return apiClient.delete<void>(`/documents/${id}`);
  },
};
