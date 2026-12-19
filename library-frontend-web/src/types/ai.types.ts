export interface AiChatRequest {
  question: string;
  topK?: number;
}

export interface AiCitationDto {
  pageNumber: number;
  chunkIndex: number;
  snippet: string;
  score: number;
}

export interface AiChatResponse {
  documentId: number;
  question: string;
  answer: string;
  citations: AiCitationDto[];
  model: string;
  timestamp: string;
}

export interface AiIngestResponse {
  documentId: number;
  documentTitle: string;
  totalPages: number;
  totalChunks: number;
  embeddingModel: string;
  indexedAt: string;
}

export interface AiIndexStatusResponse {
  documentId: number;
  pdfSupported: boolean;
  indexed: boolean;
  aiConfigured: boolean;
  totalPages: number;
  totalChunks: number;
  indexedAt: string | null;
}

export interface ChatMessageItem {
  id: string;
  role: "user" | "assistant";
  content: string;
  citations?: AiCitationDto[];
  model?: string;
  timestamp: string;
  isError?: boolean;
}
