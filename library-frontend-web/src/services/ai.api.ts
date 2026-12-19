import { apiClient, type ApiResult } from "@/lib/api-client";
import type {
  AiChatRequest,
  AiChatResponse,
  AiIndexStatusResponse,
  AiIngestResponse,
} from "@/types";

export const aiApi = {
  getStatus(documentId: number): Promise<ApiResult<AiIndexStatusResponse>> {
    return apiClient.get<AiIndexStatusResponse>(
      `/ai/documents/${documentId}/status`
    );
  },

  ingestDocument(documentId: number): Promise<ApiResult<AiIngestResponse>> {
    return apiClient.post<AiIngestResponse>(
      `/ai/documents/${documentId}/ingest`
    );
  },

  chatWithDocument(
    documentId: number,
    payload: AiChatRequest
  ): Promise<ApiResult<AiChatResponse>> {
    return apiClient.post<AiChatResponse>(
      `/ai/documents/${documentId}/chat`,
      payload
    );
  },
};
